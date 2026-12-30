package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuthSessionStore
import com.example.data.WorkTogetherRepository
import com.example.data.local.WorkTogetherDatabase
import com.example.domain.auth.OtpChannel
import com.example.domain.logic.CompletedSessionDraft
import com.example.domain.logic.DateKeyUtils
import com.example.domain.model.FocusMode
import com.example.domain.model.PrivacyLevel
import com.example.domain.model.StudyStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorkTogetherRoomSyncTest {

    private lateinit var database: WorkTogetherDatabase
    private lateinit var repository: WorkTogetherRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = WorkTogetherDatabase.createInMemory(context)
        repository = WorkTogetherRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun dualAccountPairing_enforcesHashOnlyMaxTwoExpiryPrivacyAndRowIsolation() = runTest {
        val uidA = AuthSessionStore.deriveAccountUid(OtpChannel.PHONE, "13800138000")
        val uidB = AuthSessionStore.deriveAccountUid(OtpChannel.EMAIL, "partner@example.com")
        val uidC = AuthSessionStore.deriveAccountUid(OtpChannel.PHONE, "13900139000")
        assertNotEquals(uidA, uidB)

        val profileA = repository.ensureProfileExists(uidA, "小满", boundPhone = "13800138000").getOrThrow()
        val profileB = repository.ensureProfileExists(uidB, "阿梨", boundEmail = "partner@example.com").getOrThrow()
        val profileC = repository.ensureProfileExists(uidC, "路人", boundPhone = "13900139000").getOrThrow()

        // 1. User A creates a Desk and refreshes the invite code (old code becomes invalid)
        val t0 = 1_767_100_000_000L
        val firstInvite = repository.createDeskWithInvite(uidA, profileA, 0, 0, 0, nowEpochMs = t0).getOrThrow()
        val deskAfterCreate = repository.observeMyDesk(uidA).first()!!
        val refreshedInvite = repository.refreshDeskInvite(uidA, deskAfterCreate, nowEpochMs = t0 + 1000L).getOrThrow()

        // Old invite rejected
        val oldJoinAttempt = repository.joinDeskByInvite(uidB, firstInvite.rawCode, profileB, 0, 0, 0, nowEpochMs = t0 + 2000L)
        assertTrue(oldJoinAttempt.isFailure)

        // Expired invite rejected
        val expiredAttempt = repository.joinDeskByInvite(
            uidB,
            refreshedInvite.rawCode,
            profileB,
            0,
            0,
            0,
            nowEpochMs = refreshedInvite.expiresAtMillis + 1000L
        )
        assertTrue(expiredAttempt.isFailure)

        // Refresh again and User B joins with invite link
        val activeInvite = repository.refreshDeskInvite(uidA, deskAfterCreate, nowEpochMs = t0 + 3000L).getOrThrow()
        val joinedDeskId = repository.joinDeskByInvite(
            uidB,
            activeInvite.inviteLink,
            profileB,
            15,
            1,
            15,
            nowEpochMs = t0 + 4000L
        ).getOrThrow()
        assertEquals(deskAfterCreate.id, joinedDeskId)

        // 2. Third user C cannot join full 2-person Desk or read Desk members/activities
        val thirdJoinAttempt = repository.joinDeskByInvite(uidC, activeInvite.rawCode, profileC, 0, 0, 0, nowEpochMs = t0 + 5000L)
        assertTrue(thirdJoinAttempt.isFailure)
        assertNull(repository.observeDeskMember(uidC, joinedDeskId, uidA).first())
        assertTrue(repository.observeDeskActivities(uidC, joinedDeskId).first().isEmpty())

        // 3. Privacy isolation: User B sets HIDDEN privacy, completes a secret task & focus session
        repository.updateProfile(uidB, privacyLevel = PrivacyLevel.HIDDEN).getOrThrow()
        val updatedB = repository.observeProfile(uidB).first()!!
        val liveDesk = repository.observeMyDesk(uidB).first()!!
        val secretTitle = "绝密考研复试提纲"
        val today = DateKeyUtils.todayKey()

        val taskId = repository.addTask(uidB, secretTitle, "专业课", today, 30).getOrThrow()
        val taskB = repository.observeTasks(uidB).first().first { it.id == taskId }

        // User A cannot delete or modify User B's private task
        assertTrue(repository.deleteTask(uidA, taskId).isFailure)
        assertTrue(repository.observeTasks(uidA).first().isEmpty())

        // User B checks off task and logs focus -> User A sees sanitized activity with zero title leakage
        repository.toggleTaskCompleted(uidB, taskB, updatedB, liveDesk).getOrThrow()
        repository.recordFocusSession(
            uid = uidB,
            draft = CompletedSessionDraft(
                sessionId = "s_b_1",
                mode = FocusMode.POMODORO,
                taskId = taskId,
                taskTitle = secretTitle,
                subject = "专业课",
                startedAtEpochMs = t0,
                endedAtEpochMs = t0 + 25 * 60_000L,
                durationSeconds = 25 * 60,
                durationMinutes = 25,
                completedRounds = 1,
                abandoned = false
            ),
            dateKey = today,
            profile = updatedB,
            desk = liveDesk,
            todayMinutesAfter = 40,
            streakDaysAfter = 2,
            totalFocusMinutesAfter = 40
        ).getOrThrow()

        val activitiesVisibleToA = repository.observeDeskActivities(uidA, joinedDeskId).first()
        assertTrue(activitiesVisibleToA.isNotEmpty())
        assertTrue(activitiesVisibleToA.none { it.displayText.contains(secretTitle) || it.displayText.contains("专业课") })

        val partnerCardForA = repository.observeDeskMember(uidA, joinedDeskId, uidB).first()
        assertNotNull(partnerCardForA)
        assertEquals(40L, partnerCardForA!!.todayMinutes)
        assertFalse(partnerCardForA.currentActivityLabel.contains(secretTitle))

        val deskSharedMinutes = repository.observeMyDesk(uidA).first()!!.totalSharedMinutes
        assertEquals(25L, deskSharedMinutes)

        // 4. Unpairing immediately revokes User B's access to Desk members & activities
        repository.unpairFromDesk(uidB, liveDesk).getOrThrow()
        assertNull(repository.observeMyDesk(uidB).first())
        assertNull(repository.observeDeskMember(uidB, joinedDeskId, uidA).first())
        assertTrue(repository.observeDeskActivities(uidB, joinedDeskId).first().isEmpty())
    }
}

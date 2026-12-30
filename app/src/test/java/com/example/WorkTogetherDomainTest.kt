package com.example

import com.example.domain.auth.LocalDevOtpAdapter
import com.example.domain.auth.OtpChannel
import com.example.domain.logic.DateKeyUtils
import com.example.domain.logic.FocusTimerConfig
import com.example.domain.logic.FocusTimerEngine
import com.example.domain.logic.FocusTimerState
import com.example.domain.logic.InviteCodeManager
import com.example.domain.logic.PrivacySanitizer
import com.example.domain.logic.StreakCalculator
import com.example.domain.logic.TimerPhase
import com.example.domain.model.FocusMode
import com.example.domain.model.PrivacyLevel
import com.example.domain.model.StudySession
import com.example.domain.model.StudyStatus
import com.example.domain.model.StudyTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class WorkTogetherDomainTest {

    // --- 1. FOCUS TIMER STATE MACHINE (TIMESTAMP-ANCHORED) ---

    @Test
    fun pomodoroTimer_remainsAccurateAcrossLockScreenAndPauseResume() {
        val base = 1_767_100_000_000L
        var state = FocusTimerEngine.updateConfig(
            FocusTimerState(),
            FocusTimerConfig(mode = FocusMode.POMODORO, totalRounds = 2, focusMinutesPerRound = 25, breakMinutes = 5)
        )
        state = FocusTimerEngine.selectTask(state, "t1", "英语阅读", "英语")
        state = FocusTimerEngine.startFocus(state, nowEpochMs = base, sessionId = "sess_lock_1")

        // Simulate 10 minutes elapsed while screen locked (no ticks fired)
        val after10Min = FocusTimerEngine.snapshot(state, base + 10 * 60_000L)
        assertEquals("15:00", after10Min.primaryClockText)
        assertEquals(TimerPhase.FOCUSING, after10Min.phase)

        // Pause at 10m, wait 40 minutes paused -> elapsed must NOT advance while paused
        state = FocusTimerEngine.pause(state, base + 10 * 60_000L)
        val duringPause = FocusTimerEngine.snapshot(state, base + 50 * 60_000L)
        assertEquals("15:00", duringPause.primaryClockText)
        assertEquals(TimerPhase.PAUSED_FOCUS, duringPause.phase)

        // Resume at t+50m, then jump +16m (exceeds remaining 15m focus -> auto enters BREAK with 1m elapsed!)
        state = FocusTimerEngine.resume(state, base + 50 * 60_000L)
        val reconciledBreak = FocusTimerEngine.reconcile(state, base + 66 * 60_000L)
        assertEquals(TimerPhase.BREAK, reconciledBreak.phase)
        assertEquals(1, reconciledBreak.completedRounds)
        val breakSnap = FocusTimerEngine.snapshot(reconciledBreak, base + 66 * 60_000L)
        assertEquals("04:00", breakSnap.primaryClockText)

        // Skip break -> immediately enters round 2 focusing
        val round2 = FocusTimerEngine.skipBreak(reconciledBreak, base + 66 * 60_000L)
        assertEquals(TimerPhase.FOCUSING, round2.phase)
        assertEquals(2, round2.currentRound)

        // Complete after 5 minutes of round 2 -> total focus = 25m + 5m = 30m
        val (reset, draft) = FocusTimerEngine.completeSession(round2, base + 71 * 60_000L, abandoned = false)
        assertEquals(TimerPhase.IDLE, reset.phase)
        assertNotNull(draft)
        assertEquals(30, draft!!.durationMinutes)
        assertEquals("sess_lock_1", draft.sessionId)
    }

    @Test
    fun stopwatchTimer_tracksTargetAndHandlesAbandon() {
        val base = 1_767_200_000_000L
        var state = FocusTimerEngine.updateConfig(
            FocusTimerState(),
            FocusTimerConfig(mode = FocusMode.STOPWATCH, stopwatchTargetMinutes = 30)
        )
        state = FocusTimerEngine.startFocus(state, base)

        val snap35 = FocusTimerEngine.snapshot(state, base + 35 * 60_000L)
        assertEquals("35:00", snap35.primaryClockText)
        assertTrue(snap35.targetReached)
        assertEquals(1.0f, snap35.progressFraction, 0.001f)

        val (afterAbandon, draft) = FocusTimerEngine.completeSession(state, base + 35 * 60_000L, abandoned = true)
        assertEquals(TimerPhase.IDLE, afterAbandon.phase)
        assertNull(draft)
    }

    // --- 2. STREAKS & WEEKLY DATE RINGS ---

    @Test
    fun streakCalculator_countsConsecutiveDaysIncludingYesterdayFallback() {
        val tz = TimeZone.getTimeZone("UTC")
        val sessions = listOf(
            StudySession(dateKey = "2026-12-27", durationMinutes = 30, status = "COMPLETED"),
            StudySession(dateKey = "2026-12-28", durationMinutes = 45, status = "COMPLETED"),
            StudySession(dateKey = "2026-12-29", durationMinutes = 25, status = "COMPLETED")
        )
        val tasks = listOf(
            StudyTask(dateKey = "2026-12-30", completed = true)
        )

        // All 4 consecutive days including today
        assertEquals(4, StreakCalculator.calculateCurrentStreak(sessions, tasks, "2026-12-30", tz))
        // Without today's check-in, still keeps yesterday's 3-day streak alive
        assertEquals(3, StreakCalculator.calculateCurrentStreak(sessions, emptyList(), "2026-12-30", tz))
        // Missing 2 days breaks streak
        assertEquals(0, StreakCalculator.calculateCurrentStreak(sessions, emptyList(), "2026-12-31", tz))
    }

    @Test
    fun weekRings_alwaysBuildsSevenMondayToSundaySlots() {
        val tz = TimeZone.getTimeZone("Asia/Shanghai")
        val now = DateKeyUtils.parseDateKey("2026-12-30", tz).timeInMillis
        val sessions = listOf(
            StudySession(dateKey = "2026-12-30", durationMinutes = 45, status = "COMPLETED")
        )
        val rings = StreakCalculator.buildWeekRings(sessions, emptyList(), dailyGoalMinutes = 90, nowEpochMs = now, timeZone = tz)
        assertEquals(7, rings.size)
        assertEquals("一", rings.first().shortWeekdayZh)
        assertEquals("日", rings.last().shortWeekdayZh)
        val todayRing = rings.first { it.isToday }
        assertEquals("2026-12-30", todayRing.dateKey)
        assertEquals(0.5f, todayRing.progressFraction, 0.01f)
    }

    // --- 3. INVITE CODES (HASH-ONLY, DEEP LINK, EXPIRATION) ---

    @Test
    fun inviteCodeManager_hashesNormalizedCodeAndValidatesExpiry() {
        val now = 1_767_100_000_000L
        val invite = InviteCodeManager.generateInvite(nowEpochMs = now, ttlMillis = 3_600_000L)

        assertEquals(InviteCodeManager.CODE_LENGTH, invite.rawCode.length)
        assertTrue(InviteCodeManager.isValidFormat(invite.rawCode))
        assertTrue(InviteCodeManager.isValidFormat(invite.inviteLink))
        assertEquals(64, invite.codeHash.length)
        assertNotEquals(invite.rawCode, invite.codeHash)

        // Link and lowercase/dashed input must produce identical SHA-256 hash
        val linkHash = InviteCodeManager.hashCode(invite.inviteLink)
        val messyHash = InviteCodeManager.hashCode(" ${invite.rawCode.lowercase().take(3)}-${invite.rawCode.lowercase().drop(3)} ")
        assertEquals(invite.codeHash, linkHash)
        assertEquals(invite.codeHash, messyHash)

        assertFalse(InviteCodeManager.isExpired(invite.expiresAtMillis, now + 1000L))
        assertTrue(InviteCodeManager.isExpired(invite.expiresAtMillis, now + 3_600_000L))
    }

    // --- 4. PRIVACY THREE TIERS (ZERO TITLE LEAKAGE) ---

    @Test
    fun privacySanitizer_neverLeaksHiddenTaskTitleOrSubject() {
        val secretTitle = "机密面试刷题清单"
        val subject = "算法"

        val fullPresence = PrivacySanitizer.sanitizePresenceLabel(PrivacyLevel.FULL_TASK, StudyStatus.FOCUSING, secretTitle, subject)
        assertTrue(fullPresence.contains(secretTitle))

        val subjectOnlyPresence = PrivacySanitizer.sanitizePresenceLabel(PrivacyLevel.SUBJECT_ONLY, StudyStatus.FOCUSING, secretTitle, subject)
        assertFalse("SUBJECT_ONLY must never leak task title", subjectOnlyPresence.contains(secretTitle))
        assertTrue(subjectOnlyPresence.contains(subject))

        val hiddenPresence = PrivacySanitizer.sanitizePresenceLabel(PrivacyLevel.HIDDEN, StudyStatus.FOCUSING, secretTitle, subject)
        assertFalse("HIDDEN must never leak task title", hiddenPresence.contains(secretTitle))
        assertFalse("HIDDEN must never leak subject", hiddenPresence.contains(subject))

        val subjectOnlyActivity = PrivacySanitizer.sanitizeFocusCompletedActivity("小满", PrivacyLevel.SUBJECT_ONLY, 25, secretTitle, subject)
        assertFalse(subjectOnlyActivity.contains(secretTitle))
        assertTrue(subjectOnlyActivity.contains(subject))

        val hiddenCheckIn = PrivacySanitizer.sanitizeCheckInActivity("小满", PrivacyLevel.HIDDEN, secretTitle, subject)
        assertFalse(hiddenCheckIn.contains(secretTitle))
        assertFalse(hiddenCheckIn.contains(subject))
    }

    // --- 5. LOCAL DEV OTP ADAPTER ---

    @Test
    fun localDevOtpAdapter_validatesFormatExpiryAndCode() {
        val adapter = LocalDevOtpAdapter(ttlMillis = 60_000L)
        val t0 = 1_767_100_000_000L

        val badPhone = adapter.sendCode(OtpChannel.PHONE, "abc", t0)
        assertFalse(badPhone.accepted)

        val okEmail = adapter.sendCode(OtpChannel.EMAIL, "study@example.com", t0)
        assertTrue(okEmail.accepted)
        val code = okEmail.devPreviewCode!!

        assertTrue(adapter.verifyCode(OtpChannel.EMAIL, "study@example.com", "000000", t0 + 1000L).isFailure)
        assertTrue(adapter.verifyCode(OtpChannel.EMAIL, "study@example.com", code, t0 + 1000L).isSuccess)
        // Replay rejected after consumption
        assertTrue(adapter.verifyCode(OtpChannel.EMAIL, "study@example.com", code, t0 + 2000L).isFailure)

        val expiring = adapter.sendCode(OtpChannel.PHONE, "13800138000", t0)
        assertTrue(adapter.verifyCode(OtpChannel.PHONE, "13800138000", expiring.devPreviewCode!!, t0 + 61_000L).isFailure)
    }
}

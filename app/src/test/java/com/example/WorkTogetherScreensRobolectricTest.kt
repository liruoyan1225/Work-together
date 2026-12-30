package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.domain.auth.LocalDevOtpAdapter
import com.example.domain.auth.OtpChannel
import com.example.domain.logic.DateKeyUtils
import com.example.domain.logic.FocusTimerEngine
import com.example.domain.logic.FocusTimerState
import com.example.domain.logic.StreakCalculator
import com.example.domain.model.Desk
import com.example.domain.model.DeskActivity
import com.example.domain.model.DeskMember
import com.example.domain.model.PrivacyLevel
import com.example.domain.model.StudyStatus
import com.example.domain.model.StudyTask
import com.example.domain.model.UserProfile
import com.example.ui.DeskUiState
import com.example.ui.HomeSummary
import com.example.ui.screens.DeskScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.WorkTogetherTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w390dp-h844dp-xxhdpi") // Exact 390x844 phone viewport; pinned to SDK 36 for Robolectric 4.16.1
class WorkTogetherScreensRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun loginScreen_rendersPhoneAndEmailOtpWithoutGoogleSignIn() {
        val adapter = LocalDevOtpAdapter()
        var loggedChannel: OtpChannel? = null
        var loggedContact: String? = null

        composeRule.setContent {
            WorkTogetherTheme {
                LoginScreen(
                    otpAdapter = adapter,
                    onVerifiedLogin = { ch, contact ->
                        loggedChannel = ch
                        loggedContact = contact
                    }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("login_twin_tomato_icon").assertIsDisplayed()
        composeRule.onNodeWithTag("login_brand_title").assertIsDisplayed()
        composeRule.onNodeWithText("Work Together").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertDoesNotExist()
        composeRule.onNodeWithTag("login_tab_phone").assertIsDisplayed()
        composeRule.onNodeWithTag("login_tab_email").assertIsDisplayed()

        // Switch to Email OTP login, request local dev code, tap quick-fill, and submit
        composeRule.onNodeWithTag("login_tab_email").performClick()
        composeRule.onNodeWithTag("login_contact_input").performTextInput("study@example.com")
        composeRule.onNodeWithTag("login_send_code_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("login_dev_otp_hint").assertIsDisplayed()
        composeRule.onNodeWithTag("login_fill_dev_code_button").performClick()
        composeRule.onNodeWithTag("otp_login_submit_button").performClick()
        composeRule.waitForIdle()

        assertEquals(OtpChannel.EMAIL, loggedChannel)
        assertEquals("study@example.com", loggedContact)
    }

    @Test
    fun homeScreen_rendersWeekRingsProgressStatsAndTasks() {
        val today = DateKeyUtils.todayKey()
        val task = StudyTask(
            id = "t_1",
            userId = "u1",
            title = "精读英语阅读",
            subject = "英语",
            dateKey = today,
            estimatedMinutes = 30L,
            completed = false
        )
        val summary = HomeSummary(
            todayDateKey = today,
            weekRings = StreakCalculator.buildWeekRings(emptyList(), listOf(task), 90),
            todayMinutes = 45,
            dailyGoalMinutes = 90,
            streakDays = 5,
            todayTasks = listOf(task),
            completedTodayTaskCount = 0,
            currentStatus = StudyStatus.IDLE
        )

        var toggled = false
        composeRule.setContent {
            WorkTogetherTheme {
                HomeScreen(
                    profile = UserProfile(userId = "u1", displayName = "小满"),
                    summary = summary,
                    onAddTask = { _, _, _ -> },
                    onUpdateTask = { _, _, _, _ -> },
                    onToggleTask = { toggled = true },
                    onDeleteTask = {},
                    onStartFocusForTask = {},
                    onQuickStartFocus = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("home_week_rings_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_today_progress_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_stat_cards_row").assertIsDisplayed()
        composeRule.onNodeWithText("精读英语阅读").assertIsDisplayed()
        composeRule.onNodeWithTag("task_toggle_t_1").performClick()
        assertTrue(toggled)
    }

    @Test
    fun focusScreen_rendersClockModesAndStartAction() {
        val timerState = FocusTimerState()
        val snapshot = FocusTimerEngine.snapshot(timerState, System.currentTimeMillis())
        var started = false

        composeRule.setContent {
            WorkTogetherTheme {
                FocusScreen(
                    profile = UserProfile(userId = "u1", privacyLevel = PrivacyLevel.SUBJECT_ONLY.name),
                    todayTasks = emptyList(),
                    timerState = timerState,
                    snapshot = snapshot,
                    onUpdateConfig = {},
                    onSelectTaskOrSubject = { _, _, _ -> },
                    onStart = { started = true },
                    onPause = {},
                    onResume = {},
                    onEnterBreak = {},
                    onSkipBreak = {},
                    onComplete = {},
                    onAbandon = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("25:00").assertIsDisplayed()
        composeRule.onNodeWithTag("focus_mode_pomodoro").assertIsDisplayed()
        composeRule.onNodeWithTag("focus_mode_stopwatch").assertIsDisplayed()
        composeRule.onNodeWithTag("focus_start_button").performScrollTo().performClick()
        assertTrue(started)
    }

    @Test
    fun deskScreen_titleIsStrictlyDeskAndSupportsPokeAndReactions() {
        val desk = Desk(id = "d1", ownerUid = "u1", memberUids = listOf("u1", "u2"), totalSharedMinutes = 180)
        val me = DeskMember(userId = "u1", deskId = "d1", displayName = "小满", todayMinutes = 45, dailyGoalMinutes = 90)
        val partner = DeskMember(
            userId = "u2",
            deskId = "d1",
            displayName = "阿梨",
            status = StudyStatus.FOCUSING.name,
            currentActivityLabel = "正在学习 · 数学",
            todayMinutes = 60,
            dailyGoalMinutes = 90
        )
        val activity = DeskActivity(
            id = "a1",
            deskId = "d1",
            actorUid = "u2",
            actorName = "阿梨",
            memberUids = listOf("u1", "u2"),
            displayText = "阿梨 完成了 25 分钟 数学 专注",
            dateKey = DateKeyUtils.todayKey()
        )
        var poked = false

        composeRule.setContent {
            WorkTogetherTheme {
                DeskScreen(
                    currentUserId = "u1",
                    deskUiState = DeskUiState(desk = desk, myMember = me, partnerMember = partner, todayActivities = listOf(activity)),
                    pendingInviteCode = null,
                    onClearPendingInviteCode = {},
                    onCreateDesk = {},
                    onJoinDesk = {},
                    onRefreshInvite = {},
                    onUnpairDesk = {},
                    onPokePartner = { poked = true },
                    onToggleReaction = { _, _ -> },
                    onShowMessage = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("desk_title_text").assertIsDisplayed()
        composeRule.onNodeWithText("Desk").assertIsDisplayed()
        composeRule.onNodeWithTag("desk_member_partner_card").assertIsDisplayed()
        composeRule.onNodeWithTag("desk_poke_partner_button").performClick()
        assertTrue(poked)
    }

    @Test
    fun profileScreen_showsThreeTierPrivacyAndLivePreview() {
        var selectedPrivacy: PrivacyLevel? = null
        val otp = LocalDevOtpAdapter()
        composeRule.setContent {
            WorkTogetherTheme {
                ProfileScreen(
                    profile = UserProfile(userId = "u1", displayName = "小满", privacyLevel = PrivacyLevel.HIDDEN.name),
                    loginIdentityLabel = "手机号 · 13800138000",
                    desk = null,
                    onSaveNicknameAndAvatar = { _, _, _, _ -> },
                    onSaveDailyGoal = {},
                    onSaveSubjects = {},
                    onSavePrivacy = { selectedPrivacy = it },
                    onSaveReminder = { _, _, _ -> },
                    onSendBindingOtp = { ch, t -> otp.sendCode(ch, t) },
                    onVerifyAndBindContact = { _, _, _, _ -> },
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("小满").assertIsDisplayed()
        composeRule.onNodeWithTag("privacy_option_hidden").assertIsDisplayed()
        composeRule.onNodeWithText("伙伴端展示预览：专注学习中").assertIsDisplayed()
        composeRule.onNodeWithTag("privacy_option_subject_only").performClick()
        assertTrue(selectedPrivacy == PrivacyLevel.SUBJECT_ONLY)
    }
}

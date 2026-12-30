package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FocusTimerPreferencesStore
import com.example.data.WorkTogetherRepository
import com.example.domain.auth.LocalDevOtpAdapter
import com.example.domain.auth.OtpChannel
import com.example.domain.auth.OtpChallengeResult
import com.example.domain.auth.OtpVerificationAdapter
import com.example.domain.logic.DateKeyUtils
import com.example.domain.logic.FocusDisplaySnapshot
import com.example.domain.logic.FocusTimerConfig
import com.example.domain.logic.FocusTimerEngine
import com.example.domain.logic.FocusTimerState
import com.example.domain.logic.InviteCodeManager
import com.example.domain.logic.StreakCalculator
import com.example.domain.logic.TimerPhase
import com.example.domain.model.Desk
import com.example.domain.model.DeskActivity
import com.example.domain.model.DeskMember
import com.example.domain.model.FocusMode
import com.example.domain.model.PrivacyLevel
import com.example.domain.model.StudySession
import com.example.domain.model.StudyStatus
import com.example.domain.model.StudyTask
import com.example.domain.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class MainTab(val labelZh: String) {
    HOME("首页"),
    FOCUS("专注"),
    DESK("伙伴"),
    PROFILE("我的")
}

sealed interface DataLoadState<out T> {
    data object Loading : DataLoadState<Nothing>
    data class Ready<T>(val data: T) : DataLoadState<T>
    data class Error(val message: String) : DataLoadState<Nothing>
}

data class HomeSummary(
    val todayDateKey: String = DateKeyUtils.todayKey(),
    val weekRings: List<StreakCalculator.DayRingSummary> = emptyList(),
    val todayMinutes: Int = 0,
    val dailyGoalMinutes: Int = 90,
    val streakDays: Int = 0,
    val totalFocusMinutes: Int = 0,
    val todayTasks: List<StudyTask> = emptyList(),
    val completedTodayTaskCount: Int = 0,
    val currentStatus: StudyStatus = StudyStatus.IDLE
) {
    val progressFraction: Float
        get() = (todayMinutes.toFloat() / dailyGoalMinutes.coerceAtLeast(10)).coerceIn(0f, 1f)
}

data class DeskUiState(
    val desk: Desk? = null,
    val myMember: DeskMember? = null,
    val partnerMember: DeskMember? = null,
    val todayActivities: List<DeskActivity> = emptyList(),
    val latestGeneratedInvite: InviteCodeManager.GeneratedInvite? = null,
    val isBusy: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class WorkTogetherViewModel(
    private val repository: WorkTogetherRepository,
    private val timerStore: FocusTimerPreferencesStore,
    val currentUserId: String,
    private val fallbackDisplayName: String,
    private val initialBoundPhone: String? = null,
    private val initialBoundEmail: String? = null,
    private val otpAdapter: OtpVerificationAdapter = LocalDevOtpAdapter()
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _pendingInviteCode = MutableStateFlow<String?>(null)
    val pendingInviteCode: StateFlow<String?> = _pendingInviteCode.asStateFlow()

    private val _latestGeneratedInvite = MutableStateFlow<InviteCodeManager.GeneratedInvite?>(null)
    private val _deskBusy = MutableStateFlow(false)

    // Timestamp-based Focus Timer State
    private val _timerState = MutableStateFlow(FocusTimerState())
    val timerState: StateFlow<FocusTimerState> = _timerState.asStateFlow()

    private val _clockNowMs = MutableStateFlow(System.currentTimeMillis())

    val timerSnapshot: StateFlow<FocusDisplaySnapshot> = combine(_timerState, _clockNowMs) { st, now ->
        FocusTimerEngine.snapshot(st, now)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = FocusTimerEngine.snapshot(FocusTimerState(), System.currentTimeMillis())
    )

    private fun <T> Flow<T>.toSafeState(
        tag: String,
        initial: DataLoadState<T> = DataLoadState.Loading
    ): StateFlow<DataLoadState<T>> =
        map<T, DataLoadState<T>> { DataLoadState.Ready(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Stream error [$tag]", error)
                emit(DataLoadState.Error(error.localizedMessage ?: "读取数据时出错，请重试"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = initial
            )

    val profileState: StateFlow<DataLoadState<UserProfile?>> =
        repository.observeProfile(currentUserId).toSafeState("profile")

    val tasksState: StateFlow<DataLoadState<List<StudyTask>>> =
        repository.observeTasks(currentUserId).toSafeState("tasks")

    val sessionsState: StateFlow<DataLoadState<List<StudySession>>> =
        repository.observeSessions(currentUserId).toSafeState("sessions")

    val deskState: StateFlow<DataLoadState<Desk?>> =
        repository.observeMyDesk(currentUserId).toSafeState("desk")

    val homeSummary: StateFlow<HomeSummary> = combine(
        profileState,
        tasksState,
        sessionsState,
        timerState
    ) { profLoad, tasksLoad, sessionsLoad, timer ->
        val profile = (profLoad as? DataLoadState.Ready)?.data
        val allTasks = (tasksLoad as? DataLoadState.Ready)?.data.orEmpty()
        val allSessions = (sessionsLoad as? DataLoadState.Ready)?.data.orEmpty()
        val todayKey = DateKeyUtils.todayKey()
        val goal = profile?.goalMinutesInt ?: 90
        val minsByDate = StreakCalculator.minutesByDate(allSessions)
        val todayMins = minsByDate[todayKey] ?: 0
        val totalMins = allSessions.filter { it.status == "COMPLETED" }.sumOf { it.durationMinutes.toInt() }
        val streak = StreakCalculator.calculateCurrentStreak(allSessions, allTasks, todayKey)
        val rings = StreakCalculator.buildWeekRings(allSessions, allTasks, goal)
        val todayTasks = allTasks.filter { it.dateKey == todayKey }
        val status = when {
            timer.phase == TimerPhase.FOCUSING || timer.phase == TimerPhase.PAUSED_FOCUS -> StudyStatus.FOCUSING
            timer.phase == TimerPhase.BREAK || timer.phase == TimerPhase.PAUSED_BREAK -> StudyStatus.BREAK
            todayMins >= goal -> StudyStatus.GOAL_REACHED
            else -> StudyStatus.IDLE
        }
        HomeSummary(
            todayDateKey = todayKey,
            weekRings = rings,
            todayMinutes = todayMins,
            dailyGoalMinutes = goal,
            streakDays = streak,
            totalFocusMinutes = totalMins,
            todayTasks = todayTasks,
            completedTodayTaskCount = todayTasks.count { it.completed },
            currentStatus = status
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = HomeSummary()
    )

    private val myMemberFlow: Flow<DeskMember?> = deskState.flatMapLatest { load ->
        val desk = (load as? DataLoadState.Ready)?.data
        if (desk == null) flowOf(null)
        else repository.observeDeskMember(currentUserId, desk.id, currentUserId).catch { error ->
            if (error is CancellationException) throw error
            emit(null)
        }
    }

    private val partnerMemberFlow: Flow<DeskMember?> = deskState.flatMapLatest { load ->
        val desk = (load as? DataLoadState.Ready)?.data
        val partnerUid = desk?.memberUids?.firstOrNull { it != currentUserId }
        if (desk == null || partnerUid == null) flowOf(null)
        else repository.observeDeskMember(currentUserId, desk.id, partnerUid).catch { error ->
            if (error is CancellationException) throw error
            emit(null)
        }
    }

    private val deskActivitiesFlow: Flow<List<DeskActivity>> = deskState.flatMapLatest { load ->
        val desk = (load as? DataLoadState.Ready)?.data
        if (desk == null) flowOf(emptyList())
        else repository.observeDeskActivities(currentUserId, desk.id).catch { error ->
            if (error is CancellationException) throw error
            emit(emptyList())
        }
    }

    val deskUiState: StateFlow<DeskUiState> = combine(
        deskState,
        myMemberFlow,
        partnerMemberFlow,
        deskActivitiesFlow,
        _latestGeneratedInvite,
        _deskBusy
    ) { values ->
        val deskLoad = values[0] as DataLoadState<*>
        val desk = (deskLoad as? DataLoadState.Ready<*>)?.data as? Desk
        val myMember = values[1] as? DeskMember
        val partnerMember = values[2] as? DeskMember
        @Suppress("UNCHECKED_CAST")
        val activities = values[3] as List<DeskActivity>
        val latestInvite = values[4] as? InviteCodeManager.GeneratedInvite
        val busy = values[5] as Boolean
        val todayKey = DateKeyUtils.todayKey()
        DeskUiState(
            desk = desk,
            myMember = myMember,
            partnerMember = partnerMember,
            todayActivities = activities.filter { it.dateKey == todayKey }.take(30),
            latestGeneratedInvite = latestInvite,
            isBusy = busy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = DeskUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(
                uid = currentUserId,
                fallbackDisplayName = fallbackDisplayName,
                boundPhone = initialBoundPhone,
                boundEmail = initialBoundEmail
            )
        }
        viewModelScope.launch {
            val saved = timerStore.load(currentUserId)
            val reconciled = FocusTimerEngine.reconcile(saved, System.currentTimeMillis())
            _timerState.value = reconciled
            if (reconciled != saved) {
                timerStore.save(currentUserId, reconciled)
            }
        }
        // Wall-clock refresh loop: never accumulates ticks; always computes from timestamps
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                _clockNowMs.value = now
                val current = _timerState.value
                if (current.isActive) {
                    val reconciled = FocusTimerEngine.reconcile(current, now)
                    if (reconciled.phase != current.phase || reconciled.currentRound != current.currentRound) {
                        _timerState.value = reconciled
                        timerStore.save(currentUserId, reconciled)
                        if (reconciled.phase == TimerPhase.FINISHED) {
                            completeFocusSession(abandoned = false)
                        } else {
                            syncCurrentPresenceToDesk()
                        }
                    }
                }
                delay(500L)
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun setPendingInviteFromDeepLink(rawCode: String) {
        val normalized = InviteCodeManager.normalizeInputCode(rawCode)
        if (normalized.isNotBlank()) {
            _pendingInviteCode.value = normalized
            _selectedTab.value = MainTab.DESK
        }
    }

    fun clearPendingInviteCode() {
        _pendingInviteCode.value = null
    }

    fun onAppResumed() {
        val now = System.currentTimeMillis()
        _clockNowMs.value = now
        val current = _timerState.value
        if (current.isActive) {
            val reconciled = FocusTimerEngine.reconcile(current, now)
            if (reconciled != current) {
                _timerState.value = reconciled
                viewModelScope.launch {
                    timerStore.save(currentUserId, reconciled)
                    if (reconciled.phase == TimerPhase.FINISHED) {
                        completeFocusSession(abandoned = false)
                    } else {
                        syncCurrentPresenceToDesk()
                    }
                }
            }
        }
    }

    // --- ONBOARDING & PROFILE ---

    fun completeOnboarding(
        displayName: String,
        avatarPreset: String,
        avatarLocalUri: String?,
        dailyGoalMinutes: Int,
        subjects: List<String>,
        createDesk: Boolean,
        joinCode: String?
    ) {
        viewModelScope.launch {
            val updateRes = repository.updateProfile(
                uid = currentUserId,
                displayName = displayName,
                avatarPreset = avatarPreset,
                avatarLocalUri = avatarLocalUri,
                dailyGoalMinutes = dailyGoalMinutes,
                subjects = subjects,
                onboardingCompleted = true
            )
            if (updateRes.isFailure) {
                _snackbarMessage.value = updateRes.exceptionOrNull()?.localizedMessage ?: "保存引导设置失败"
                return@launch
            }
            val currentProfile = ((profileState.value as? DataLoadState.Ready)?.data ?: UserProfile(userId = currentUserId))
                .copy(
                    displayName = displayName.trim().ifBlank { "番茄同学" },
                    avatarPreset = avatarPreset,
                    dailyGoalMinutes = dailyGoalMinutes.toLong(),
                    subjects = subjects,
                    onboardingCompleted = true
                )
            val summary = homeSummary.value
            if (createDesk) {
                repository.createDeskWithInvite(
                    uid = currentUserId,
                    profile = currentProfile,
                    todayMinutes = summary.todayMinutes,
                    streakDays = summary.streakDays,
                    totalFocusMinutes = summary.totalFocusMinutes
                ).onSuccess { invite ->
                    _latestGeneratedInvite.value = invite
                    _snackbarMessage.value = "双人 Desk 已创建，邀请码已生成"
                }.onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "创建 Desk 失败"
                }
            } else if (!joinCode.isNullOrBlank()) {
                repository.joinDeskByInvite(
                    uid = currentUserId,
                    rawOrLink = joinCode,
                    profile = currentProfile,
                    todayMinutes = summary.todayMinutes,
                    streakDays = summary.streakDays,
                    totalFocusMinutes = summary.totalFocusMinutes
                ).onSuccess {
                    _snackbarMessage.value = "成功加入伙伴的 Desk！"
                }.onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "加入 Desk 失败"
                }
            }
        }
    }

    fun updateProfileSettings(
        displayName: String? = null,
        avatarPreset: String? = null,
        avatarLocalUri: String? = null,
        clearAvatarLocalUri: Boolean = false,
        dailyGoalMinutes: Int? = null,
        subjects: List<String>? = null,
        privacyLevel: PrivacyLevel? = null,
        reminderEnabled: Boolean? = null,
        reminderHour: Int? = null,
        reminderMinute: Int? = null,
        boundPhone: String? = null,
        boundEmail: String? = null
    ) {
        viewModelScope.launch {
            val res = repository.updateProfile(
                uid = currentUserId,
                displayName = displayName,
                avatarPreset = avatarPreset,
                avatarLocalUri = avatarLocalUri,
                clearAvatarLocalUri = clearAvatarLocalUri,
                dailyGoalMinutes = dailyGoalMinutes,
                subjects = subjects,
                privacyLevel = privacyLevel,
                reminderEnabled = reminderEnabled,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                boundPhone = boundPhone,
                boundEmail = boundEmail
            )
            if (res.isSuccess) {
                _snackbarMessage.value = "设置已保存"
                // Immediately re-sanitize Desk presence if profile/privacy/goal changed
                val existing = (profileState.value as? DataLoadState.Ready)?.data
                if (existing != null) {
                    val updatedProfile = existing.copy(
                        displayName = displayName ?: existing.displayName,
                        avatarPreset = avatarPreset ?: existing.avatarPreset,
                        dailyGoalMinutes = dailyGoalMinutes?.toLong() ?: existing.dailyGoalMinutes,
                        privacyLevel = privacyLevel?.name ?: existing.privacyLevel
                    )
                    syncCurrentPresenceToDesk(overrideProfile = updatedProfile)
                }
            } else {
                _snackbarMessage.value = res.exceptionOrNull()?.localizedMessage ?: "保存设置失败"
            }
        }
    }

    // --- ACCOUNT BINDING OTP (DEV ADAPTER / ENV-CONFIGURED GATEWAY) ---

    fun sendBindingOtp(channel: OtpChannel, target: String): OtpChallengeResult {
        return otpAdapter.sendCode(channel, target)
    }

    fun verifyAndBindContact(channel: OtpChannel, target: String, code: String, onDone: (Boolean, String) -> Unit) {
        val verifyRes = otpAdapter.verifyCode(channel, target, code)
        if (verifyRes.isFailure) {
            onDone(false, verifyRes.exceptionOrNull()?.localizedMessage ?: "验证失败")
            return
        }
        viewModelScope.launch {
            val saveRes = when (channel) {
                OtpChannel.PHONE -> repository.updateProfile(uid = currentUserId, boundPhone = target.trim())
                OtpChannel.EMAIL -> repository.updateProfile(uid = currentUserId, boundEmail = target.trim())
            }
            if (saveRes.isSuccess) {
                onDone(true, "${channel.labelZh}已验证并绑定")
            } else {
                onDone(false, saveRes.exceptionOrNull()?.localizedMessage ?: "保存绑定信息失败")
            }
        }
    }

    // --- TASKS ---

    fun addTask(title: String, subject: String, estimatedMinutes: Int) {
        viewModelScope.launch {
            repository.addTask(
                uid = currentUserId,
                title = title,
                subject = subject,
                dateKey = DateKeyUtils.todayKey(),
                estimatedMinutes = estimatedMinutes
            ).onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "添加任务失败"
            }
        }
    }

    fun updateTask(taskId: String, title: String, subject: String, estimatedMinutes: Int) {
        viewModelScope.launch {
            repository.updateTask(currentUserId, taskId, title, subject, estimatedMinutes)
                .onFailure { err -> _snackbarMessage.value = err.localizedMessage ?: "更新任务失败" }
        }
    }

    fun toggleTaskCompleted(task: StudyTask) {
        viewModelScope.launch {
            val profile = (profileState.value as? DataLoadState.Ready)?.data
            val desk = (deskState.value as? DataLoadState.Ready)?.data
            repository.toggleTaskCompleted(currentUserId, task, profile, desk)
                .onFailure { err -> _snackbarMessage.value = err.localizedMessage ?: "打卡操作失败" }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(currentUserId, taskId)
                .onFailure { err -> _snackbarMessage.value = err.localizedMessage ?: "删除任务失败" }
        }
    }

    fun startFocusForTask(task: StudyTask) {
        val next = FocusTimerEngine.selectTask(_timerState.value, task.id, task.title, task.subject)
        _timerState.value = next
        _selectedTab.value = MainTab.FOCUS
        viewModelScope.launch { timerStore.save(currentUserId, next) }
    }

    // --- FOCUS TIMER ACTIONS ---

    fun updateTimerConfig(config: FocusTimerConfig) {
        val next = FocusTimerEngine.updateConfig(_timerState.value, config)
        _timerState.value = next
        viewModelScope.launch { timerStore.save(currentUserId, next) }
    }

    fun selectFocusTaskOrSubject(taskId: String?, taskTitle: String?, subject: String) {
        val next = FocusTimerEngine.selectTask(_timerState.value, taskId, taskTitle, subject)
        _timerState.value = next
        viewModelScope.launch {
            timerStore.save(currentUserId, next)
            if (next.isActive) syncCurrentPresenceToDesk()
        }
    }

    fun startFocus() {
        val now = System.currentTimeMillis()
        val next = FocusTimerEngine.startFocus(_timerState.value, now)
        _timerState.value = next
        _clockNowMs.value = now
        viewModelScope.launch {
            timerStore.save(currentUserId, next)
            syncCurrentPresenceToDesk()
        }
    }

    fun pauseFocus() {
        val now = System.currentTimeMillis()
        val next = FocusTimerEngine.pause(_timerState.value, now)
        _timerState.value = next
        _clockNowMs.value = now
        viewModelScope.launch { timerStore.save(currentUserId, next) }
    }

    fun resumeFocus() {
        val now = System.currentTimeMillis()
        val next = FocusTimerEngine.resume(_timerState.value, now)
        _timerState.value = next
        _clockNowMs.value = now
        viewModelScope.launch {
            timerStore.save(currentUserId, next)
            syncCurrentPresenceToDesk()
        }
    }

    fun enterBreak() {
        val now = System.currentTimeMillis()
        val next = FocusTimerEngine.startBreakManually(_timerState.value, now)
        _timerState.value = next
        _clockNowMs.value = now
        viewModelScope.launch {
            timerStore.save(currentUserId, next)
            syncCurrentPresenceToDesk()
        }
    }

    fun skipBreak() {
        val now = System.currentTimeMillis()
        val next = FocusTimerEngine.skipBreak(_timerState.value, now)
        _timerState.value = next
        _clockNowMs.value = now
        viewModelScope.launch {
            timerStore.save(currentUserId, next)
            syncCurrentPresenceToDesk()
        }
    }

    fun completeFocusSession(abandoned: Boolean) {
        val now = System.currentTimeMillis()
        val (resetState, draft) = FocusTimerEngine.completeSession(_timerState.value, now, abandoned)
        _timerState.value = resetState
        _clockNowMs.value = now
        viewModelScope.launch {
            timerStore.save(currentUserId, resetState)
            if (draft != null && !abandoned) {
                val profile = (profileState.value as? DataLoadState.Ready)?.data
                val desk = (deskState.value as? DataLoadState.Ready)?.data
                val summary = homeSummary.value
                val nextToday = summary.todayMinutes + draft.durationMinutes
                val nextTotal = summary.totalFocusMinutes + draft.durationMinutes
                val nextStreak = summary.streakDays.coerceAtLeast(1)
                repository.recordFocusSession(
                    uid = currentUserId,
                    draft = draft,
                    dateKey = DateKeyUtils.todayKey(now),
                    profile = profile,
                    desk = desk,
                    todayMinutesAfter = nextToday,
                    streakDaysAfter = nextStreak,
                    totalFocusMinutesAfter = nextTotal
                ).onSuccess {
                    _snackbarMessage.value = "已记录 ${draft.durationMinutes} 分钟专注！"
                }.onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "保存专注记录失败"
                }
            } else {
                syncCurrentPresenceToDesk()
                _snackbarMessage.value = if (abandoned) "已放弃本次专注" else "专注时间不足 10 秒，未计入记录"
            }
        }
    }

    // --- DESK PAIRING, POKE & REACTIONS ---

    fun createDesk() {
        val profile = (profileState.value as? DataLoadState.Ready)?.data ?: return
        val summary = homeSummary.value
        viewModelScope.launch {
            _deskBusy.value = true
            repository.createDeskWithInvite(
                uid = currentUserId,
                profile = profile,
                todayMinutes = summary.todayMinutes,
                streakDays = summary.streakDays,
                totalFocusMinutes = summary.totalFocusMinutes
            ).onSuccess { invite ->
                _latestGeneratedInvite.value = invite
                _snackbarMessage.value = "已创建双人 Desk，复制邀请码发给好友吧"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "创建 Desk 失败"
            }
            _deskBusy.value = false
        }
    }

    fun refreshInviteCode() {
        val desk = (deskState.value as? DataLoadState.Ready)?.data ?: return
        viewModelScope.launch {
            _deskBusy.value = true
            repository.refreshDeskInvite(currentUserId, desk)
                .onSuccess { invite ->
                    _latestGeneratedInvite.value = invite
                    _snackbarMessage.value = "邀请码已刷新，旧邀请码已失效"
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "刷新邀请码失败"
                }
            _deskBusy.value = false
        }
    }

    fun joinDesk(rawOrLink: String) {
        val profile = (profileState.value as? DataLoadState.Ready)?.data ?: return
        val summary = homeSummary.value
        viewModelScope.launch {
            _deskBusy.value = true
            repository.joinDeskByInvite(
                uid = currentUserId,
                rawOrLink = rawOrLink,
                profile = profile,
                todayMinutes = summary.todayMinutes,
                streakDays = summary.streakDays,
                totalFocusMinutes = summary.totalFocusMinutes
            ).onSuccess {
                _pendingInviteCode.value = null
                _snackbarMessage.value = "配对成功！欢迎加入双人 Desk"
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "加入失败"
            }
            _deskBusy.value = false
        }
    }

    fun unpairDesk() {
        val desk = (deskState.value as? DataLoadState.Ready)?.data ?: return
        viewModelScope.launch {
            _deskBusy.value = true
            repository.unpairFromDesk(currentUserId, desk)
                .onSuccess {
                    _latestGeneratedInvite.value = null
                    _snackbarMessage.value = "已解除双人 Desk 关系"
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "解除关系失败"
                }
            _deskBusy.value = false
        }
    }

    fun pokePartner() {
        val profile = (profileState.value as? DataLoadState.Ready)?.data ?: return
        val ui = deskUiState.value
        val desk = ui.desk ?: return
        val partner = ui.partnerMember ?: return
        viewModelScope.launch {
            repository.pokePartner(currentUserId, profile, desk, partner.userId, partner.displayName)
                .onSuccess { _snackbarMessage.value = "轻轻戳了戳 ${partner.displayName} 🍅" }
                .onFailure { err -> _snackbarMessage.value = err.localizedMessage ?: "戳一下失败" }
        }
    }

    fun toggleReaction(activity: DeskActivity, emoji: String) {
        val desk = (deskState.value as? DataLoadState.Ready)?.data ?: return
        viewModelScope.launch {
            repository.toggleActivityReaction(currentUserId, desk.id, activity, emoji)
                .onFailure { err -> _snackbarMessage.value = err.localizedMessage ?: "反应同步失败" }
        }
    }

    private suspend fun syncCurrentPresenceToDesk(overrideProfile: UserProfile? = null) {
        val profile = overrideProfile ?: (profileState.value as? DataLoadState.Ready)?.data ?: return
        val desk = (deskState.value as? DataLoadState.Ready)?.data ?: return
        if (currentUserId !in desk.memberUids) return
        val summary = homeSummary.value
        val timer = _timerState.value
        val status = when {
            timer.phase == TimerPhase.FOCUSING || timer.phase == TimerPhase.PAUSED_FOCUS -> StudyStatus.FOCUSING
            timer.phase == TimerPhase.BREAK || timer.phase == TimerPhase.PAUSED_BREAK -> StudyStatus.BREAK
            summary.todayMinutes >= profile.goalMinutesInt -> StudyStatus.GOAL_REACHED
            else -> StudyStatus.IDLE
        }
        repository.updateMyDeskPresence(
            uid = currentUserId,
            deskId = desk.id,
            profile = profile,
            status = status,
            taskTitle = if (status == StudyStatus.FOCUSING) timer.linkedTaskTitle else null,
            subject = if (status == StudyStatus.FOCUSING) timer.linkedSubject else null,
            todayMinutes = summary.todayMinutes,
            streakDays = summary.streakDays,
            totalFocusMinutes = summary.totalFocusMinutes
        )
    }

    companion object {
        private const val TAG = "WorkTogetherVM"
    }
}

package com.example.data

import androidx.room.withTransaction
import com.example.data.local.DeskActivityEntity
import com.example.data.local.DeskEntity
import com.example.data.local.DeskInviteEntity
import com.example.data.local.DeskMemberEntity
import com.example.data.local.StudySessionEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.WorkTogetherDatabase
import com.example.domain.logic.CompletedSessionDraft
import com.example.domain.logic.DateKeyUtils
import com.example.domain.logic.InviteCodeManager
import com.example.domain.logic.PrivacySanitizer
import com.example.domain.model.ActivityType
import com.example.domain.model.AvatarPreset
import com.example.domain.model.DefaultSubjects
import com.example.domain.model.Desk
import com.example.domain.model.DeskActivity
import com.example.domain.model.DeskMember
import com.example.domain.model.PrivacyLevel
import com.example.domain.model.StudySession
import com.example.domain.model.StudyStatus
import com.example.domain.model.StudyTask
import com.example.domain.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Room-backed repository for Work Together.
 * Enforces strict row-level isolation:
 * - Private tables (user_profiles, study_tasks, study_sessions) are scoped exclusively to uid.
 * - Shared tables (desks, desk_members, desk_activities) verify current Desk membership on every read/write.
 * - Invite codes are persisted exclusively as 64-character lowercase SHA-256 hashes.
 * - Partner-facing strings are always pre-sanitized via PrivacySanitizer before entering shared tables.
 */
class WorkTogetherRepository(
    private val database: WorkTogetherDatabase
) {
    private val dao = database.dao()

    private fun requireValidUid(uid: String): String {
        require(uid.isNotBlank()) { "请先登录账号后再执行数据操作" }
        return uid
    }

    // --- 1. USER PROFILE ---

    fun observeProfile(uid: String): Flow<UserProfile?> =
        dao.observeProfile(uid).map { it?.toDomain() }

    suspend fun ensureProfileExists(
        uid: String,
        fallbackDisplayName: String,
        boundPhone: String? = null,
        boundEmail: String? = null
    ): Result<UserProfile> {
        return try {
            requireValidUid(uid)
            val existing = dao.getProfile(uid)
            if (existing != null) {
                return Result.success(existing.toDomain())
            }
            val now = System.currentTimeMillis()
            val safeName = fallbackDisplayName.trim().ifBlank { "番茄同学" }.take(30)
            val entity = UserProfileEntity(
                userId = uid,
                displayName = safeName,
                avatarPreset = AvatarPreset.TOMATO_CREAM.id,
                avatarLocalUri = null,
                dailyGoalMinutes = 90L,
                subjects = DefaultSubjects,
                privacyLevel = PrivacyLevel.SUBJECT_ONLY.name,
                reminderEnabled = true,
                reminderHour = 20L,
                reminderMinute = 0L,
                deskId = null,
                onboardingCompleted = false,
                boundPhone = boundPhone?.trim()?.takeIf { it.isNotEmpty() }?.take(32),
                boundEmail = boundEmail?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
            dao.upsertProfile(entity)
            Result.success(entity.toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        uid: String,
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
        onboardingCompleted: Boolean? = null,
        boundPhone: String? = null,
        boundEmail: String? = null
    ): Result<Unit> {
        return try {
            requireValidUid(uid)
            val existing = dao.getProfile(uid)
                ?: return Result.failure(IllegalStateException("用户资料不存在"))
            val updated = existing.copy(
                displayName = displayName?.trim()?.takeIf { it.isNotEmpty() }?.take(30) ?: existing.displayName,
                avatarPreset = avatarPreset?.trim()?.takeIf { it.isNotEmpty() }?.take(32) ?: existing.avatarPreset,
                avatarLocalUri = when {
                    clearAvatarLocalUri -> null
                    avatarLocalUri != null -> avatarLocalUri.take(500)
                    else -> existing.avatarLocalUri
                },
                dailyGoalMinutes = dailyGoalMinutes?.coerceIn(10, 720)?.toLong() ?: existing.dailyGoalMinutes,
                subjects = subjects?.map { it.trim().take(30) }?.filter { it.isNotEmpty() }?.distinct()?.take(12)
                    ?: existing.subjects,
                privacyLevel = privacyLevel?.name ?: existing.privacyLevel,
                reminderEnabled = reminderEnabled ?: existing.reminderEnabled,
                reminderHour = reminderHour?.coerceIn(0, 23)?.toLong() ?: existing.reminderHour,
                reminderMinute = reminderMinute?.coerceIn(0, 59)?.toLong() ?: existing.reminderMinute,
                onboardingCompleted = onboardingCompleted ?: existing.onboardingCompleted,
                boundPhone = boundPhone?.trim()?.takeIf { it.isNotEmpty() }?.take(32) ?: existing.boundPhone,
                boundEmail = boundEmail?.trim()?.takeIf { it.isNotEmpty() }?.take(120) ?: existing.boundEmail,
                updatedAtEpochMs = System.currentTimeMillis()
            )
            dao.upsertProfile(updated)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- 2. PRIVATE STUDY TASKS (OWNER-ONLY) ---

    fun observeTasks(uid: String): Flow<List<StudyTask>> =
        dao.observeTasks(uid).map { list -> list.map { it.toDomain() } }

    suspend fun addTask(
        uid: String,
        title: String,
        subject: String,
        dateKey: String,
        estimatedMinutes: Int
    ): Result<String> {
        val cleanTitle = title.trim().take(100)
        val cleanSubject = subject.trim().ifBlank { "学习" }.take(30)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("任务名称不能为空"))
        return try {
            requireValidUid(uid)
            val now = System.currentTimeMillis()
            val id = "task_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            dao.upsertTask(
                StudyTaskEntity(
                    id = id,
                    userId = uid,
                    title = cleanTitle,
                    subject = cleanSubject,
                    dateKey = dateKey,
                    estimatedMinutes = estimatedMinutes.coerceIn(5, 360).toLong(),
                    completed = false,
                    completedAtEpochMs = null,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            )
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateTask(
        uid: String,
        taskId: String,
        title: String,
        subject: String,
        estimatedMinutes: Int
    ): Result<Unit> {
        val cleanTitle = title.trim().take(100)
        val cleanSubject = subject.trim().ifBlank { "学习" }.take(30)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("任务名称不能为空"))
        return try {
            requireValidUid(uid)
            val existing = dao.getTaskOwnedBy(taskId, uid)
                ?: return Result.failure(IllegalAccessException("无权修改该任务"))
            dao.upsertTask(
                existing.copy(
                    title = cleanTitle,
                    subject = cleanSubject,
                    estimatedMinutes = estimatedMinutes.coerceIn(5, 360).toLong(),
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(
        uid: String,
        task: StudyTask,
        profile: UserProfile?,
        desk: Desk?
    ): Result<Unit> {
        return try {
            requireValidUid(uid)
            val existing = dao.getTaskOwnedBy(task.id, uid)
                ?: return Result.failure(IllegalAccessException("无权操作该任务"))
            val nextCompleted = !existing.completed
            val now = System.currentTimeMillis()
            dao.upsertTask(
                existing.copy(
                    completed = nextCompleted,
                    completedAtEpochMs = if (nextCompleted) now else null,
                    updatedAtEpochMs = now
                )
            )
            if (nextCompleted && profile != null && desk != null && uid in desk.memberUids) {
                val liveDesk = dao.getDeskById(desk.id)
                if (liveDesk != null && uid in liveDesk.memberUids) {
                    val sanitizedText = PrivacySanitizer.sanitizeCheckInActivity(
                        actorName = profile.displayName.ifBlank { "伙伴" },
                        privacyLevel = profile.privacyEnum,
                        taskTitle = existing.title,
                        subject = existing.subject
                    )
                    postDeskActivity(
                        uid = uid,
                        desk = liveDesk.toDomain(),
                        profile = profile,
                        type = ActivityType.CHECK_IN,
                        displayText = sanitizedText,
                        dateKey = DateKeyUtils.todayKey(now)
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTask(uid: String, taskId: String): Result<Unit> {
        return try {
            requireValidUid(uid)
            val deleted = dao.deleteTaskOwnedBy(taskId, uid)
            if (deleted == 0) return Result.failure(IllegalAccessException("任务不存在或无权删除"))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- 3. PRIVATE FOCUS SESSIONS (OWNER-ONLY, IMMUTABLE) ---

    fun observeSessions(uid: String): Flow<List<StudySession>> =
        dao.observeSessions(uid).map { list -> list.map { it.toDomain() } }

    suspend fun recordFocusSession(
        uid: String,
        draft: CompletedSessionDraft,
        dateKey: String,
        profile: UserProfile?,
        desk: Desk?,
        todayMinutesAfter: Int,
        streakDaysAfter: Int,
        totalFocusMinutesAfter: Int
    ): Result<Unit> {
        return try {
            requireValidUid(uid)
            val now = System.currentTimeMillis()
            val safeSessionId = draft.sessionId.replace(Regex("[^a-zA-Z0-9_\\-]"), "").ifBlank {
                "s_${UUID.randomUUID().toString().replace("-", "")}"
            }.take(64)

            database.withTransaction {
                dao.insertSession(
                    StudySessionEntity(
                        id = safeSessionId,
                        userId = uid,
                        mode = draft.mode.name,
                        taskId = draft.taskId?.takeIf { it.isNotBlank() },
                        taskTitle = draft.taskTitle?.trim()?.take(100),
                        subject = draft.subject.trim().ifBlank { "学习" }.take(30),
                        dateKey = dateKey,
                        startedAtEpochMs = draft.startedAtEpochMs,
                        endedAtEpochMs = draft.endedAtEpochMs.coerceAtLeast(draft.startedAtEpochMs),
                        durationSeconds = draft.durationSeconds.coerceIn(1, 86400).toLong(),
                        durationMinutes = draft.durationMinutes.coerceIn(1, 1440).toLong(),
                        completedRounds = draft.completedRounds.coerceIn(0, 20).toLong(),
                        status = if (draft.abandoned) "ABANDONED" else "COMPLETED",
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now
                    )
                )

                if (!draft.abandoned && profile != null && desk != null) {
                    val liveDesk = dao.getDeskById(desk.id)
                    if (liveDesk != null && uid in liveDesk.memberUids) {
                        dao.incrementDeskSharedMinutes(desk.id, draft.durationMinutes.toLong(), now)
                        val goalReached = todayMinutesAfter >= profile.goalMinutesInt
                        val nextStatus = if (goalReached) StudyStatus.GOAL_REACHED else StudyStatus.IDLE
                        upsertPresenceInternal(
                            uid = uid,
                            deskId = desk.id,
                            profile = profile,
                            status = nextStatus,
                            taskTitle = null,
                            subject = null,
                            todayMinutes = todayMinutesAfter,
                            streakDays = streakDaysAfter,
                            totalFocusMinutes = totalFocusMinutesAfter,
                            now = now
                        )
                        val focusText = PrivacySanitizer.sanitizeFocusCompletedActivity(
                            actorName = profile.displayName.ifBlank { "伙伴" },
                            privacyLevel = profile.privacyEnum,
                            durationMinutes = draft.durationMinutes,
                            taskTitle = draft.taskTitle,
                            subject = draft.subject
                        )
                        postDeskActivity(
                            uid = uid,
                            desk = liveDesk.toDomain(),
                            profile = profile,
                            type = if (goalReached) ActivityType.GOAL_REACHED else ActivityType.FOCUS_COMPLETE,
                            displayText = focusText,
                            dateKey = dateKey
                        )
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- 4. DUAL-PERSON DESK, HASHED INVITES & ROW-LEVEL ISOLATION ---

    fun observeMyDesk(uid: String): Flow<Desk?> =
        dao.observeAllDesks().map { desks ->
            desks.firstOrNull { uid in it.memberUids }?.toDomain()
        }

    /**
     * Enforces membership check: only active members of [deskId] can observe member cards.
     */
    fun observeDeskMember(uid: String, deskId: String, memberUid: String): Flow<DeskMember?> =
        combine(
            dao.observeAllDesks(),
            dao.observeDeskMember(deskId, memberUid)
        ) { desks, member ->
            val desk = desks.firstOrNull { it.id == deskId }
            if (desk == null || uid !in desk.memberUids) null
            else member?.toDomain()
        }

    /**
     * Enforces membership check: only active members of [deskId] can observe Desk activities.
     */
    fun observeDeskActivities(uid: String, deskId: String): Flow<List<DeskActivity>> =
        combine(
            dao.observeAllDesks(),
            dao.observeDeskActivities(deskId)
        ) { desks, activities ->
            val desk = desks.firstOrNull { it.id == deskId }
            if (desk == null || uid !in desk.memberUids) emptyList()
            else activities.filter { uid in it.memberUids }.map { it.toDomain() }
        }

    suspend fun createDeskWithInvite(
        uid: String,
        profile: UserProfile,
        todayMinutes: Int,
        streakDays: Int,
        totalFocusMinutes: Int,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Result<InviteCodeManager.GeneratedInvite> {
        return try {
            requireValidUid(uid)
            val invite = InviteCodeManager.generateInvite(nowEpochMs = nowEpochMs)
            val deskId = "desk_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val todayKey = DateKeyUtils.todayKey(nowEpochMs)
            val initialStatus = if (todayMinutes >= profile.goalMinutesInt) StudyStatus.GOAL_REACHED else StudyStatus.IDLE
            val sanitizedLabel = PrivacySanitizer.sanitizePresenceLabel(
                privacyLevel = profile.privacyEnum,
                status = initialStatus,
                taskTitle = null,
                subject = null
            )

            database.withTransaction {
                dao.upsertDesk(
                    DeskEntity(
                        id = deskId,
                        ownerUid = uid,
                        memberUids = listOf(uid),
                        activeInviteHash = invite.codeHash,
                        inviteExpiresAtMillis = invite.expiresAtMillis,
                        totalSharedMinutes = 0L,
                        createdAtEpochMs = nowEpochMs,
                        updatedAtEpochMs = nowEpochMs
                    )
                )
                dao.upsertDeskMember(
                    DeskMemberEntity(
                        deskId = deskId,
                        userId = uid,
                        displayName = profile.displayName.ifBlank { "番茄同学" }.take(30),
                        avatarPreset = profile.avatarPreset,
                        status = initialStatus.name,
                        currentActivityLabel = sanitizedLabel,
                        privacyLevel = profile.privacyEnum.name,
                        todayMinutes = todayMinutes.coerceIn(0, 1440).toLong(),
                        dailyGoalMinutes = profile.goalMinutesInt.toLong(),
                        todayDateKey = todayKey,
                        streakDays = streakDays.coerceAtLeast(0).toLong(),
                        totalFocusMinutes = totalFocusMinutes.coerceAtLeast(0).toLong(),
                        lastPokedAtEpochMs = 0L,
                        lastPokedByUid = null,
                        createdAtEpochMs = nowEpochMs,
                        updatedAtEpochMs = nowEpochMs
                    )
                )
                dao.upsertInvite(
                    DeskInviteEntity(
                        codeHash = invite.codeHash,
                        deskId = deskId,
                        creatorUid = uid,
                        expiresAtMillis = invite.expiresAtMillis,
                        active = true,
                        usedByUid = null,
                        createdAtEpochMs = nowEpochMs,
                        updatedAtEpochMs = nowEpochMs
                    )
                )
                dao.updateUserDeskId(uid, deskId, nowEpochMs)
            }
            Result.success(invite)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshDeskInvite(
        uid: String,
        desk: Desk,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Result<InviteCodeManager.GeneratedInvite> {
        return try {
            requireValidUid(uid)
            val liveDesk = dao.getDeskById(desk.id)
                ?: return Result.failure(IllegalStateException("Desk 不存在"))
            if (uid !in liveDesk.memberUids) {
                return Result.failure(IllegalAccessException("无权刷新该 Desk 邀请码"))
            }
            if (liveDesk.memberUids.size >= 2) {
                return Result.failure(IllegalStateException("当前 Desk 已满 2 人，无需刷新邀请码"))
            }
            val newInvite = InviteCodeManager.generateInvite(nowEpochMs = nowEpochMs)
            database.withTransaction {
                val oldHash = liveDesk.activeInviteHash
                if (!oldHash.isNullOrBlank()) {
                    dao.deactivateInvite(oldHash, null, nowEpochMs)
                }
                dao.upsertInvite(
                    DeskInviteEntity(
                        codeHash = newInvite.codeHash,
                        deskId = liveDesk.id,
                        creatorUid = uid,
                        expiresAtMillis = newInvite.expiresAtMillis,
                        active = true,
                        usedByUid = null,
                        createdAtEpochMs = nowEpochMs,
                        updatedAtEpochMs = nowEpochMs
                    )
                )
                dao.upsertDesk(
                    liveDesk.copy(
                        activeInviteHash = newInvite.codeHash,
                        inviteExpiresAtMillis = newInvite.expiresAtMillis,
                        updatedAtEpochMs = nowEpochMs
                    )
                )
            }
            Result.success(newInvite)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun joinDeskByInvite(
        uid: String,
        rawOrLink: String,
        profile: UserProfile,
        todayMinutes: Int,
        streakDays: Int,
        totalFocusMinutes: Int,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Result<String> {
        if (!InviteCodeManager.isValidFormat(rawOrLink)) {
            return Result.failure(IllegalArgumentException("邀请码格式不正确，请输入 6 位邀请码或邀请链接"))
        }
        val codeHash = InviteCodeManager.hashCode(rawOrLink)
        return try {
            requireValidUid(uid)
            var joinedDeskId: String? = null
            database.withTransaction {
                val invite = dao.getInviteByHash(codeHash)
                    ?: throw IllegalArgumentException("邀请码无效或已被撤销")
                if (!invite.active) {
                    throw IllegalStateException("该邀请码已被使用或已失效")
                }
                if (InviteCodeManager.isExpired(invite.expiresAtMillis, nowEpochMs)) {
                    dao.deactivateInvite(codeHash, null, nowEpochMs)
                    throw IllegalStateException("该邀请码已过期，请让伙伴刷新")
                }
                if (invite.creatorUid == uid) {
                    throw IllegalStateException("不能加入自己创建的 Desk")
                }

                val desk = dao.getDeskById(invite.deskId)
                    ?: throw IllegalStateException("目标 Desk 不存在或已解散")
                if (uid in desk.memberUids) {
                    throw IllegalStateException("你已在该 Desk 中")
                }
                if (desk.memberUids.size >= 2) {
                    throw IllegalStateException("无法加入：该 Desk 已满 2 人")
                }

                val updatedMembers = desk.memberUids + uid
                val todayKey = DateKeyUtils.todayKey(nowEpochMs)
                val initialStatus = if (todayMinutes >= profile.goalMinutesInt) StudyStatus.GOAL_REACHED else StudyStatus.IDLE
                val sanitizedLabel = PrivacySanitizer.sanitizePresenceLabel(
                    privacyLevel = profile.privacyEnum,
                    status = initialStatus,
                    taskTitle = null,
                    subject = null
                )

                dao.upsertDesk(
                    desk.copy(
                        memberUids = updatedMembers,
                        updatedAtEpochMs = nowEpochMs
                    )
                )
                dao.deactivateInvite(codeHash, uid, nowEpochMs)
                dao.upsertDeskMember(
                    DeskMemberEntity(
                        deskId = desk.id,
                        userId = uid,
                        displayName = profile.displayName.ifBlank { "番茄同学" }.take(30),
                        avatarPreset = profile.avatarPreset,
                        status = initialStatus.name,
                        currentActivityLabel = sanitizedLabel,
                        privacyLevel = profile.privacyEnum.name,
                        todayMinutes = todayMinutes.coerceIn(0, 1440).toLong(),
                        dailyGoalMinutes = profile.goalMinutesInt.toLong(),
                        todayDateKey = todayKey,
                        streakDays = streakDays.coerceAtLeast(0).toLong(),
                        totalFocusMinutes = totalFocusMinutes.coerceAtLeast(0).toLong(),
                        lastPokedAtEpochMs = 0L,
                        lastPokedByUid = null,
                        createdAtEpochMs = nowEpochMs,
                        updatedAtEpochMs = nowEpochMs
                    )
                )
                dao.upsertDeskActivity(
                    DeskActivityEntity(
                        id = "act_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                        deskId = desk.id,
                        actorUid = uid,
                        actorName = profile.displayName.ifBlank { "新伙伴" }.take(30),
                        actorAvatarPreset = profile.avatarPreset,
                        memberUids = updatedMembers,
                        type = ActivityType.JOINED.name,
                        displayText = "${profile.displayName.ifBlank { "伙伴" }} 加入了 Desk，一起开始学习！",
                        dateKey = todayKey,
                        reactions = emptyList(),
                        createdAtEpochMs = nowEpochMs,
                        updatedAtEpochMs = nowEpochMs
                    )
                )
                dao.updateUserDeskId(uid, desk.id, nowEpochMs)
                joinedDeskId = desk.id
            }
            Result.success(joinedDeskId!!)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unpairFromDesk(uid: String, desk: Desk): Result<Unit> {
        return try {
            requireValidUid(uid)
            val now = System.currentTimeMillis()
            database.withTransaction {
                val liveDesk = dao.getDeskById(desk.id)
                    ?: throw IllegalStateException("Desk 不存在")
                if (uid !in liveDesk.memberUids) {
                    throw IllegalAccessException("你不是该 Desk 的成员")
                }
                dao.deleteDeskMember(liveDesk.id, uid)
                val remaining = liveDesk.memberUids.filter { it != uid }
                if (remaining.isEmpty()) {
                    liveDesk.activeInviteHash?.let { dao.deactivateInvite(it, null, now) }
                    dao.deleteDeskById(liveDesk.id)
                } else {
                    dao.upsertDesk(
                        liveDesk.copy(
                            memberUids = remaining,
                            updatedAtEpochMs = now
                        )
                    )
                }
                dao.updateUserDeskId(uid, null, now)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateMyDeskPresence(
        uid: String,
        deskId: String,
        profile: UserProfile,
        status: StudyStatus,
        taskTitle: String?,
        subject: String?,
        todayMinutes: Int,
        streakDays: Int,
        totalFocusMinutes: Int
    ): Result<Unit> {
        return try {
            requireValidUid(uid)
            val liveDesk = dao.getDeskById(deskId)
                ?: return Result.failure(IllegalStateException("Desk 不存在"))
            if (uid !in liveDesk.memberUids) {
                return Result.failure(IllegalAccessException("无权更新非本人所在 Desk 状态"))
            }
            upsertPresenceInternal(
                uid = uid,
                deskId = deskId,
                profile = profile,
                status = status,
                taskTitle = taskTitle,
                subject = subject,
                todayMinutes = todayMinutes,
                streakDays = streakDays,
                totalFocusMinutes = totalFocusMinutes,
                now = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun upsertPresenceInternal(
        uid: String,
        deskId: String,
        profile: UserProfile,
        status: StudyStatus,
        taskTitle: String?,
        subject: String?,
        todayMinutes: Int,
        streakDays: Int,
        totalFocusMinutes: Int,
        now: Long
    ) {
        val existing = dao.getDeskMember(deskId, uid)
        val sanitizedLabel = PrivacySanitizer.sanitizePresenceLabel(
            privacyLevel = profile.privacyEnum,
            status = status,
            taskTitle = taskTitle,
            subject = subject
        )
        dao.upsertDeskMember(
            DeskMemberEntity(
                deskId = deskId,
                userId = uid,
                displayName = profile.displayName.ifBlank { "番茄同学" }.take(30),
                avatarPreset = profile.avatarPreset,
                status = status.name,
                currentActivityLabel = sanitizedLabel,
                privacyLevel = profile.privacyEnum.name,
                todayMinutes = todayMinutes.coerceIn(0, 1440).toLong(),
                dailyGoalMinutes = profile.goalMinutesInt.toLong(),
                todayDateKey = DateKeyUtils.todayKey(now),
                streakDays = streakDays.coerceAtLeast(0).toLong(),
                totalFocusMinutes = totalFocusMinutes.coerceAtLeast(0).toLong(),
                lastPokedAtEpochMs = existing?.lastPokedAtEpochMs ?: 0L,
                lastPokedByUid = existing?.lastPokedByUid,
                createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                updatedAtEpochMs = now
            )
        )
    }

    suspend fun pokePartner(
        uid: String,
        profile: UserProfile,
        desk: Desk,
        partnerUid: String,
        partnerName: String
    ): Result<Unit> {
        return try {
            requireValidUid(uid)
            val now = System.currentTimeMillis()
            database.withTransaction {
                val liveDesk = dao.getDeskById(desk.id)
                    ?: throw IllegalStateException("Desk 不存在")
                if (uid !in liveDesk.memberUids || partnerUid !in liveDesk.memberUids || uid == partnerUid) {
                    throw IllegalAccessException("只能戳同一 Desk 内的学习伙伴")
                }
                val partner = dao.getDeskMember(desk.id, partnerUid)
                    ?: throw IllegalStateException("未找到伙伴状态")
                dao.upsertDeskMember(
                    partner.copy(
                        lastPokedAtEpochMs = now,
                        lastPokedByUid = uid,
                        updatedAtEpochMs = now
                    )
                )
                postDeskActivity(
                    uid = uid,
                    desk = liveDesk.toDomain(),
                    profile = profile,
                    type = ActivityType.POKE,
                    displayText = "${profile.displayName.ifBlank { "伙伴" }} 轻轻戳了戳 $partnerName，一起加油！",
                    dateKey = DateKeyUtils.todayKey(now)
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleActivityReaction(
        uid: String,
        deskId: String,
        activity: DeskActivity,
        emoji: String
    ): Result<Unit> {
        return try {
            requireValidUid(uid)
            val liveDesk = dao.getDeskById(deskId)
                ?: return Result.failure(IllegalStateException("Desk 不存在"))
            if (uid !in liveDesk.memberUids) {
                return Result.failure(IllegalAccessException("无权回应非本人 Desk 的动态"))
            }
            val existing = dao.getDeskActivity(deskId, activity.id)
                ?: return Result.failure(IllegalStateException("动态不存在"))
            val token = "$uid:$emoji"
            val updated = if (token in existing.reactions) {
                existing.reactions.filter { it != token }
            } else {
                (existing.reactions + token).distinct().take(8)
            }
            dao.upsertDeskActivity(
                existing.copy(
                    reactions = updated,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun postDeskActivity(
        uid: String,
        desk: Desk,
        profile: UserProfile,
        type: ActivityType,
        displayText: String,
        dateKey: String
    ) {
        val now = System.currentTimeMillis()
        dao.upsertDeskActivity(
            DeskActivityEntity(
                id = "act_${UUID.randomUUID().toString().replace("-", "").take(16)}",
                deskId = desk.id,
                actorUid = uid,
                actorName = profile.displayName.ifBlank { "伙伴" }.take(30),
                actorAvatarPreset = profile.avatarPreset,
                memberUids = desk.memberUids,
                type = type.name,
                displayText = displayText.take(140),
                dateKey = dateKey,
                reactions = emptyList(),
                createdAtEpochMs = now,
                updatedAtEpochMs = now
            )
        )
    }
}

package com.example.domain.logic

import com.example.domain.model.PrivacyLevel
import com.example.domain.model.StudyStatus

/**
 * Single authoritative privacy gate for everything shared with a Desk partner.
 * Business rule:
 * - FULL_TASK: Partner may see both subject and task title.
 * - SUBJECT_ONLY: Partner sees ONLY subject; task title MUST NEVER appear.
 * - HIDDEN: Partner sees ONLY generic status; NEITHER task title NOR subject may appear.
 *
 * All writes to `/desks/{deskId}/members` and `/desks/{deskId}/activities` MUST pass through
 * this sanitizer so hidden titles never reach Firestore, partner clients, feeds, or alerts.
 */
object PrivacySanitizer {

    fun sanitizePresenceLabel(
        privacyLevel: PrivacyLevel,
        status: StudyStatus,
        taskTitle: String?,
        subject: String?
    ): String {
        val cleanTitle = taskTitle?.trim().orEmpty().take(60)
        val cleanSubject = subject?.trim().orEmpty().take(24)

        return when (status) {
            StudyStatus.IDLE -> "暂未开始学习"
            StudyStatus.BREAK -> "番茄休息中"
            StudyStatus.GOAL_REACHED -> "已完成今日目标"
            StudyStatus.FOCUSING -> when (privacyLevel) {
                PrivacyLevel.FULL_TASK -> when {
                    cleanTitle.isNotEmpty() && cleanSubject.isNotEmpty() -> "$cleanSubject · $cleanTitle"
                    cleanTitle.isNotEmpty() -> cleanTitle
                    cleanSubject.isNotEmpty() -> "正在学习 · $cleanSubject"
                    else -> "正在专注学习"
                }
                PrivacyLevel.SUBJECT_ONLY -> when {
                    cleanSubject.isNotEmpty() -> "正在学习 · $cleanSubject"
                    else -> "正在专注学习"
                }
                PrivacyLevel.HIDDEN -> "专注学习中"
            }
        }.take(100)
    }

    fun sanitizeFocusCompletedActivity(
        actorName: String,
        privacyLevel: PrivacyLevel,
        durationMinutes: Int,
        taskTitle: String?,
        subject: String?
    ): String {
        val mins = durationMinutes.coerceAtLeast(1)
        val cleanTitle = taskTitle?.trim().orEmpty().take(48)
        val cleanSubject = subject?.trim().orEmpty().take(24)
        return when (privacyLevel) {
            PrivacyLevel.FULL_TASK -> when {
                cleanTitle.isNotEmpty() -> "$actorName 专注了 ${mins} 分钟「$cleanTitle」"
                cleanSubject.isNotEmpty() -> "$actorName 完成了 ${mins} 分钟 $cleanSubject 专注"
                else -> "$actorName 完成了 ${mins} 分钟专注"
            }
            PrivacyLevel.SUBJECT_ONLY -> when {
                cleanSubject.isNotEmpty() -> "$actorName 完成了 ${mins} 分钟 $cleanSubject 专注"
                else -> "$actorName 完成了 ${mins} 分钟专注"
            }
            PrivacyLevel.HIDDEN -> "$actorName 完成了 ${mins} 分钟专注"
        }.take(140)
    }

    fun sanitizeCheckInActivity(
        actorName: String,
        privacyLevel: PrivacyLevel,
        taskTitle: String?,
        subject: String?
    ): String {
        val cleanTitle = taskTitle?.trim().orEmpty().take(48)
        val cleanSubject = subject?.trim().orEmpty().take(24)
        return when (privacyLevel) {
            PrivacyLevel.FULL_TASK -> when {
                cleanTitle.isNotEmpty() -> "$actorName 打卡完成了「$cleanTitle」"
                cleanSubject.isNotEmpty() -> "$actorName 完成了 1 项 $cleanSubject 任务"
                else -> "$actorName 完成了 1 项学习任务"
            }
            PrivacyLevel.SUBJECT_ONLY -> when {
                cleanSubject.isNotEmpty() -> "$actorName 完成了 1 项 $cleanSubject 任务"
                else -> "$actorName 完成了 1 项学习任务"
            }
            PrivacyLevel.HIDDEN -> "$actorName 完成了 1 项学习打卡"
        }.take(140)
    }
}

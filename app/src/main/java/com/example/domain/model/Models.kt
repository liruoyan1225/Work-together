package com.example.domain.model

enum class PrivacyLevel(val labelZh: String, val descZh: String) {
    FULL_TASK("完整任务名", "伙伴可见你的任务标题与科目"),
    SUBJECT_ONLY("只显示科目", "伙伴仅可见科目，隐藏具体任务名"),
    HIDDEN("完全隐藏", "伙伴仅可见你在专注中，隐藏任务名与科目");

    companion object {
        fun fromRaw(raw: String?): PrivacyLevel =
            entries.firstOrNull { it.name == raw } ?: SUBJECT_ONLY
    }
}

enum class StudyStatus(val labelZh: String) {
    IDLE("待机中"),
    FOCUSING("专注中"),
    BREAK("休息中"),
    GOAL_REACHED("今日达标");

    companion object {
        fun fromRaw(raw: String?): StudyStatus =
            entries.firstOrNull { it.name == raw } ?: IDLE
    }
}

enum class FocusMode(val labelZh: String) {
    POMODORO("番茄倒计时"),
    STOPWATCH("正向计时");

    companion object {
        fun fromRaw(raw: String?): FocusMode =
            entries.firstOrNull { it.name == raw } ?: POMODORO
    }
}

enum class ActivityType {
    CHECK_IN,
    FOCUS_COMPLETE,
    POKE,
    GOAL_REACHED,
    JOINED;

    companion object {
        fun fromRaw(raw: String?): ActivityType =
            entries.firstOrNull { it.name == raw } ?: CHECK_IN
    }
}

enum class AvatarPreset(
    val id: String,
    val labelZh: String,
    val bgHex: Long,
    val fgHex: Long,
    val symbol: String
) {
    TOMATO_CREAM("tomato_cream", "奶油番茄", 0xFFFDECE9, 0xFFE55342, "🍅"),
    SAGE_LEAF("sage_leaf", "鼠尾草叶", 0xFFE8F5EC, 0xFF3E8456, "🌿"),
    AMBER_SUN("amber_sun", "暖阳麦穗", 0xFFFDF3E3, 0xFFC97B1E, "☀️"),
    BERRY_BLUSH("berry_blush", "莓果粉桃", 0xFFFAE8F0, 0xFFC24678, "🍑"),
    SKY_MIST("sky_mist", "晴空云朵", 0xFFE8F2FA, 0xFF3B79B3, "☁️"),
    COCOA_WARM("cocoa_warm", "热可可豆", 0xFFF2EAE3, 0xFF7B533D, "☕");

    companion object {
        fun fromId(id: String?): AvatarPreset =
            entries.firstOrNull { it.id == id } ?: TOMATO_CREAM
    }
}

val DefaultSubjects = listOf("英语", "数学", "专业课", "阅读", "编程")

data class UserProfile(
    val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val avatarPreset: String = AvatarPreset.TOMATO_CREAM.id,
    val avatarLocalUri: String? = null,
    val dailyGoalMinutes: Long = 90L,
    val subjects: List<String> = DefaultSubjects,
    val privacyLevel: String = PrivacyLevel.SUBJECT_ONLY.name,
    val reminderEnabled: Boolean = true,
    val reminderHour: Long = 20L,
    val reminderMinute: Long = 0L,
    val deskId: String? = null,
    val onboardingCompleted: Boolean = false,
    val boundPhone: String? = null,
    val boundEmail: String? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
) {
    val privacyEnum: PrivacyLevel get() = PrivacyLevel.fromRaw(privacyLevel)
    val goalMinutesInt: Int get() = dailyGoalMinutes.toInt().coerceIn(10, 720)
}

data class StudyTask(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "英语",
    val dateKey: String = "",
    val estimatedMinutes: Long = 25L,
    val completed: Boolean = false,
    val completedAtEpochMs: Long? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
) {
    val estimatedMinutesInt: Int get() = estimatedMinutes.toInt().coerceIn(5, 360)
}

data class StudySession(
    val id: String = "",
    val userId: String = "",
    val mode: String = FocusMode.POMODORO.name,
    val taskId: String? = null,
    val taskTitle: String? = null,
    val subject: String = "英语",
    val dateKey: String = "",
    val startedAtEpochMs: Long = 0L,
    val endedAtEpochMs: Long = 0L,
    val durationSeconds: Long = 0L,
    val durationMinutes: Long = 0L,
    val completedRounds: Long = 0L,
    val status: String = "COMPLETED",
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

data class Desk(
    val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val activeInviteHash: String? = null,
    val inviteExpiresAtMillis: Long? = null,
    val totalSharedMinutes: Long = 0L,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

data class DeskMember(
    val id: String = "",
    val userId: String = "",
    val deskId: String = "",
    val displayName: String = "",
    val avatarPreset: String = AvatarPreset.TOMATO_CREAM.id,
    val status: String = StudyStatus.IDLE.name,
    val currentActivityLabel: String = "",
    val privacyLevel: String = PrivacyLevel.SUBJECT_ONLY.name,
    val todayMinutes: Long = 0L,
    val dailyGoalMinutes: Long = 90L,
    val todayDateKey: String = "",
    val streakDays: Long = 0L,
    val totalFocusMinutes: Long = 0L,
    val lastPokedAtEpochMs: Long = 0L,
    val lastPokedByUid: String? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
) {
    val statusEnum: StudyStatus get() = StudyStatus.fromRaw(status)
    val privacyEnum: PrivacyLevel get() = PrivacyLevel.fromRaw(privacyLevel)
}

data class DeskActivity(
    val id: String = "",
    val deskId: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorAvatarPreset: String = AvatarPreset.TOMATO_CREAM.id,
    val memberUids: List<String> = emptyList(),
    val type: String = ActivityType.CHECK_IN.name,
    val displayText: String = "",
    val dateKey: String = "",
    val reactions: List<String> = emptyList(),
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
) {
    val typeEnum: ActivityType get() = ActivityType.fromRaw(type)
}

data class DeskInvite(
    val id: String = "",
    val deskId: String = "",
    val creatorUid: String = "",
    val expiresAtMillis: Long = 0L,
    val active: Boolean = true,
    val usedByUid: String? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
)

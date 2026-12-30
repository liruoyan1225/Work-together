package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import com.example.domain.model.Desk
import com.example.domain.model.DeskActivity
import com.example.domain.model.DeskInvite
import com.example.domain.model.DeskMember
import com.example.domain.model.StudySession
import com.example.domain.model.StudyTask
import com.example.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

class StringListConverters {
    private val delimiter = "\u001F"

    @TypeConverter
    fun fromList(list: List<String>): String = list.joinToString(delimiter)

    @TypeConverter
    fun toList(raw: String): List<String> =
        if (raw.isEmpty()) emptyList() else raw.split(delimiter)
}

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val userId: String,
    val displayName: String,
    val avatarPreset: String,
    val avatarLocalUri: String?,
    val dailyGoalMinutes: Long,
    val subjects: List<String>,
    val privacyLevel: String,
    val reminderEnabled: Boolean,
    val reminderHour: Long,
    val reminderMinute: Long,
    val deskId: String?,
    val onboardingCompleted: Boolean,
    val boundPhone: String?,
    val boundEmail: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
) {
    fun toDomain() = UserProfile(
        id = userId,
        userId = userId,
        displayName = displayName,
        avatarPreset = avatarPreset,
        avatarLocalUri = avatarLocalUri,
        dailyGoalMinutes = dailyGoalMinutes,
        subjects = subjects,
        privacyLevel = privacyLevel,
        reminderEnabled = reminderEnabled,
        reminderHour = reminderHour,
        reminderMinute = reminderMinute,
        deskId = deskId,
        onboardingCompleted = onboardingCompleted,
        boundPhone = boundPhone,
        boundEmail = boundEmail,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )
}

@Entity(
    tableName = "study_tasks",
    indices = [Index(value = ["userId", "dateKey"])]
)
data class StudyTaskEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val subject: String,
    val dateKey: String,
    val estimatedMinutes: Long,
    val completed: Boolean,
    val completedAtEpochMs: Long?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
) {
    fun toDomain() = StudyTask(
        id = id,
        userId = userId,
        title = title,
        subject = subject,
        dateKey = dateKey,
        estimatedMinutes = estimatedMinutes,
        completed = completed,
        completedAtEpochMs = completedAtEpochMs,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )
}

@Entity(
    tableName = "study_sessions",
    indices = [Index(value = ["userId", "startedAtEpochMs"])]
)
data class StudySessionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val mode: String,
    val taskId: String?,
    val taskTitle: String?,
    val subject: String,
    val dateKey: String,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long,
    val durationSeconds: Long,
    val durationMinutes: Long,
    val completedRounds: Long,
    val status: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
) {
    fun toDomain() = StudySession(
        id = id,
        userId = userId,
        mode = mode,
        taskId = taskId,
        taskTitle = taskTitle,
        subject = subject,
        dateKey = dateKey,
        startedAtEpochMs = startedAtEpochMs,
        endedAtEpochMs = endedAtEpochMs,
        durationSeconds = durationSeconds,
        durationMinutes = durationMinutes,
        completedRounds = completedRounds,
        status = status,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )
}

@Entity(tableName = "desks")
data class DeskEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val memberUids: List<String>,
    val activeInviteHash: String?,
    val inviteExpiresAtMillis: Long?,
    val totalSharedMinutes: Long,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
) {
    fun toDomain() = Desk(
        id = id,
        ownerUid = ownerUid,
        memberUids = memberUids,
        activeInviteHash = activeInviteHash,
        inviteExpiresAtMillis = inviteExpiresAtMillis,
        totalSharedMinutes = totalSharedMinutes,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )
}

@Entity(
    tableName = "desk_members",
    primaryKeys = ["deskId", "userId"]
)
data class DeskMemberEntity(
    val deskId: String,
    val userId: String,
    val displayName: String,
    val avatarPreset: String,
    val status: String,
    val currentActivityLabel: String,
    val privacyLevel: String,
    val todayMinutes: Long,
    val dailyGoalMinutes: Long,
    val todayDateKey: String,
    val streakDays: Long,
    val totalFocusMinutes: Long,
    val lastPokedAtEpochMs: Long,
    val lastPokedByUid: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
) {
    fun toDomain() = DeskMember(
        id = userId,
        userId = userId,
        deskId = deskId,
        displayName = displayName,
        avatarPreset = avatarPreset,
        status = status,
        currentActivityLabel = currentActivityLabel,
        privacyLevel = privacyLevel,
        todayMinutes = todayMinutes,
        dailyGoalMinutes = dailyGoalMinutes,
        todayDateKey = todayDateKey,
        streakDays = streakDays,
        totalFocusMinutes = totalFocusMinutes,
        lastPokedAtEpochMs = lastPokedAtEpochMs,
        lastPokedByUid = lastPokedByUid,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )
}

@Entity(
    tableName = "desk_activities",
    indices = [Index(value = ["deskId", "createdAtEpochMs"])]
)
data class DeskActivityEntity(
    @PrimaryKey val id: String,
    val deskId: String,
    val actorUid: String,
    val actorName: String,
    val actorAvatarPreset: String,
    val memberUids: List<String>,
    val type: String,
    val displayText: String,
    val dateKey: String,
    val reactions: List<String>,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
) {
    fun toDomain() = DeskActivity(
        id = id,
        deskId = deskId,
        actorUid = actorUid,
        actorName = actorName,
        actorAvatarPreset = actorAvatarPreset,
        memberUids = memberUids,
        type = type,
        displayText = displayText,
        dateKey = dateKey,
        reactions = reactions,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )
}

/**
 * Invite codes are stored exclusively as 64-character lowercase SHA-256 hashes (PK = codeHash).
 * Plaintext invite codes are never persisted.
 */
@Entity(tableName = "desk_invites")
data class DeskInviteEntity(
    @PrimaryKey val codeHash: String,
    val deskId: String,
    val creatorUid: String,
    val expiresAtMillis: Long,
    val active: Boolean,
    val usedByUid: String?,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
) {
    fun toDomain() = DeskInvite(
        id = codeHash,
        deskId = deskId,
        creatorUid = creatorUid,
        expiresAtMillis = expiresAtMillis,
        active = active,
        usedByUid = usedByUid,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs
    )
}

@Dao
interface WorkTogetherDao {

    // --- Profiles ---
    @Query("SELECT * FROM user_profiles WHERE userId = :uid LIMIT 1")
    fun observeProfile(uid: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE userId = :uid LIMIT 1")
    suspend fun getProfile(uid: String): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(entity: UserProfileEntity)

    @Query("UPDATE user_profiles SET deskId = :deskId, updatedAtEpochMs = :updatedAt WHERE userId = :uid")
    suspend fun updateUserDeskId(uid: String, deskId: String?, updatedAt: Long)

    // --- Private Study Tasks (owner-only) ---
    @Query("SELECT * FROM study_tasks WHERE userId = :uid ORDER BY completed ASC, createdAtEpochMs DESC")
    fun observeTasks(uid: String): Flow<List<StudyTaskEntity>>

    @Query("SELECT * FROM study_tasks WHERE id = :taskId AND userId = :uid LIMIT 1")
    suspend fun getTaskOwnedBy(taskId: String, uid: String): StudyTaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(entity: StudyTaskEntity)

    @Query("DELETE FROM study_tasks WHERE id = :taskId AND userId = :uid")
    suspend fun deleteTaskOwnedBy(taskId: String, uid: String): Int

    // --- Private Focus Sessions (owner-only) ---
    @Query("SELECT * FROM study_sessions WHERE userId = :uid ORDER BY startedAtEpochMs DESC")
    fun observeSessions(uid: String): Flow<List<StudySessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(entity: StudySessionEntity)

    // --- Desks ---
    @Query("SELECT * FROM desks")
    fun observeAllDesks(): Flow<List<DeskEntity>>

    @Query("SELECT * FROM desks WHERE id = :deskId LIMIT 1")
    suspend fun getDeskById(deskId: String): DeskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDesk(entity: DeskEntity)

    @Query("UPDATE desks SET totalSharedMinutes = totalSharedMinutes + :deltaMinutes, updatedAtEpochMs = :updatedAt WHERE id = :deskId")
    suspend fun incrementDeskSharedMinutes(deskId: String, deltaMinutes: Long, updatedAt: Long)

    @Query("DELETE FROM desks WHERE id = :deskId")
    suspend fun deleteDeskById(deskId: String)

    // --- Desk Members ---
    @Query("SELECT * FROM desk_members WHERE deskId = :deskId AND userId = :memberUid LIMIT 1")
    fun observeDeskMember(deskId: String, memberUid: String): Flow<DeskMemberEntity?>

    @Query("SELECT * FROM desk_members WHERE deskId = :deskId AND userId = :memberUid LIMIT 1")
    suspend fun getDeskMember(deskId: String, memberUid: String): DeskMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeskMember(entity: DeskMemberEntity)

    @Query("DELETE FROM desk_members WHERE deskId = :deskId AND userId = :memberUid")
    suspend fun deleteDeskMember(deskId: String, memberUid: String)

    // --- Desk Activities ---
    @Query("SELECT * FROM desk_activities WHERE deskId = :deskId ORDER BY createdAtEpochMs DESC")
    fun observeDeskActivities(deskId: String): Flow<List<DeskActivityEntity>>

    @Query("SELECT * FROM desk_activities WHERE id = :activityId AND deskId = :deskId LIMIT 1")
    suspend fun getDeskActivity(deskId: String, activityId: String): DeskActivityEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDeskActivity(entity: DeskActivityEntity)

    // --- Hashed Desk Invites ---
    @Query("SELECT * FROM desk_invites WHERE codeHash = :codeHash LIMIT 1")
    suspend fun getInviteByHash(codeHash: String): DeskInviteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInvite(entity: DeskInviteEntity)

    @Query("UPDATE desk_invites SET active = 0, usedByUid = :usedByUid, updatedAtEpochMs = :updatedAt WHERE codeHash = :codeHash")
    suspend fun deactivateInvite(codeHash: String, usedByUid: String?, updatedAt: Long)
}

@Database(
    entities = [
        UserProfileEntity::class,
        StudyTaskEntity::class,
        StudySessionEntity::class,
        DeskEntity::class,
        DeskMemberEntity::class,
        DeskActivityEntity::class,
        DeskInviteEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(StringListConverters::class)
abstract class WorkTogetherDatabase : RoomDatabase() {
    abstract fun dao(): WorkTogetherDao

    companion object {
        @Volatile
        private var INSTANCE: WorkTogetherDatabase? = null

        fun getInstance(context: Context): WorkTogetherDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WorkTogetherDatabase::class.java,
                    "work_together.db"
                ).build().also { INSTANCE = it }
            }
        }

        fun createInMemory(context: Context): WorkTogetherDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                WorkTogetherDatabase::class.java
            ).allowMainThreadQueries().build()
        }
    }
}

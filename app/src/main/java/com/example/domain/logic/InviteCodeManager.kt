package com.example.domain.logic

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Invite code generator, SHA-256 hasher, expiration checker, and deep-link parser.
 * Security rule: Raw invite codes are shown once to the creator in memory/UI and NEVER
 * written to Firestore or emitted to logs. Firestore stores ONLY the 64-char SHA-256 hex digest.
 */
object InviteCodeManager {

    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // Excludes 0, O, 1, I
    const val CODE_LENGTH = 6
    const val DEFAULT_TTL_MILLIS = 24L * 60L * 60L * 1000L // 24 hours
    const val DEEP_LINK_PREFIX = "worktogether://join?code="

    private val secureRandom = SecureRandom()

    data class GeneratedInvite(
        val rawCode: String,
        val codeHash: String,
        val inviteLink: String,
        val expiresAtMillis: Long
    )

    fun generateInvite(
        nowEpochMs: Long = System.currentTimeMillis(),
        ttlMillis: Long = DEFAULT_TTL_MILLIS
    ): GeneratedInvite {
        val raw = buildString(CODE_LENGTH) {
            repeat(CODE_LENGTH) {
                append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)])
            }
        }
        val hash = hashCode(raw)
        return GeneratedInvite(
            rawCode = raw,
            codeHash = hash,
            inviteLink = buildInviteLink(raw),
            expiresAtMillis = nowEpochMs + ttlMillis
        )
    }

    /**
     * Normalizes user input (accepts either raw code or full deep link) into uppercase alphanumeric.
     */
    fun normalizeInputCode(input: String): String {
        val trimmed = input.trim()
        val extracted = if (trimmed.contains("code=", ignoreCase = true)) {
            trimmed.substringAfter("code=", "").substringBefore("&").trim()
        } else {
            trimmed
        }
        return extracted.replace("-", "").replace(" ", "").uppercase()
    }

    fun isValidFormat(rawOrLink: String): Boolean {
        val normalized = normalizeInputCode(rawOrLink)
        return normalized.length == CODE_LENGTH && normalized.all { it in CODE_ALPHABET }
    }

    fun hashCode(rawOrLink: String): String {
        val normalized = normalizeInputCode(rawOrLink)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun buildInviteLink(rawCode: String): String = "$DEEP_LINK_PREFIX${normalizeInputCode(rawCode)}"

    fun isExpired(expiresAtMillis: Long, nowEpochMs: Long = System.currentTimeMillis()): Boolean {
        return nowEpochMs >= expiresAtMillis
    }

    fun formatRemainingTimeZh(expiresAtMillis: Long, nowEpochMs: Long = System.currentTimeMillis()): String {
        val remainingMs = expiresAtMillis - nowEpochMs
        if (remainingMs <= 0L) return "已过期"
        val hours = remainingMs / (60L * 60L * 1000L)
        val mins = (remainingMs % (60L * 60L * 1000L)) / (60L * 1000L)
        return if (hours > 0) "${hours}小时${mins}分后过期" else "${mins.coerceAtLeast(1)}分钟后过期"
    }
}

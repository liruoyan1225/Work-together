package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.auth.OtpChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.authSessionDataStore by preferencesDataStore(name = "work_together_auth_session")

data class AuthSession(
    val uid: String,
    val channel: OtpChannel,
    val contact: String
) {
    val boundPhone: String? get() = if (channel == OtpChannel.PHONE) contact else null
    val boundEmail: String? get() = if (channel == OtpChannel.EMAIL) contact else null

    val defaultDisplayName: String
        get() = when (channel) {
            OtpChannel.PHONE -> "番茄${contact.takeLast(4)}"
            OtpChannel.EMAIL -> contact.substringBefore("@").take(12).ifBlank { "番茄同学" }
        }
}

sealed interface AuthSessionState {
    data object Loading : AuthSessionState
    data object SignedOut : AuthSessionState
    data class SignedIn(val session: AuthSession) : AuthSessionState
}

/**
 * Persists the verified Phone/Email OTP session in DataStore Preferences.
 * Security rules:
 * - Never persists or logs verification codes or auth tokens.
 * - Derives deterministic account UIDs via SHA-256 of normalized contact identity
 *   so repeated logins with the same phone/email always reconnect to the same user record.
 */
class AuthSessionStore(private val context: Context) {

    private val keyUid = stringPreferencesKey("auth_uid")
    private val keyChannel = stringPreferencesKey("auth_channel")
    private val keyContact = stringPreferencesKey("auth_contact")

    val sessionStateFlow: Flow<AuthSessionState> = context.authSessionDataStore.data.map { prefs ->
        val uid = prefs[keyUid]
        val rawChannel = prefs[keyChannel]
        val contact = prefs[keyContact]
        if (uid.isNullOrBlank() || contact.isNullOrBlank()) {
            AuthSessionState.SignedOut
        } else {
            val channel = OtpChannel.entries.firstOrNull { it.name == rawChannel } ?: OtpChannel.PHONE
            AuthSessionState.SignedIn(AuthSession(uid = uid, channel = channel, contact = contact))
        }
    }

    suspend fun signIn(channel: OtpChannel, rawContact: String): AuthSession {
        val normalized = normalizeContact(channel, rawContact)
        val uid = deriveAccountUid(channel, normalized)
        context.authSessionDataStore.edit { prefs ->
            prefs[keyUid] = uid
            prefs[keyChannel] = channel.name
            prefs[keyContact] = normalized
        }
        return AuthSession(uid = uid, channel = channel, contact = normalized)
    }

    suspend fun signOut() {
        context.authSessionDataStore.edit { prefs ->
            prefs.remove(keyUid)
            prefs.remove(keyChannel)
            prefs.remove(keyContact)
        }
    }

    companion object {
        fun normalizeContact(channel: OtpChannel, raw: String): String {
            val trimmed = raw.trim()
            return when (channel) {
                OtpChannel.PHONE -> trimmed.replace(Regex("[\\s\\-]"), "")
                OtpChannel.EMAIL -> trimmed.lowercase()
            }
        }

        fun deriveAccountUid(channel: OtpChannel, normalizedContact: String): String {
            val input = "${channel.name.lowercase()}:$normalizedContact"
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            val hex = digest.joinToString("") { "%02x".format(it) }
            return "u_${hex.take(24)}"
        }
    }
}

package com.example.domain.auth

import com.example.BuildConfig
import java.security.SecureRandom

enum class OtpChannel(val labelZh: String) {
    PHONE("手机号"),
    EMAIL("邮箱")
}

data class OtpChallengeResult(
    val accepted: Boolean,
    val isLocalDevAdapter: Boolean,
    val devPreviewCode: String? = null,
    val message: String
)

interface OtpVerificationAdapter {
    val isLocalDevMode: Boolean
    fun sendCode(channel: OtpChannel, target: String, nowEpochMs: Long = System.currentTimeMillis()): OtpChallengeResult
    fun verifyCode(channel: OtpChannel, target: String, inputCode: String, nowEpochMs: Long = System.currentTimeMillis()): Result<Unit>
}

/**
 * Clearly marked local development OTP verification adapter.
 * Security rules:
 * - Never writes OTP codes to Logcat or persistent storage.
 * - Keeps transient verification codes in memory with a 5-minute TTL.
 * - In production, swap with an HTTP adapter reading BuildConfig.OTP_GATEWAY_BASE_URL
 *   and BuildConfig.OTP_GATEWAY_API_KEY configured via AI Studio Secrets / .env.
 */
class LocalDevOtpAdapter(
    private val ttlMillis: Long = 5L * 60L * 1000L
) : OtpVerificationAdapter {

    private data class PendingChallenge(
        val code: String,
        val expiresAtEpochMs: Long
    )

    private val secureRandom = SecureRandom()
    private val pending = mutableMapOf<String, PendingChallenge>()

    override val isLocalDevMode: Boolean = true

    override fun sendCode(channel: OtpChannel, target: String, nowEpochMs: Long): OtpChallengeResult {
        val normalized = target.trim()
        if (!isValidTarget(channel, normalized)) {
            return OtpChallengeResult(
                accepted = false,
                isLocalDevAdapter = true,
                message = if (channel == OtpChannel.PHONE) "请输入有效的手机号（6-15位数字）" else "请输入有效的邮箱地址"
            )
        }
        val code = (100000 + secureRandom.nextInt(900000)).toString()
        pending[keyOf(channel, normalized)] = PendingChallenge(code, nowEpochMs + ttlMillis)
        return OtpChallengeResult(
            accepted = true,
            isLocalDevAdapter = true,
            devPreviewCode = if (BuildConfig.DEBUG) code else null,
            message = "本地测试验证码已生成（仅开发环境内存生效，不写入日志）"
        )
    }

    override fun verifyCode(
        channel: OtpChannel,
        target: String,
        inputCode: String,
        nowEpochMs: Long
    ): Result<Unit> {
        val key = keyOf(channel, target.trim())
        val challenge = pending[key]
            ?: return Result.failure(IllegalStateException("请先获取验证码"))
        if (nowEpochMs >= challenge.expiresAtEpochMs) {
            pending.remove(key)
            return Result.failure(IllegalStateException("验证码已过期，请重新获取"))
        }
        if (challenge.code != inputCode.trim()) {
            return Result.failure(IllegalArgumentException("验证码不正确"))
        }
        pending.remove(key)
        return Result.success(Unit)
    }

    private fun keyOf(channel: OtpChannel, target: String): String = "${channel.name}:${target.lowercase()}"

    companion object {
        fun isValidTarget(channel: OtpChannel, target: String): Boolean {
            return when (channel) {
                OtpChannel.PHONE -> target.matches(Regex("^\\+?[0-9]{6,15}$"))
                OtpChannel.EMAIL -> target.matches(Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
            }
        }
    }
}

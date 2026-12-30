package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.auth.LocalDevOtpAdapter
import com.example.domain.auth.OtpChannel
import com.example.domain.auth.OtpVerificationAdapter
import com.example.ui.components.CreamCard
import com.example.ui.components.TwinTomatoEmblem
import com.example.ui.components.WorkTogetherGradientTitle
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.CreamSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.TomatoDeep
import com.example.ui.theme.TomatoRed
import com.example.ui.theme.TomatoSoft
import com.example.ui.theme.WhitePure
import kotlinx.coroutines.delay

/**
 * Login screen strictly following Work Together visual spec:
 * - Warm cream canvas, rounded card, tomato-red primary button
 * - Hero area contains ONLY the expressionless twin-tomato emblem and full-span gradient "Work Together"
 * - No Chinese brand name or tagline/slogan
 * - Phone OTP & Email OTP verification login with auto-registration on first verification
 */
@Composable
fun LoginScreen(
    otpAdapter: OtpVerificationAdapter = remember { LocalDevOtpAdapter() },
    onVerifiedLogin: (channel: OtpChannel, contact: String) -> Unit
) {
    var selectedChannel by remember { mutableStateOf(OtpChannel.PHONE) }
    var contactInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }
    var cooldownSeconds by remember { mutableIntStateOf(0) }
    var devPreviewCode by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }

    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000L)
            cooldownSeconds -= 1
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            TwinTomatoEmblem(
                size = 104.dp,
                modifier = Modifier.testTag("login_twin_tomato_icon")
            )

            Spacer(modifier = Modifier.height(10.dp))

            WorkTogetherGradientTitle()

            Spacer(modifier = Modifier.height(32.dp))

            CreamCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 28.dp
            ) {
                // Segmented switcher: Phone OTP vs Email OTP
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CreamSurface,
                    border = BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ChannelSegmentButton(
                            label = "手机号登录",
                            selected = selectedChannel == OtpChannel.PHONE,
                            onClick = {
                                if (selectedChannel != OtpChannel.PHONE) {
                                    selectedChannel = OtpChannel.PHONE
                                    contactInput = ""
                                    codeInput = ""
                                    devPreviewCode = null
                                    statusMessage = null
                                    isError = false
                                    cooldownSeconds = 0
                                }
                            },
                            testTag = "login_tab_phone",
                            modifier = Modifier.weight(1f)
                        )
                        ChannelSegmentButton(
                            label = "邮箱登录",
                            selected = selectedChannel == OtpChannel.EMAIL,
                            onClick = {
                                if (selectedChannel != OtpChannel.EMAIL) {
                                    selectedChannel = OtpChannel.EMAIL
                                    contactInput = ""
                                    codeInput = ""
                                    devPreviewCode = null
                                    statusMessage = null
                                    isError = false
                                    cooldownSeconds = 0
                                }
                            },
                            testTag = "login_tab_email",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Phone or Email input
                OutlinedTextField(
                    value = contactInput,
                    onValueChange = {
                        if (it.length <= 120) {
                            contactInput = it
                            if (isError) {
                                statusMessage = null
                                isError = false
                            }
                        }
                    },
                    label = {
                        Text(if (selectedChannel == OtpChannel.PHONE) "手机号" else "邮箱地址")
                    },
                    placeholder = {
                        Text(
                            text = if (selectedChannel == OtpChannel.PHONE) "例如 13800138000" else "例如 name@example.com",
                            color = InkMuted
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (selectedChannel == OtpChannel.PHONE) KeyboardType.Phone else KeyboardType.Email
                    ),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TomatoRed,
                        unfocusedBorderColor = HairlineBorder,
                        focusedLabelColor = TomatoRed,
                        cursorColor = TomatoRed
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_contact_input")
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 6-digit OTP code input + send button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(6)
                            codeInput = digits
                            if (isError) {
                                statusMessage = null
                                isError = false
                            }
                        },
                        label = { Text("验证码") },
                        placeholder = { Text("6位数字", color = InkMuted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TomatoRed,
                            unfocusedBorderColor = HairlineBorder,
                            focusedLabelColor = TomatoRed,
                            cursorColor = TomatoRed
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("login_code_input")
                    )

                    OutlinedButton(
                        onClick = {
                            val res = otpAdapter.sendCode(selectedChannel, contactInput)
                            statusMessage = res.message
                            isError = !res.accepted
                            if (res.accepted) {
                                devPreviewCode = res.devPreviewCode
                                cooldownSeconds = 60
                            }
                        },
                        enabled = cooldownSeconds == 0 && !isSubmitting,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, if (cooldownSeconds == 0) TomatoRed else HairlineBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("login_send_code_button")
                    ) {
                        Text(
                            text = if (cooldownSeconds > 0) "${cooldownSeconds}s" else "获取验证码",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (cooldownSeconds == 0) TomatoRed else InkMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Clearly labeled Local Dev OTP preview pill (debug builds only; never logged)
                val preview = devPreviewCode
                if (preview != null && otpAdapter.isLocalDevMode) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = AmberSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_dev_otp_hint")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "本地测试验证码：$preview",
                                style = MaterialTheme.typography.labelMedium,
                                color = TomatoDeep,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { codeInput = preview },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("login_fill_dev_code_button")
                            ) {
                                Text("填入", color = TomatoRed, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                if (statusMessage != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = if (isError) TomatoSoft else CreamSurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isError) TomatoDeep else InkSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Button(
                    onClick = {
                        isSubmitting = true
                        val verifyResult = otpAdapter.verifyCode(selectedChannel, contactInput, codeInput)
                        if (verifyResult.isSuccess) {
                            isError = false
                            statusMessage = null
                            onVerifiedLogin(selectedChannel, contactInput.trim())
                        } else {
                            isSubmitting = false
                            isError = true
                            statusMessage = verifyResult.exceptionOrNull()?.localizedMessage ?: "验证码验证失败"
                        }
                    },
                    enabled = !isSubmitting && contactInput.isNotBlank() && codeInput.length == 6,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TomatoRed,
                        contentColor = WhitePure,
                        disabledContainerColor = TomatoRed.copy(alpha = 0.42f),
                        disabledContentColor = WhitePure.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("otp_login_submit_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = WhitePure,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = "登录 / 注册",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "未注册的手机号或邮箱验证后将自动创建账号",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ChannelSegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) TomatoRed else CreamSurface,
        modifier = modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) WhitePure else InkSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.auth.OtpChallengeResult
import com.example.domain.auth.OtpChannel
import com.example.domain.logic.PrivacySanitizer
import com.example.domain.model.AvatarPreset
import com.example.domain.model.DefaultSubjects
import com.example.domain.model.Desk
import com.example.domain.model.PrivacyLevel
import com.example.domain.model.StudyStatus
import com.example.domain.model.UserProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.CircularTopActionButton
import com.example.ui.components.CreamCard
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.CreamSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SageGreen
import com.example.ui.theme.SageSoft
import com.example.ui.theme.TomatoDeep
import com.example.ui.theme.TomatoRed
import com.example.ui.theme.TomatoSoft
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WhitePure
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: UserProfile?,
    loginIdentityLabel: String,
    desk: Desk?,
    onSaveNicknameAndAvatar: (nickname: String, preset: String, localUri: String?, clearLocalUri: Boolean) -> Unit,
    onSaveDailyGoal: (Int) -> Unit,
    onSaveSubjects: (List<String>) -> Unit,
    onSavePrivacy: (PrivacyLevel) -> Unit,
    onSaveReminder: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onSendBindingOtp: (OtpChannel, String) -> OtpChallengeResult,
    onVerifyAndBindContact: (OtpChannel, String, String, (Boolean, String) -> Unit) -> Unit,
    onSignOut: () -> Unit
) {
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showSubjectDialog by remember { mutableStateOf(false) }
    var bindingChannelDialog by remember { mutableStateOf<OtpChannel?>(null) }

    val displayName = profile?.displayName?.ifBlank { "番茄同学" } ?: "番茄同学"
    val presetId = profile?.avatarPreset ?: AvatarPreset.TOMATO_CREAM.id
    val goalMinutes = profile?.goalMinutesInt ?: 90
    val subjects = profile?.subjects?.takeIf { it.isNotEmpty() } ?: DefaultSubjects
    val privacyLevel = profile?.privacyEnum ?: PrivacyLevel.SUBJECT_ONLY
    val reminderEnabled = profile?.reminderEnabled ?: true
    val reminderHour = (profile?.reminderHour ?: 20L).toInt().coerceIn(0, 23)
    val reminderMinute = (profile?.reminderMinute ?: 0L).toInt().coerceIn(0, 59)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag("profile_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Clean Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "我的",
                style = MaterialTheme.typography.headlineLarge,
                color = InkPrimary
            )
            CircularTopActionButton(
                icon = Icons.Default.Edit,
                contentDescription = "编辑头像和昵称",
                onClick = { showEditProfileDialog = true },
                testTag = "profile_top_edit_button"
            )
        }

        // 2. Profile Identity Card
        CreamCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AvatarBadge(
                    presetId = presetId,
                    localUri = profile?.avatarLocalUri,
                    size = 64.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("profile_nickname_text")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = when {
                            desk == null -> "未配对 Desk"
                            desk.memberUids.size >= 2 -> "已与伙伴同桌学习 (2/2)"
                            else -> "已创建 Desk，等待伙伴加入 (1/2)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (desk != null && desk.memberUids.size >= 2) SageGreen else InkSecondary
                    )
                }
                OutlinedButton(
                    onClick = { showEditProfileDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, HairlineBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("profile_edit_button")
                ) {
                    Text("编辑", color = InkPrimary, maxLines = 1)
                }
            }
        }

        // 3. Partner Privacy (3 Tiers + Live Preview)
        CreamCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_privacy_card")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = TomatoRed,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "伙伴隐私设置",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrivacyLevel.entries.forEach { level ->
                    val selected = privacyLevel == level
                    Surface(
                        onClick = { onSavePrivacy(level) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) TomatoSoft else CreamSurface,
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) TomatoRed else HairlineBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("privacy_option_${level.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = level.labelZh,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) TomatoDeep else InkPrimary
                                )
                                Text(
                                    text = level.descZh,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "已选中",
                                    tint = TomatoRed,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            val preview = PrivacySanitizer.sanitizePresenceLabel(
                privacyLevel = privacyLevel,
                status = StudyStatus.FOCUSING,
                taskTitle = "精读英语阅读 2 篇",
                subject = "英语"
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SageSoft,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "伙伴端展示预览：$preview",
                    style = MaterialTheme.typography.labelMedium,
                    color = SageGreen,
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("profile_privacy_preview")
                )
            }
        }

        // 4. Daily Goal & Subjects
        CreamCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "每日目标：${goalMinutes} 分钟",
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(30, 60, 90, 120, 180).forEach { mins ->
                    FilterChip(
                        selected = goalMinutes == mins,
                        onClick = { onSaveDailyGoal(mins) },
                        label = { Text("${mins}m") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TomatoSoft,
                            selectedLabelColor = TomatoRed
                        ),
                        modifier = Modifier.testTag("profile_goal_$mins")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "我的科目",
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary
                )
                TextButton(
                    onClick = { showSubjectDialog = true },
                    modifier = Modifier.testTag("profile_add_subject_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = TomatoRed)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("管理科目", color = TomatoRed)
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                subjects.forEach { subj ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CreamSurface,
                        border = BorderStroke(1.dp, HairlineBorder)
                    ) {
                        Text(
                            text = subj,
                            style = MaterialTheme.typography.labelMedium,
                            color = InkPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // 5. Study Reminder Preference
        CreamCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = null,
                        tint = WarmAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "每日学习提醒",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = String.format(Locale.US, "提醒时间 %02d:%02d", reminderHour, reminderMinute),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { onSaveReminder(it, reminderHour, reminderMinute) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = WhitePure,
                        checkedTrackColor = TomatoRed
                    ),
                    modifier = Modifier.testTag("profile_reminder_switch")
                )
            }
            if (reminderEnabled) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(9 to 0, 14 to 0, 19 to 30, 20 to 0, 21 to 0).forEach { (h, m) ->
                        val label = String.format(Locale.US, "%02d:%02d", h, m)
                        FilterChip(
                            selected = reminderHour == h && reminderMinute == m,
                            onClick = { onSaveReminder(true, h, m) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TomatoSoft,
                                selectedLabelColor = TomatoRed
                            )
                        )
                    }
                }
            }
        }

        // 6. Account Binding (Phone / Email OTP Login & Contact Binding)
        CreamCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "账号与绑定",
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "当前登录账号：$loginIdentityLabel",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            AccountBindRow(
                icon = Icons.Default.PhoneAndroid,
                title = "手机号验证码绑定",
                value = profile?.boundPhone ?: "未绑定",
                onClick = { bindingChannelDialog = OtpChannel.PHONE },
                testTag = "profile_bind_phone_row"
            )

            Spacer(modifier = Modifier.height(8.dp))

            AccountBindRow(
                icon = Icons.Default.Email,
                title = "邮箱验证码绑定",
                value = profile?.boundEmail ?: "未绑定",
                onClick = { bindingChannelDialog = OtpChannel.EMAIL },
                testTag = "profile_bind_email_row"
            )
        }

        // 7. Sign Out
        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, TomatoRed.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("profile_sign_out_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                tint = TomatoRed,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("退出登录 / 切换账号", color = TomatoRed, style = MaterialTheme.typography.titleSmall)
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            initialName = displayName,
            initialPreset = presetId,
            initialLocalUri = profile?.avatarLocalUri,
            onDismiss = { showEditProfileDialog = false },
            onSave = { name, preset, uri, clearUri ->
                onSaveNicknameAndAvatar(name, preset, uri, clearUri)
                showEditProfileDialog = false
            }
        )
    }

    if (showSubjectDialog) {
        ManageSubjectsDialog(
            initialSubjects = subjects,
            onDismiss = { showSubjectDialog = false },
            onSave = { updated ->
                onSaveSubjects(updated)
                showSubjectDialog = false
            }
        )
    }

    val activeChannel = bindingChannelDialog
    if (activeChannel != null) {
        OtpBindingDialog(
            channel = activeChannel,
            initialValue = if (activeChannel == OtpChannel.PHONE) profile?.boundPhone.orEmpty() else profile?.boundEmail.orEmpty(),
            onSendOtp = onSendBindingOtp,
            onVerifyAndBind = onVerifyAndBindContact,
            onDismiss = { bindingChannelDialog = null }
        )
    }
}

@Composable
private fun AccountBindRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = CreamSurface,
        border = BorderStroke(1.dp, HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(icon, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(18.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                    Text(
                        text = value,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text("验证绑定", style = MaterialTheme.typography.labelMedium, color = TomatoRed)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditProfileDialog(
    initialName: String,
    initialPreset: String,
    initialLocalUri: String?,
    onDismiss: () -> Unit,
    onSave: (name: String, preset: String, uri: String?, clearUri: Boolean) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedPreset by remember { mutableStateOf(initialPreset) }
    var localUri by remember { mutableStateOf(initialLocalUri) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) localUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CreamBackground,
        title = { Text("修改头像与昵称") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AvatarBadge(presetId = selectedPreset, localUri = localUri, size = 56.dp)
                    OutlinedButton(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("相册选图", maxLines = 1)
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvatarPreset.entries.forEach { preset ->
                        val selected = selectedPreset == preset.id && localUri == null
                        Surface(
                            shape = CircleShape,
                            color = Color(preset.bgHex),
                            border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) TomatoRed else HairlineBorder),
                            modifier = Modifier
                                .size(48.dp)
                                .clickable {
                                    selectedPreset = preset.id
                                    localUri = null
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(preset.symbol, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 30) name = it },
                    label = { Text("昵称") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name.trim().ifBlank { "番茄同学" },
                        selectedPreset,
                        localUri,
                        initialLocalUri != null && localUri == null
                    )
                },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure)
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = InkSecondary) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageSubjectsDialog(
    initialSubjects: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    var list by remember { mutableStateOf(initialSubjects) }
    var input by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CreamBackground,
        title = { Text("管理学习科目") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    list.forEach { subj ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CreamSurface,
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 2.dp)
                            ) {
                                Text(subj, style = MaterialTheme.typography.bodySmall)
                                IconButton(onClick = { if (list.size > 1) list = list - subj }) {
                                    Icon(Icons.Default.Close, contentDescription = "删除 $subj", modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { if (it.length <= 20) input = it },
                        placeholder = { Text("新科目名称") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val clean = input.trim()
                            if (clean.isNotEmpty() && clean !in list && list.size < 12) {
                                list = list + clean
                                input = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure)
                    ) {
                        Text("添加")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(list) },
                colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure)
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = InkSecondary) }
        }
    )
}

@Composable
private fun OtpBindingDialog(
    channel: OtpChannel,
    initialValue: String,
    onSendOtp: (OtpChannel, String) -> OtpChallengeResult,
    onVerifyAndBind: (OtpChannel, String, String, (Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var target by remember { mutableStateOf(initialValue) }
    var code by remember { mutableStateOf("") }
    var devPreview by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CreamBackground,
        title = { Text("绑定${channel.labelZh}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AmberSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "DEV 本地测试验证码适配器：仅在内存中生成临时验证码，不写入日志。生产环境通过 .env 配置短信/邮件网关。",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it },
                    label = { Text(channel.labelZh) },
                    placeholder = { Text(if (channel == OtpChannel.PHONE) "13800138000" else "name@example.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { if (it.length <= 6) code = it },
                        label = { Text("6位验证码") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val res = onSendOtp(channel, target)
                            feedback = res.message
                            devPreview = res.devPreviewCode
                        }
                    ) {
                        Text("获取验证码", maxLines = 1)
                    }
                }

                if (devPreview != null) {
                    Text(
                        text = "开发环境测试码：$devPreview",
                        style = MaterialTheme.typography.labelMedium,
                        color = TomatoDeep,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (feedback != null) {
                    Text(
                        text = feedback.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onVerifyAndBind(channel, target, code) { ok, msg ->
                        feedback = msg
                        if (ok) onDismiss()
                    }
                },
                enabled = target.isNotBlank() && code.length == 6,
                colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure)
            ) {
                Text("验证并绑定")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = InkSecondary) }
        }
    )
}

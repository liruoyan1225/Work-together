package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.PhotoLibrary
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.example.domain.logic.InviteCodeManager
import com.example.domain.model.AvatarPreset
import com.example.domain.model.DefaultSubjects
import com.example.domain.model.UserProfile
import com.example.ui.components.AvatarBadge
import com.example.ui.components.CircularTopActionButton
import com.example.ui.components.CreamCard
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.CreamSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.TomatoRed
import com.example.ui.theme.TomatoSoft
import com.example.ui.theme.WhitePure

private enum class OnboardingDeskChoice { CREATE, JOIN, SOLO }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialProfile: UserProfile?,
    initialInviteCode: String?,
    onComplete: (
        displayName: String,
        avatarPreset: String,
        avatarLocalUri: String?,
        dailyGoalMinutes: Int,
        subjects: List<String>,
        createDesk: Boolean,
        joinCode: String?
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var displayName by remember(initialProfile) {
        mutableStateOf(initialProfile?.displayName?.ifBlank { "番茄同学" } ?: "番茄同学")
    }
    var selectedPreset by remember(initialProfile) {
        mutableStateOf(initialProfile?.avatarPreset ?: AvatarPreset.TOMATO_CREAM.id)
    }
    var localAvatarUri by remember(initialProfile) {
        mutableStateOf(initialProfile?.avatarLocalUri)
    }
    var dailyGoalMinutes by remember(initialProfile) {
        mutableIntStateOf(initialProfile?.goalMinutesInt ?: 90)
    }
    val subjects = remember(initialProfile) {
        mutableStateListOf<String>().apply {
            val base = initialProfile?.subjects?.takeIf { it.isNotEmpty() } ?: DefaultSubjects
            addAll(base)
        }
    }
    var newSubjectInput by remember { mutableStateOf("") }
    var deskChoice by remember(initialInviteCode) {
        mutableStateOf(if (!initialInviteCode.isNullOrBlank()) OnboardingDeskChoice.JOIN else OnboardingDeskChoice.CREATE)
    }
    var inviteCodeInput by remember(initialInviteCode) {
        mutableStateOf(initialInviteCode.orEmpty())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            localAvatarUri = uri.toString()
        }
    }

    BackHandler(enabled = step > 0) {
        validationError = null
        step -= 1
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            // Top bar & step pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (step > 0) {
                    CircularTopActionButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "上一步",
                        onClick = {
                            validationError = null
                            step -= 1
                        },
                        testTag = "onboarding_back_button"
                    )
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { idx ->
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (idx == step) 28.dp else 10.dp)
                                .clip(CircleShape)
                                .background(if (idx <= step) TomatoRed else HairlineBorder)
                        )
                    }
                }

                Spacer(modifier = Modifier.size(48.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (step) {
                    0 -> {
                        Text(
                            text = "先认识一下你",
                            style = MaterialTheme.typography.headlineLarge,
                            color = InkPrimary
                        )
                        Text(
                            text = "选择喜欢的头像并填一个昵称，好友将在 Desk 里看到它们",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )

                        CreamCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AvatarBadge(
                                    presetId = selectedPreset,
                                    localUri = localAvatarUri,
                                    size = 84.dp
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.testTag("onboarding_pick_photo_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("从相册选择头像", maxLines = 1)
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "或使用内置头像",
                                style = MaterialTheme.typography.labelMedium,
                                color = InkSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AvatarPreset.entries.forEach { preset ->
                                    val isSelected = selectedPreset == preset.id && localAvatarUri == null
                                    Surface(
                                        shape = CircleShape,
                                        color = Color(preset.bgHex),
                                        border = BorderStroke(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) TomatoRed else HairlineBorder
                                        ),
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clickable {
                                                selectedPreset = preset.id
                                                localAvatarUri = null
                                            }
                                            .testTag("avatar_preset_${preset.id}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(text = preset.symbol, style = MaterialTheme.typography.titleLarge)
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            OutlinedTextField(
                                value = displayName,
                                onValueChange = {
                                    if (it.length <= 30) {
                                        displayName = it
                                        validationError = null
                                    }
                                },
                                label = { Text("你的昵称") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_nickname_input")
                            )
                        }
                    }

                    1 -> {
                        Text(
                            text = "设定每日目标与科目",
                            style = MaterialTheme.typography.headlineLarge,
                            color = InkPrimary
                        )
                        Text(
                            text = "随时可以在「我的」页面里调整目标和学习科目",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )

                        CreamCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "每日专注目标：${dailyGoalMinutes} 分钟",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(30, 60, 90, 120, 180).forEach { mins ->
                                    FilterChip(
                                        selected = dailyGoalMinutes == mins,
                                        onClick = { dailyGoalMinutes = mins },
                                        label = { Text("${mins}分钟") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = TomatoSoft,
                                            selectedLabelColor = TomatoRed
                                        ),
                                        modifier = Modifier.testTag("goal_chip_$mins")
                                    )
                                }
                            }
                        }

                        CreamCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "常学科目（最多 12 个）",
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                subjects.forEach { subj ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = CreamSurface,
                                        border = BorderStroke(1.dp, HairlineBorder)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 12.dp, end = 4.dp)
                                        ) {
                                            Text(
                                                text = subj,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            IconButton(
                                                onClick = { if (subjects.size > 1) subjects.remove(subj) }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "移除科目 $subj",
                                                    modifier = Modifier.size(16.dp),
                                                    tint = InkSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newSubjectInput,
                                    onValueChange = { if (it.length <= 20) newSubjectInput = it },
                                    placeholder = { Text("添加新科目，如 考研政治") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("onboarding_subject_input")
                                )
                                IconButton(
                                    onClick = {
                                        val clean = newSubjectInput.trim()
                                        if (clean.isNotEmpty() && clean !in subjects && subjects.size < 12) {
                                            subjects.add(clean)
                                            newSubjectInput = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("onboarding_add_subject_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(TomatoRed),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "添加科目",
                                            tint = WhitePure
                                        )
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = "准备你的双人 Desk",
                            style = MaterialTheme.typography.headlineLarge,
                            color = InkPrimary
                        )
                        Text(
                            text = "每个 Desk 最多容纳两人，你们可以实时看到彼此的学习状态与进度",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )

                        DeskOptionCard(
                            title = "创建新的双人 Desk",
                            subtitle = "自动生成 6 位邀请码和邀请链接，发给好友配对",
                            selected = deskChoice == OnboardingDeskChoice.CREATE,
                            onClick = {
                                deskChoice = OnboardingDeskChoice.CREATE
                                validationError = null
                            },
                            testTag = "onboarding_desk_create"
                        )

                        DeskOptionCard(
                            title = "输入邀请码加入好友的 Desk",
                            subtitle = "支持直接粘贴 6 位邀请码或邀请链接",
                            selected = deskChoice == OnboardingDeskChoice.JOIN,
                            onClick = {
                                deskChoice = OnboardingDeskChoice.JOIN
                                validationError = null
                            },
                            testTag = "onboarding_desk_join"
                        )

                        if (deskChoice == OnboardingDeskChoice.JOIN) {
                            OutlinedTextField(
                                value = inviteCodeInput,
                                onValueChange = {
                                    inviteCodeInput = it
                                    validationError = null
                                },
                                label = { Text("邀请码或邀请链接") },
                                placeholder = { Text("例如 WT7K9P") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_invite_code_input")
                            )
                        }

                        DeskOptionCard(
                            title = "先独自开始，稍后配对",
                            subtitle = "随时可以在「伙伴」页面创建或加入 Desk",
                            selected = deskChoice == OnboardingDeskChoice.SOLO,
                            onClick = {
                                deskChoice = OnboardingDeskChoice.SOLO
                                validationError = null
                            },
                            testTag = "onboarding_desk_solo"
                        )
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TomatoRed
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    when (step) {
                        0 -> {
                            if (displayName.trim().isEmpty()) {
                                validationError = "请输入一个昵称"
                            } else {
                                validationError = null
                                step = 1
                            }
                        }
                        1 -> {
                            validationError = null
                            step = 2
                        }
                        else -> {
                            if (deskChoice == OnboardingDeskChoice.JOIN && !InviteCodeManager.isValidFormat(inviteCodeInput)) {
                                validationError = "请输入有效的 6 位邀请码或邀请链接"
                            } else {
                                onComplete(
                                    displayName.trim(),
                                    selectedPreset,
                                    localAvatarUri,
                                    dailyGoalMinutes,
                                    subjects.toList(),
                                    deskChoice == OnboardingDeskChoice.CREATE,
                                    if (deskChoice == OnboardingDeskChoice.JOIN) inviteCodeInput.trim() else null
                                )
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("onboarding_primary_button")
            ) {
                Text(
                    text = if (step < 2) "下一步" else "进入 Work Together",
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DeskOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = if (selected) TomatoSoft else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) TomatoRed else HairlineBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (selected) TomatoRed else CreamSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (selected) Icons.Default.Check else Icons.Default.GroupAdd,
                    contentDescription = null,
                    tint = if (selected) WhitePure else InkSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }
        }
    }
}

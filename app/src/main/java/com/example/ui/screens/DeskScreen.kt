package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.logic.DateKeyUtils
import com.example.domain.logic.InviteCodeManager
import com.example.domain.model.DeskActivity
import com.example.domain.model.DeskMember
import com.example.domain.model.StudyStatus
import com.example.ui.DeskUiState
import com.example.ui.components.AvatarBadge
import com.example.ui.components.CircularTopActionButton
import com.example.ui.components.CreamCard
import com.example.ui.components.TwinTomatoEmblem
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.CreamSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SageGreen
import com.example.ui.theme.SageSoft
import com.example.ui.theme.TomatoApricot
import com.example.ui.theme.TomatoDeep
import com.example.ui.theme.TomatoRed
import com.example.ui.theme.TomatoSoft
import com.example.ui.theme.TomatoWarm
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WhitePure

private val ReactionEmojis = listOf("🍅", "👏", "🔥", "💪")

/**
 * Third main tab: Desk.
 * Heading is strictly fixed as "Desk" (never "我们的书桌").
 */
@Composable
fun DeskScreen(
    currentUserId: String,
    deskUiState: DeskUiState,
    pendingInviteCode: String?,
    onClearPendingInviteCode: () -> Unit,
    onCreateDesk: () -> Unit,
    onJoinDesk: (String) -> Unit,
    onRefreshInvite: () -> Unit,
    onUnpairDesk: () -> Unit,
    onPokePartner: () -> Unit,
    onToggleReaction: (DeskActivity, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showJoinDialog by remember { mutableStateOf(false) }
    var showUnpairDialog by remember { mutableStateOf(false) }
    var joinInput by remember { mutableStateOf("") }

    LaunchedEffect(pendingInviteCode) {
        if (!pendingInviteCode.isNullOrBlank() && deskUiState.desk == null) {
            joinInput = pendingInviteCode
            showJoinDialog = true
        }
    }

    val desk = deskUiState.desk
    val myMember = deskUiState.myMember
    val partnerMember = deskUiState.partnerMember

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .testTag("desk_screen"),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Top Bar: Fixed title "Desk" + right-side circular icon buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Desk",
                    style = MaterialTheme.typography.headlineLarge,
                    color = InkPrimary,
                    modifier = Modifier.testTag("desk_title_text")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (desk == null) {
                        CircularTopActionButton(
                            icon = Icons.Default.GroupAdd,
                            contentDescription = "输入邀请码加入",
                            onClick = { showJoinDialog = true },
                            testTag = "desk_top_join_button"
                        )
                    } else {
                        if (desk.memberUids.size < 2) {
                            CircularTopActionButton(
                                icon = Icons.Default.Refresh,
                                contentDescription = "刷新邀请码",
                                onClick = onRefreshInvite,
                                testTag = "desk_top_refresh_invite_button"
                            )
                        }
                        CircularTopActionButton(
                            icon = Icons.Default.LinkOff,
                            contentDescription = "解除双人关系",
                            onClick = { showUnpairDialog = true },
                            testTag = "desk_top_unpair_button"
                        )
                    }
                }
            }
        }

        if (desk == null) {
            // Unpaired onboarding card
            item {
                CreamCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("desk_unpaired_card"),
                    cornerRadius = 28.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        TwinTomatoEmblem(size = 84.dp)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "和一位朋友同桌学习",
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "每个 Desk 最多 2 人，实时同步彼此的学习状态、专注时长与今日动态，同时严格保护隐私标题。",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = onCreateDesk,
                            enabled = !deskUiState.isBusy,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("desk_create_button")
                        ) {
                            if (deskUiState.isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = WhitePure,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("创建双人 Desk", maxLines = 1)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedButton(
                            onClick = { showJoinDialog = true },
                            enabled = !deskUiState.isBusy,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("desk_join_button")
                        ) {
                            Text("输入邀请码加入", color = InkPrimary, maxLines = 1)
                        }
                    }
                }
            }
        } else {
            // Shared Total Study Banner
            item {
                val combinedToday = (myMember?.todayMinutes ?: 0L) + (partnerMember?.todayMinutes ?: 0L)
                val sharedTotal = maxOf(
                    desk.totalSharedMinutes,
                    (myMember?.totalFocusMinutes ?: 0L) + (partnerMember?.totalFocusMinutes ?: 0L)
                ).toInt()

                Surface(
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("desk_shared_summary_card")
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(TomatoRed, TomatoWarm, TomatoApricot)
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "共同累计专注",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WhitePure.copy(alpha = 0.88f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = WhitePure.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = "${desk.memberUids.size}/2 人在桌",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WhitePure,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Text(
                                text = DateKeyUtils.formatMinutesCompact(sharedTotal),
                                style = MaterialTheme.typography.displayLarge.copy(fontFamily = MonoFontFamily),
                                color = WhitePure
                            )
                            Text(
                                text = "今日双人合计 ${combinedToday} 分钟",
                                style = MaterialTheme.typography.bodySmall,
                                color = WhitePure.copy(alpha = 0.92f)
                            )
                        }
                    }
                }
            }

            // Recent poke banner if partner poked me recently (within last 6 hours)
            val recentlyPoked = myMember != null &&
                myMember.lastPokedAtEpochMs > 0L &&
                (System.currentTimeMillis() - myMember.lastPokedAtEpochMs) < 6L * 3600_000L &&
                myMember.lastPokedByUid != null &&
                myMember.lastPokedByUid != currentUserId

            if (recentlyPoked) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = AmberSoft,
                        border = BorderStroke(1.dp, WarmAmber.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = WarmAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${partnerMember?.displayName ?: "伙伴"} 刚刚轻轻戳了你一下，一起加油！",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Invite card if waiting for partner (1/2)
            if (desk.memberUids.size < 2) {
                item {
                    val generated = deskUiState.latestGeneratedInvite
                    val expiryMs = generated?.expiresAtMillis ?: desk.inviteExpiresAtMillis ?: 0L
                    val remainingLabel = if (expiryMs > 0L) {
                        InviteCodeManager.formatRemainingTimeZh(expiryMs)
                    } else {
                        "点击刷新生成新邀请码"
                    }

                    CreamCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("desk_invite_waiting_card")
                    ) {
                        Text(
                            text = "邀请好友加入 Desk",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "邀请码仅以哈希形式保存在云端，有效期状态：$remainingLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        if (generated != null && !InviteCodeManager.isExpired(generated.expiresAtMillis)) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = TomatoSoft,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = generated.rawCode,
                                        style = MaterialTheme.typography.headlineLarge.copy(
                                            fontFamily = MonoFontFamily
                                        ),
                                        color = TomatoDeep,
                                        modifier = Modifier.testTag("desk_invite_code_value")
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = generated.inviteLink,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        copyToClipboard(context, generated.rawCode)
                                        onShowMessage("已复制邀请码 ${generated.rawCode}")
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("desk_copy_code_button")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("复制码", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        shareInvite(context, generated.rawCode, generated.inviteLink)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, HairlineBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("desk_share_link_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp), tint = InkPrimary)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("分享链接", color = InkPrimary, maxLines = 1)
                                }
                            }
                        } else {
                            Button(
                                onClick = onRefreshInvite,
                                enabled = !deskUiState.isBusy,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("desk_refresh_invite_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("刷新生成新邀请码", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // Dual Partner Status Cards
            item {
                Text(
                    text = "双人实时状态",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary
                )
            }

            if (partnerMember != null) {
                item {
                    DeskMemberStatusCard(
                        member = partnerMember,
                        isSelf = false,
                        onPoke = onPokePartner
                    )
                }
            }

            if (myMember != null) {
                item {
                    DeskMemberStatusCard(
                        member = myMember,
                        isSelf = true,
                        onPoke = null
                    )
                }
            }

            // Today's Activity Feed
            item {
                Text(
                    text = "今日动态",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (deskUiState.todayActivities.isEmpty()) {
                item {
                    CreamCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "今天还没有动态，开始一次专注或完成任务打卡吧！",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
            } else {
                items(deskUiState.todayActivities, key = { it.id }) { activity ->
                    DeskActivityCard(
                        activity = activity,
                        currentUserId = currentUserId,
                        onToggleReaction = { emoji -> onToggleReaction(activity, emoji) }
                    )
                }
            }
        }
    }

    if (showJoinDialog) {
        AlertDialog(
            onDismissRequest = {
                showJoinDialog = false
                onClearPendingInviteCode()
            },
            containerColor = CreamBackground,
            title = { Text("加入好友的 Desk", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "粘贴 6 位邀请码或邀请链接（一个 Desk 最多 2 人）",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    OutlinedTextField(
                        value = joinInput,
                        onValueChange = { joinInput = it },
                        label = { Text("邀请码 / 链接") },
                        placeholder = { Text("例如 WT7K9P") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("desk_join_dialog_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val code = joinInput.trim()
                        showJoinDialog = false
                        onJoinDesk(code)
                    },
                    enabled = joinInput.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure),
                    modifier = Modifier.testTag("desk_join_dialog_confirm")
                ) {
                    Text("加入 Desk")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showJoinDialog = false
                        onClearPendingInviteCode()
                    }
                ) {
                    Text("取消", color = InkSecondary)
                }
            }
        )
    }

    if (showUnpairDialog) {
        AlertDialog(
            onDismissRequest = { showUnpairDialog = false },
            containerColor = CreamBackground,
            title = { Text("解除双人 Desk 关系？") },
            text = {
                Text("解除后双方将立即无法再看到彼此的 Desk 状态与动态，你的个人任务与历史专注记录仍完整保留。")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnpairDialog = false
                        onUnpairDesk()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure),
                    modifier = Modifier.testTag("desk_unpair_confirm_button")
                ) {
                    Text("确认解除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnpairDialog = false }) {
                    Text("取消", color = InkSecondary)
                }
            }
        )
    }
}

@Composable
private fun DeskMemberStatusCard(
    member: DeskMember,
    isSelf: Boolean,
    onPoke: (() -> Unit)?
) {
    val goal = member.dailyGoalMinutes.toInt().coerceAtLeast(10)
    val todayMins = member.todayMinutes.toInt().coerceAtLeast(0)
    val progress = (todayMins.toFloat() / goal).coerceIn(0f, 1f)
    val status = member.statusEnum

    val (badgeBg, badgeFg) = when (status) {
        StudyStatus.FOCUSING -> TomatoSoft to TomatoRed
        StudyStatus.BREAK -> SageSoft to SageGreen
        StudyStatus.GOAL_REACHED -> SageSoft to SageGreen
        StudyStatus.IDLE -> CreamSurface to InkSecondary
    }

    CreamCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (isSelf) "desk_member_self_card" else "desk_member_partner_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AvatarBadge(presetId = member.avatarPreset, size = 50.dp)

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isSelf) "${member.displayName}（我）" else member.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = status.labelZh,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = member.currentActivityLabel.ifBlank { "暂未开始学习" },
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isSelf && onPoke != null) {
                Surface(
                    onClick = onPoke,
                    shape = RoundedCornerShape(14.dp),
                    color = TomatoSoft,
                    modifier = Modifier.testTag("desk_poke_partner_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TouchApp,
                            contentDescription = "轻轻戳一下伙伴",
                            tint = TomatoRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "戳一下",
                            style = MaterialTheme.typography.labelMedium,
                            color = TomatoRed,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "今日 ${todayMins} / ${goal} 分钟",
                style = MaterialTheme.typography.labelMedium,
                color = InkPrimary
            )
            Text(
                text = "连续 ${member.streakDays} 天",
                style = MaterialTheme.typography.labelSmall,
                color = InkSecondary
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            color = if (progress >= 1f) SageGreen else TomatoRed,
            trackColor = CreamSurface,
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeskActivityCard(
    activity: DeskActivity,
    currentUserId: String,
    onToggleReaction: (String) -> Unit
) {
    CreamCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("desk_activity_${activity.id}"),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AvatarBadge(presetId = activity.actorAvatarPreset, size = 36.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activity.displayText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ReactionEmojis.forEach { emoji ->
                        val count = activity.reactions.count { it.endsWith(":$emoji") }
                        val mine = "$currentUserId:$emoji" in activity.reactions
                        Surface(
                            onClick = { onToggleReaction(emoji) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (mine) TomatoSoft else CreamSurface,
                            border = BorderStroke(1.dp, if (mine) TomatoRed else HairlineBorder),
                            modifier = Modifier.testTag("reaction_${activity.id}_$emoji")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(text = emoji, style = MaterialTheme.typography.labelMedium)
                                if (count > 0) {
                                    Text(
                                        text = count.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (mine) TomatoRed else InkSecondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText("Work Together Invite", text))
}

private fun shareInvite(context: Context, code: String, link: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "来 Work Together 和我同桌学习吧！邀请码：$code\n邀请链接：$link")
    }
    context.startActivity(Intent.createChooser(intent, "分享 Desk 邀请"))
}

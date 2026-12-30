package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.logic.FocusDisplaySnapshot
import com.example.domain.logic.FocusTimerConfig
import com.example.domain.logic.FocusTimerState
import com.example.domain.logic.PrivacySanitizer
import com.example.domain.logic.TimerPhase
import com.example.domain.model.DefaultSubjects
import com.example.domain.model.FocusMode
import com.example.domain.model.PrivacyLevel
import com.example.domain.model.StudyStatus
import com.example.domain.model.StudyTask
import com.example.domain.model.UserProfile
import com.example.ui.components.CircularTopActionButton
import com.example.ui.components.CreamCard
import com.example.ui.theme.CreamBackground
import com.example.ui.theme.CreamSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SageGreen
import com.example.ui.theme.SageSoft
import com.example.ui.theme.TomatoRed
import com.example.ui.theme.TomatoSoft
import com.example.ui.theme.WhitePure

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(
    profile: UserProfile?,
    todayTasks: List<StudyTask>,
    timerState: FocusTimerState,
    snapshot: FocusDisplaySnapshot,
    onUpdateConfig: (FocusTimerConfig) -> Unit,
    onSelectTaskOrSubject: (taskId: String?, taskTitle: String?, subject: String) -> Unit,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onEnterBreak: () -> Unit,
    onSkipBreak: () -> Unit,
    onComplete: () -> Unit,
    onAbandon: () -> Unit
) {
    var showTaskPicker by remember { mutableStateOf(false) }
    var showAbandonConfirm by remember { mutableStateOf(false) }

    val privacy = profile?.privacyEnum ?: PrivacyLevel.SUBJECT_ONLY
    val subjects = profile?.subjects?.takeIf { it.isNotEmpty() } ?: DefaultSubjects
    val partnerPreview = PrivacySanitizer.sanitizePresenceLabel(
        privacyLevel = privacy,
        status = StudyStatus.FOCUSING,
        taskTitle = timerState.linkedTaskTitle,
        subject = timerState.linkedSubject
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag("focus_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Clean Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "专注",
                style = MaterialTheme.typography.headlineLarge,
                color = InkPrimary
            )
            CircularTopActionButton(
                icon = Icons.Default.Tune,
                contentDescription = "选择任务或科目",
                onClick = { showTaskPicker = true },
                testTag = "focus_select_task_button"
            )
        }

        // 2. Mode Segmented Pill (Pomodoro / Stopwatch)
        Surface(
            shape = RoundedCornerShape(18.dp),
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
                FocusMode.entries.forEach { mode ->
                    val selected = timerState.config.mode == mode
                    Surface(
                        onClick = {
                            if (!timerState.isActive) {
                                onUpdateConfig(timerState.config.copy(mode = mode))
                            }
                        },
                        enabled = !timerState.isActive,
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) WhitePure else CreamSurface,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("focus_mode_${mode.name.lowercase()}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = mode.labelZh,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) TomatoRed else InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 3. Linked Task & Partner Privacy Pill
        Surface(
            onClick = { showTaskPicker = true },
            shape = RoundedCornerShape(18.dp),
            color = WhitePure,
            border = BorderStroke(1.dp, HairlineBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("focus_linked_task_pill")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = timerState.linkedTaskTitle?.let { "${timerState.linkedSubject} · $it" }
                            ?: "自由专注 · ${timerState.linkedSubject}",
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = InkMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "伙伴可见：$partnerPreview",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = "切换",
                    style = MaterialTheme.typography.labelMedium,
                    color = TomatoRed
                )
            }
        }

        // 4. Hero Circular Focus Dial
        CreamCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 28.dp,
            contentPadding = PaddingValues(vertical = 24.dp, horizontal = 18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val ringColor = if (timerState.isBreak) SageGreen else TomatoRed
                val phaseBadgeText = when (snapshot.phase) {
                    TimerPhase.IDLE -> if (timerState.config.mode == FocusMode.POMODORO) {
                        "番茄 · 共 ${timerState.config.totalRounds} 轮"
                    } else {
                        timerState.config.stopwatchTargetMinutes?.let { "正向目标 ${it} 分钟" } ?: "正向自由计时"
                    }
                    TimerPhase.FOCUSING -> if (timerState.config.mode == FocusMode.POMODORO) {
                        "专注中 · 第 ${timerState.currentRound}/${timerState.config.totalRounds} 轮"
                    } else {
                        "正向专注中"
                    }
                    TimerPhase.PAUSED_FOCUS -> "已暂停 · 专注"
                    TimerPhase.BREAK -> "休息中 · 第 ${timerState.currentRound} 轮结束"
                    TimerPhase.PAUSED_BREAK -> "已暂停 · 休息"
                    TimerPhase.FINISHED -> "专注完成"
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (timerState.isBreak) SageSoft else TomatoSoft
                ) {
                    Text(
                        text = phaseBadgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = ringColor,
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .testTag("focus_phase_badge")
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Box(
                    modifier = Modifier.size(230.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 14.dp.toPx()
                        drawArc(
                            color = CreamSurface,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = ringColor,
                            startAngle = -90f,
                            sweepAngle = 360f * snapshot.progressFraction.coerceIn(0f, 1f),
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = snapshot.primaryClockText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 44.sp,
                                lineHeight = 52.sp
                            ),
                            color = InkPrimary,
                            modifier = Modifier.testTag("focus_clock_text")
                        )
                        if (timerState.isActive) {
                            Spacer(modifier = Modifier.height(4.dp))
                            val focusedMins = (snapshot.totalFocusElapsedMs / 60_000L).toInt()
                            Text(
                                text = "累计专注 ${focusedMins} 分钟",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Primary & Secondary Action Controls
                if (!timerState.isActive) {
                    Button(
                        onClick = onStart,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("focus_start_button")
                    ) {
                        Icon(imageVector = Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("开始专注", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (timerState.isBreak) {
                            Button(
                                onClick = onSkipBreak,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SageGreen, contentColor = WhitePure),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("focus_skip_break_button")
                            ) {
                                Icon(imageVector = Icons.Default.SkipNext, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("跳过休息", maxLines = 1)
                            }
                        }

                        Button(
                            onClick = if (timerState.isPaused) onResume else onPause,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag(if (timerState.isPaused) "focus_resume_button" else "focus_pause_button")
                        ) {
                            Icon(
                                imageVector = if (timerState.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (timerState.isPaused) "继续" else "暂停", maxLines = 1)
                        }

                        if (!timerState.isBreak && timerState.config.mode == FocusMode.POMODORO) {
                            OutlinedButton(
                                onClick = onEnterBreak,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("focus_break_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Coffee,
                                    contentDescription = null,
                                    tint = SageGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("休息", color = InkPrimary, maxLines = 1)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onComplete,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SageGreen),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("focus_complete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = SageGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("完成记录", color = SageGreen, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { showAbandonConfirm = true },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("focus_abandon_button")
                        ) {
                            Text("放弃本次", color = InkSecondary, maxLines = 1)
                        }
                    }
                }
            }
        }

        // 5. Parameter Config Card (Visible when Idle)
        if (!timerState.isActive) {
            CreamCard(modifier = Modifier.fillMaxWidth()) {
                if (timerState.config.mode == FocusMode.POMODORO) {
                    Text(
                        text = "番茄参数设置",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    ConfigChipGroup(
                        title = "轮数",
                        options = listOf(1, 2, 4, 6),
                        selected = timerState.config.totalRounds,
                        formatter = { "${it} 轮" },
                        onSelect = { onUpdateConfig(timerState.config.copy(totalRounds = it)) }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ConfigChipGroup(
                        title = "单轮专注",
                        options = listOf(15, 25, 45, 50),
                        selected = timerState.config.focusMinutesPerRound,
                        formatter = { "${it} 分" },
                        onSelect = { onUpdateConfig(timerState.config.copy(focusMinutesPerRound = it)) }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ConfigChipGroup(
                        title = "休息时长",
                        options = listOf(5, 10, 15),
                        selected = timerState.config.breakMinutes,
                        formatter = { "${it} 分" },
                        onSelect = { onUpdateConfig(timerState.config.copy(breakMinutes = it)) }
                    )
                } else {
                    Text(
                        text = "正向目标时长（可选）",
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val targetOptions: List<Int?> = listOf(null, 30, 45, 60, 90)
                        targetOptions.forEach { target ->
                            val isSelected = timerState.config.stopwatchTargetMinutes == target
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    onUpdateConfig(timerState.config.copy(stopwatchTargetMinutes = target))
                                },
                                label = { Text(target?.let { "${it} 分钟" } ?: "不设上限", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TomatoSoft,
                                    selectedLabelColor = TomatoRed
                                )
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showTaskPicker) {
        AlertDialog(
            onDismissRequest = { showTaskPicker = false },
            containerColor = CreamBackground,
            title = { Text("选择专注科目或任务", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("按科目自由专注", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        subjects.forEach { subj ->
                            FilterChip(
                                selected = timerState.linkedTaskId == null && timerState.linkedSubject == subj,
                                onClick = {
                                    onSelectTaskOrSubject(null, null, subj)
                                    showTaskPicker = false
                                },
                                label = { Text(subj) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TomatoSoft,
                                    selectedLabelColor = TomatoRed
                                )
                            )
                        }
                    }
                    if (todayTasks.isNotEmpty()) {
                        Text("关联今日任务", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                        todayTasks.filter { !it.completed }.take(6).forEach { task ->
                            Surface(
                                onClick = {
                                    onSelectTaskOrSubject(task.id, task.title, task.subject)
                                    showTaskPicker = false
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (timerState.linkedTaskId == task.id) TomatoSoft else WhitePure,
                                border = BorderStroke(1.dp, HairlineBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${task.subject} · ${task.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTaskPicker = false }) {
                    Text("关闭", color = TomatoRed)
                }
            }
        )
    }

    if (showAbandonConfirm) {
        AlertDialog(
            onDismissRequest = { showAbandonConfirm = false },
            containerColor = CreamBackground,
            title = { Text("确认放弃本次专注？") },
            text = { Text("放弃后本次计时不会计入今日学习时长。") },
            confirmButton = {
                Button(
                    onClick = {
                        showAbandonConfirm = false
                        onAbandon()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure)
                ) {
                    Text("确认放弃")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAbandonConfirm = false }) {
                    Text("继续专注", color = InkSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConfigChipGroup(
    title: String,
    options: List<Int>,
    selected: Int,
    formatter: (Int) -> String,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = InkSecondary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { value ->
                FilterChip(
                    selected = selected == value,
                    onClick = { onSelect(value) },
                    label = { Text(formatter(value), maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TomatoSoft,
                        selectedLabelColor = TomatoRed
                    )
                )
            }
        }
    }
}

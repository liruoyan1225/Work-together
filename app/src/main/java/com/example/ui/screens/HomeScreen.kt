package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.logic.DateKeyUtils
import com.example.domain.logic.StreakCalculator
import com.example.domain.model.DefaultSubjects
import com.example.domain.model.StudyStatus
import com.example.domain.model.StudyTask
import com.example.domain.model.UserProfile
import com.example.ui.HomeSummary
import com.example.ui.components.CircularTopActionButton
import com.example.ui.components.CreamCard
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
import com.example.ui.theme.TomatoRed
import com.example.ui.theme.TomatoSoft
import com.example.ui.theme.WarmAmber
import com.example.ui.theme.WhitePure

@Composable
fun HomeScreen(
    profile: UserProfile?,
    summary: HomeSummary,
    onAddTask: (title: String, subject: String, estimatedMinutes: Int) -> Unit,
    onUpdateTask: (taskId: String, title: String, subject: String, estimatedMinutes: Int) -> Unit,
    onToggleTask: (StudyTask) -> Unit,
    onDeleteTask: (String) -> Unit,
    onStartFocusForTask: (StudyTask) -> Unit,
    onQuickStartFocus: () -> Unit
) {
    var showTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<StudyTask?>(null) }

    val availableSubjects = profile?.subjects?.takeIf { it.isNotEmpty() } ?: DefaultSubjects

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CreamBackground)
            .testTag("home_screen"),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Clean Top Bar: No text clutter, right-side circular icon buttons
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "今日学习",
                        style = MaterialTheme.typography.headlineLarge,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = summary.todayDateKey,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CircularTopActionButton(
                        icon = Icons.Default.Timer,
                        contentDescription = "进入专注计时",
                        onClick = onQuickStartFocus,
                        testTag = "home_top_focus_button"
                    )
                    CircularTopActionButton(
                        icon = Icons.Default.Add,
                        contentDescription = "新建今日任务",
                        onClick = {
                            editingTask = null
                            showTaskDialog = true
                        },
                        containerColor = TomatoRed,
                        iconTint = WhitePure,
                        testTag = "home_top_add_task_button"
                    )
                }
            }
        }

        // 2. Week Date Rings (Mon..Sun)
        item {
            CreamCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_week_rings_card"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    summary.weekRings.forEach { day ->
                        WeekDayRingItem(day = day, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // 3. Today's Progress + Study Status + Start Focus CTA
        item {
            TodayProgressCard(
                summary = summary,
                onStartFocus = onQuickStartFocus
            )
        }

        // 4. Three Stat Cards (Equal width, never overflows narrow screens)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_stat_cards_row"),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CompactStatCard(
                    label = "今日专注",
                    value = DateKeyUtils.formatMinutesCompact(summary.todayMinutes),
                    accentColor = TomatoRed,
                    badgeBg = TomatoSoft,
                    modifier = Modifier.weight(1f)
                )
                CompactStatCard(
                    label = "连续打卡",
                    value = "${summary.streakDays}天",
                    accentColor = WarmAmber,
                    badgeBg = AmberSoft,
                    modifier = Modifier.weight(1f)
                )
                CompactStatCard(
                    label = "今日完成",
                    value = "${summary.completedTodayTaskCount}/${summary.todayTasks.size}",
                    accentColor = SageGreen,
                    badgeBg = SageSoft,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 5. Today's Tasks Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "今日任务",
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary
                )
                TextButton(
                    onClick = {
                        editingTask = null
                        showTaskDialog = true
                    },
                    modifier = Modifier.testTag("home_add_task_text_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = TomatoRed
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("添加任务", color = TomatoRed)
                }
            }
        }

        if (summary.todayTasks.isEmpty()) {
            item {
                CreamCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_empty_tasks_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "今天还没有学习任务",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "添加 1-3 个清晰的小目标，完成打卡或直接开启番茄专注",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                editingTask = null
                                showTaskDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure),
                            modifier = Modifier.testTag("home_empty_add_task_button")
                        ) {
                            Text("添加今日任务", maxLines = 1)
                        }
                    }
                }
            }
        } else {
            items(summary.todayTasks, key = { it.id }) { task ->
                TaskRowCard(
                    task = task,
                    onToggle = { onToggleTask(task) },
                    onStartFocus = { onStartFocusForTask(task) },
                    onEdit = {
                        editingTask = task
                        showTaskDialog = true
                    },
                    onDelete = { onDeleteTask(task.id) }
                )
            }
        }
    }

    if (showTaskDialog) {
        TaskEditorDialog(
            initialTask = editingTask,
            subjects = availableSubjects,
            onDismiss = { showTaskDialog = false },
            onSave = { title, subject, minutes ->
                val current = editingTask
                if (current == null) {
                    onAddTask(title, subject, minutes)
                } else {
                    onUpdateTask(current.id, title, subject, minutes)
                }
                showTaskDialog = false
            }
        )
    }
}

@Composable
private fun WeekDayRingItem(
    day: StreakCalculator.DayRingSummary,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = day.shortWeekdayZh,
            style = MaterialTheme.typography.labelSmall,
            color = if (day.isToday) TomatoRed else InkMuted,
            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium
        )
        Box(
            modifier = Modifier.size(38.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 3.5.dp.toPx()
                drawArc(
                    color = CreamSurface,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                if (day.progressFraction > 0f) {
                    val arcColor = if (day.progressFraction >= 1f) SageGreen else TomatoRed
                    drawArc(
                        color = arcColor,
                        startAngle = -90f,
                        sweepAngle = 360f * day.progressFraction.coerceIn(0.08f, 1f),
                        useCenter = false,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }
            if (day.isToday) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(TomatoSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = day.dayOfMonth.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = TomatoRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Text(
                    text = day.dayOfMonth.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (day.checkedIn) InkPrimary else InkSecondary
                )
            }
        }
    }
}

@Composable
private fun TodayProgressCard(
    summary: HomeSummary,
    onStartFocus: () -> Unit
) {
    val (statusBg, statusFg) = when (summary.currentStatus) {
        StudyStatus.FOCUSING -> TomatoSoft to TomatoRed
        StudyStatus.BREAK -> SageSoft to SageGreen
        StudyStatus.GOAL_REACHED -> SageSoft to SageGreen
        StudyStatus.IDLE -> CreamSurface to InkSecondary
    }
    val percent = (summary.progressFraction * 100).toInt().coerceIn(0, 100)

    CreamCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_today_progress_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "今日进度",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${summary.todayMinutes}",
                        style = MaterialTheme.typography.headlineLarge.copy(fontFamily = MonoFontFamily),
                        color = InkPrimary
                    )
                    Text(
                        text = " / ${summary.dailyGoalMinutes} 分钟",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }

            Surface(
                color = statusBg,
                shape = RoundedCornerShape(999.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusFg)
                    )
                    Text(
                        text = summary.currentStatus.labelZh,
                        style = MaterialTheme.typography.labelMedium,
                        color = statusFg,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        LinearProgressIndicator(
            progress = { summary.progressFraction },
            color = if (summary.progressFraction >= 1f) SageGreen else TomatoRed,
            trackColor = CreamSurface,
            strokeCap = StrokeCap.Round,
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(999.dp))
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (percent >= 100) "今日目标已达成 🎉" else "已完成 $percent%，保持专注节奏",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = onStartFocus,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier.testTag("home_start_focus_button")
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (summary.currentStatus == StudyStatus.FOCUSING) "查看专注" else "开始专注",
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CompactStatCard(
    label: String,
    value: String,
    accentColor: Color,
    badgeBg: Color,
    modifier: Modifier = Modifier
) {
    CreamCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.LocalFireDepartment,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(15.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
            color = InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = InkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TaskRowCard(
    task: StudyTask,
    onToggle: () -> Unit,
    onStartFocus: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    CreamCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}"),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 48dp accessible checkbox target
            IconButton(
                onClick = onToggle,
                modifier = Modifier.testTag("task_toggle_${task.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (task.completed) SageGreen else Color.Transparent)
                        .clickable(onClick = onToggle),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (task.completed) SageGreen else Color.Transparent,
                        border = BorderStroke(2.dp, if (task.completed) SageGreen else HairlineBorder),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (task.completed) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "已完成",
                                    tint = WhitePure,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (task.completed) InkMuted else InkPrimary,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TomatoSoft
                    ) {
                        Text(
                            text = task.subject,
                            style = MaterialTheme.typography.labelSmall,
                            color = TomatoRed,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "${task.estimatedMinutesInt} 分钟",
                        style = MaterialTheme.typography.labelSmall,
                        color = InkSecondary
                    )
                }
            }

            if (!task.completed) {
                IconButton(
                    onClick = onStartFocus,
                    modifier = Modifier.testTag("task_focus_${task.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(TomatoSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "开始专注此任务",
                            tint = TomatoRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("task_edit_${task.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "编辑任务",
                    tint = InkSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("task_delete_${task.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "删除任务",
                    tint = InkMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskEditorDialog(
    initialTask: StudyTask?,
    subjects: List<String>,
    onDismiss: () -> Unit,
    onSave: (title: String, subject: String, estimatedMinutes: Int) -> Unit
) {
    var title by remember(initialTask) { mutableStateOf(initialTask?.title.orEmpty()) }
    var selectedSubject by remember(initialTask) {
        mutableStateOf(initialTask?.subject ?: subjects.firstOrNull() ?: "英语")
    }
    var estimatedMinutes by remember(initialTask) {
        mutableIntStateOf(initialTask?.estimatedMinutesInt ?: 25)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CreamBackground,
        title = {
            Text(
                text = if (initialTask == null) "新建今日任务" else "编辑任务",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it },
                    label = { Text("任务标题") },
                    placeholder = { Text("例如：精读英语真题阅读 2 篇") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_dialog_title_input")
                )

                Text(
                    text = "所属科目",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    subjects.forEach { subj ->
                        FilterChip(
                            selected = selectedSubject == subj,
                            onClick = { selectedSubject = subj },
                            label = { Text(subj, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TomatoSoft,
                                selectedLabelColor = TomatoRed
                            )
                        )
                    }
                }

                Text(
                    text = "预计时长：${estimatedMinutes} 分钟",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(15, 25, 45, 60, 90).forEach { mins ->
                        FilterChip(
                            selected = estimatedMinutes == mins,
                            onClick = { estimatedMinutes = mins },
                            label = { Text("${mins}m") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TomatoSoft,
                                selectedLabelColor = TomatoRed
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title.trim(), selectedSubject, estimatedMinutes) },
                enabled = title.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = TomatoRed, contentColor = WhitePure),
                modifier = Modifier.testTag("task_dialog_save_button")
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = InkSecondary)
            }
        }
    )
}

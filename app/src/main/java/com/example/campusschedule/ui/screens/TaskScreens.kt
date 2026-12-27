package com.example.campusschedule.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campusschedule.domain.countdownLabel
import com.example.campusschedule.domain.dayLabel
import com.example.campusschedule.domain.formatDeadline
import com.example.campusschedule.domain.isUrgent
import com.example.campusschedule.domain.taskKindLabel
import com.example.campusschedule.model.CampusTaskItem
import com.example.campusschedule.model.TaskKind
import com.example.campusschedule.model.createEmptyTask
import com.example.campusschedule.ui.AppViewModel
import com.example.campusschedule.ui.components.ConfirmDialog
import com.example.campusschedule.ui.components.EmptyStateCard
import com.example.campusschedule.ui.components.DockSpacer
import com.example.campusschedule.ui.components.PressSpec
import com.example.campusschedule.ui.components.OriginFab
import com.example.campusschedule.ui.components.OriginHeader
import com.example.campusschedule.ui.components.OriginPrimaryButton
import com.example.campusschedule.ui.components.OriginTextField
import com.example.campusschedule.ui.components.SectionCard
import com.example.campusschedule.ui.components.SegmentedControl
import com.example.campusschedule.ui.components.SoftTag
import com.example.campusschedule.ui.components.StepperRow
import com.example.campusschedule.ui.components.pressScale
import com.example.campusschedule.ui.components.rememberInteraction
import com.example.campusschedule.ui.theme.Origin
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

@Composable
fun TaskCenterScreen(
    vm: AppViewModel,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit
) {
    val tasks by vm.tasks.collectAsState()
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf(0) } // 0 全部 1 作业 2 考试
    val nowMs = System.currentTimeMillis()

    val filtered = tasks.filter { task ->
        when (filter) {
            1 -> task.taskKind == TaskKind.HOMEWORK
            2 -> task.taskKind == TaskKind.EXAM
            else -> true
        }
    }
    val pending = filtered.filter { !it.isDone }.sortedBy { it.dueAtMs }
    val done = filtered.filter { it.isDone }.sortedByDescending { it.dueAtMs }
    val pendingTotal = tasks.count { !it.isDone }

    Scaffold(
        containerColor = Origin.Bg,
        topBar = {
            OriginHeader(
                title = "事项",
                subtitle = "作业与考试 · $pendingTotal 项待完成"
            )
        },
        bottomBar = { DockSpacer() },
        floatingActionButton = { OriginFab(onAdd) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            SegmentedControl(
                options = listOf("全部", "作业", "考试"),
                selectedIndex = filter,
                onSelect = { filter = it },
                modifier = Modifier.padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 8.dp)
            )

            if (tasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = Icons.AutoMirrored.Filled.List,
                        title = "暂无作业或考试",
                        description = "点右下角＋添加，设置截止时间后会显示倒计时，勾选后移入已完成。"
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "header_pending") {
                        Text(
                            "未完成（${pending.size}）",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Origin.Sub,
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                        )
                    }
                    if (pending.isEmpty()) {
                        item(key = "empty_pending") {
                            Text(
                                "没有未完成的事项",
                                fontSize = 13.sp,
                                color = Origin.Faint,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                    items(pending, key = { it.taskId }) { task ->
                        TaskCard(
                            task = task,
                            nowMs = nowMs,
                            onToggle = { scope.launch { vm.toggleTaskDone(task) } },
                            onClick = { onEdit(task.taskId) }
                        )
                    }
                    if (done.isNotEmpty()) {
                        item(key = "header_done") {
                            Text(
                                "已完成（${done.size}）",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Origin.Sub,
                                letterSpacing = 0.5.sp,
                                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
                            )
                        }
                        items(done, key = { it.taskId }) { task ->
                            TaskCard(
                                task = task,
                                nowMs = nowMs,
                                onToggle = { scope.launch { vm.toggleTaskDone(task) } },
                                onClick = { onEdit(task.taskId) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundCheckbox(checked: Boolean, onToggle: () -> Unit) {
    val interaction = rememberInteraction()
    Surface(
        onClick = onToggle,
        interactionSource = interaction,
        shape = CircleShape,
        color = if (checked) Origin.Blue else Color.White,
        border = BorderStroke(1.5.dp, if (checked) Origin.Blue else Color(0xFFC9D3E3)),
        modifier = Modifier.size(24.dp).pressScale(interaction, PressSpec.CHIP)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (checked) {
                Icon(
                    Icons.Default.Check,
                    contentDescription = "已完成",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun TaskCard(
    task: CampusTaskItem,
    nowMs: Long,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    val urgent = isUrgent(task, nowMs)
    val done = task.isDone
    val overdue = !done && task.dueAtMs < nowMs
    val interaction = rememberInteraction()
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(22.dp),
        color = Color.White,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, Origin.Line.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, PressSpec.CARD)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundCheckbox(checked = done, onToggle = onToggle)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SoftTag(
                        text = taskKindLabel(task.taskKind),
                        container = if (task.taskKind == TaskKind.EXAM) Origin.BlueSoft else Origin.Track,
                        content = if (task.taskKind == TaskKind.EXAM) Origin.Blue else Origin.Sub
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = task.taskTitle,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (done) Origin.Faint else Origin.Ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                val coursePart = if (task.relatedCourseName.isNotBlank()) "${task.relatedCourseName} · " else ""
                Text(
                    text = "${coursePart}截止 ${formatDeadline(task.dueAtMs)}",
                    fontSize = 12.sp,
                    color = Origin.Sub
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = countdownLabel(task, nowMs),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = when {
                    done -> Origin.Faint
                    urgent -> Origin.Danger
                    overdue -> Origin.Faint
                    else -> Origin.Blue
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditScreen(
    vm: AppViewModel,
    taskId: String,
    onBack: () -> Unit
) {
    val isNew = taskId == "new" || taskId.isBlank()
    val courses by vm.courses.collectAsState()
    val scope = rememberCoroutineScope()

    var task by remember { mutableStateOf<CampusTaskItem?>(null) }
    var initialized by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var courseMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(taskId) {
        initialized = false
        loadFailed = false
        if (isNew) {
            task = createEmptyTask(System.currentTimeMillis())
        } else {
            val loaded = vm.loadTask(taskId)
            if (loaded == null) loadFailed = true else task = loaded
        }
        initialized = true
    }

    Scaffold(
        containerColor = Origin.Bg,
        topBar = {
            OriginHeader(
                title = if (isNew) "新增事项" else "编辑事项",
                subtitle = if (isNew) "设置截止时间后会显示倒计时" else "可修改标题、关联课程与截止时间",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        val current = task
        if (!initialized) {
            Box(
                modifier = Modifier.padding(innerPadding).fillMaxSize(),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator(color = Origin.Blue) }
        } else if (loadFailed || current == null) {
            Column(
                modifier = Modifier.padding(innerPadding).fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("事项不存在或已被删除", fontSize = 15.sp, color = Origin.Sub)
                Spacer(modifier = Modifier.height(16.dp))
                OriginPrimaryButton(text = "返回", onClick = onBack, modifier = Modifier.width(160.dp))
            }
        } else {
            val zone = ZoneId.systemDefault()
            val dueZdt = Instant.ofEpochMilli(current.dueAtMs).atZone(zone)

            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 截止时间蓝色主卡片
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(Origin.Blue, Color(0xFF72A3FF))))
                        .padding(18.dp)
                ) {
                    Column {
                        Text("截止时间", fontSize = 12.sp, color = Color.White.copy(alpha = 0.82f))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatDeadline(current.dueAtMs),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = countdownLabel(current, System.currentTimeMillis()),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            val dateInteraction = rememberInteraction()
                            Surface(
                                onClick = { showDatePicker = true },
                                interactionSource = dateInteraction,
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.22f),
                                modifier = Modifier.pressScale(dateInteraction, PressSpec.CHIP)
                            ) {
                                Text(
                                    "选择日期",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            val timeInteraction = rememberInteraction()
                            Surface(
                                onClick = { showTimePicker = true },
                                interactionSource = timeInteraction,
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.22f),
                                modifier = Modifier.pressScale(timeInteraction, PressSpec.CHIP)
                            ) {
                                Text(
                                    "选择时间",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                SectionCard(title = "微调时间") {
                    StepperRow(
                        label = "小时",
                        valueText = "${dueZdt.hour} 时",
                        onDecrease = {
                            val hour = (dueZdt.hour - 1 + 24) % 24
                            val newMs = dueZdt.toLocalDate().atTime(hour, dueZdt.minute, 0)
                                .atZone(zone).toInstant().toEpochMilli()
                            task = current.copy(dueAtMs = newMs)
                        },
                        onIncrease = {
                            val hour = (dueZdt.hour + 1) % 24
                            val newMs = dueZdt.toLocalDate().atTime(hour, dueZdt.minute, 0)
                                .atZone(zone).toInstant().toEpochMilli()
                            task = current.copy(dueAtMs = newMs)
                        }
                    )
                    StepperRow(
                        label = "分钟（5 分钟步进）",
                        valueText = "${dueZdt.minute} 分",
                        onDecrease = {
                            val minute = ((dueZdt.minute / 5) * 5 - 5 + 60) % 60
                            val newMs = dueZdt.toLocalDate().atTime(dueZdt.hour, minute, 0)
                                .atZone(zone).toInstant().toEpochMilli()
                            task = current.copy(dueAtMs = newMs)
                        },
                        onIncrease = {
                            val minute = ((dueZdt.minute / 5) * 5 + 5) % 60
                            val newMs = dueZdt.toLocalDate().atTime(dueZdt.hour, minute, 0)
                                .atZone(zone).toInstant().toEpochMilli()
                            task = current.copy(dueAtMs = newMs)
                        }
                    )
                }

                SectionCard(title = "事项") {
                    OriginTextField(
                        value = current.taskTitle,
                        onValueChange = { task = current.copy(taskTitle = it) },
                        label = "标题 *"
                    )
                    Text("类型", fontSize = 12.sp, color = Origin.Sub)
                    SegmentedControl(
                        options = listOf("作业", "考试"),
                        selectedIndex = if (current.taskKind == TaskKind.EXAM) 1 else 0,
                        onSelect = { index ->
                            task = current.copy(
                                taskKind = if (index == 1) TaskKind.EXAM else TaskKind.HOMEWORK
                            )
                        }
                    )
                    Box {
                        val courseMenuInteraction = rememberInteraction()
                        Surface(
                            onClick = { courseMenuExpanded = true },
                            interactionSource = courseMenuInteraction,
                            shape = RoundedCornerShape(16.dp),
                            color = Origin.Field,
                            border = BorderStroke(1.dp, Origin.Line),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .pressScale(courseMenuInteraction, PressSpec.CARD)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("关联课程", fontSize = 12.sp, color = Origin.Sub)
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = current.relatedCourseName.ifBlank { "不关联" },
                                    modifier = Modifier.weight(1f),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (current.relatedCourseName.isBlank()) Origin.Faint else Origin.Ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = Origin.Sub)
                            }
                        }
                        DropdownMenu(
                            expanded = courseMenuExpanded,
                            onDismissRequest = { courseMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("不关联", color = Origin.Ink) },
                                onClick = {
                                    task = current.copy(relatedCourseId = "", relatedCourseName = "")
                                    courseMenuExpanded = false
                                }
                            )
                            for (course in courses) {
                                DropdownMenuItem(
                                    text = { Text("${course.courseName}（${dayLabel(course.dayOfWeek)}）", color = Origin.Ink) },
                                    onClick = {
                                        task = current.copy(
                                            relatedCourseId = course.courseId,
                                            relatedCourseName = course.courseName
                                        )
                                        courseMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                SectionCard(title = "备注") {
                    OriginTextField(
                        value = current.remarkText,
                        onValueChange = { task = current.copy(remarkText = it) },
                        label = "备注",
                        singleLine = false,
                        minLines = 2
                    )
                }

                if (errorMsg.isNotEmpty()) {
                    Text(
                        text = errorMsg,
                        color = Origin.Danger,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                OriginPrimaryButton(
                    text = if (saving) "保存中…" else "保存事项",
                    enabled = !saving,
                    onClick = {
                        if (saving) return@OriginPrimaryButton
                        saving = true
                        errorMsg = ""
                        scope.launch {
                            val err = vm.saveTask(task ?: current)
                            saving = false
                            if (err != null) errorMsg = err else onBack()
                        }
                    }
                )

                if (!isNew) {
                    TextButton(
                        onClick = { showDelete = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("删除事项", color = Origin.Danger, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            if (showDatePicker) {
                val dateState = rememberDatePickerState(
                    initialSelectedDateMillis = dueZdt.toLocalDate()
                        .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                )
                DatePickerDialog(
                    onDismissRequest = { showDatePicker = false },
                    colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = Color.White),
                    confirmButton = {
                        TextButton(onClick = {
                            val picked = dateState.selectedDateMillis
                            if (picked != null) {
                                val pickedDate = Instant.ofEpochMilli(picked)
                                    .atZone(ZoneOffset.UTC).toLocalDate()
                                val newMs = LocalDateTime.of(
                                    pickedDate,
                                    dueZdt.toLocalTime()
                                ).atZone(zone).toInstant().toEpochMilli()
                                task = current.copy(dueAtMs = newMs)
                            }
                            showDatePicker = false
                        }) { Text("确定", color = Origin.Blue, fontWeight = FontWeight.SemiBold) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDatePicker = false }) { Text("取消", color = Origin.Sub) }
                    }
                ) {
                    DatePicker(
                        state = dateState,
                        colors = androidx.compose.material3.DatePickerDefaults.colors(
                            containerColor = Color.White,
                            selectedDayContainerColor = Origin.Blue,
                            todayContentColor = Origin.Blue,
                            todayDateBorderColor = Origin.Blue
                        )
                    )
                }
            }

            if (showTimePicker) {
                val timeState = rememberTimePickerState(
                    initialHour = dueZdt.hour,
                    initialMinute = dueZdt.minute,
                    is24Hour = true
                )
                TimePickerDialog(
                    onDismiss = { showTimePicker = false },
                    onConfirm = {
                        val newMs = dueZdt.toLocalDate()
                            .atTime(timeState.hour, timeState.minute, 0)
                            .atZone(zone).toInstant().toEpochMilli()
                        task = current.copy(dueAtMs = newMs)
                        showTimePicker = false
                    }
                ) {
                    TimePicker(state = timeState)
                }
            }

            if (showDelete) {
                ConfirmDialog(
                    title = "删除事项",
                    message = "确定删除「${current.taskTitle}」吗？删除后不可恢复。",
                    confirmText = "删除",
                    danger = true,
                    onDismiss = { showDelete = false },
                    onConfirm = {
                        scope.launch {
                            vm.deleteTask(taskId)
                            onBack()
                        }
                    }
                )
            }
        }
    }
}

/** 时间选择弹窗：M3 没有把 TimePicker 包成 Dialog，这里自己包一层 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = Color.White,
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("确定", color = Origin.Blue, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消", color = Origin.Sub) }
        },
        text = { content() }
    )
}

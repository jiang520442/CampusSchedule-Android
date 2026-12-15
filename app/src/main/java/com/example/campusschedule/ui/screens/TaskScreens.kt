package com.example.campusschedule.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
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
import com.example.campusschedule.ui.components.SectionCard
import com.example.campusschedule.ui.components.StepperRow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskCenterScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("作业与考试") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = "添加事项")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = filter == 0, onClick = { filter = 0 }, label = { Text("全部") })
                FilterChip(selected = filter == 1, onClick = { filter = 1 }, label = { Text("作业") })
                FilterChip(selected = filter == 2, onClick = { filter = 2 }, label = { Text("考试") })
            }

            if (tasks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "暂无作业或考试",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "点右下角＋添加，设置截止时间后会显示倒计时，勾选后移入已完成。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "header_pending") {
                        Text(
                            "未完成（${pending.size}）",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (pending.isEmpty()) {
                        item(key = "empty_pending") {
                            Text(
                                "没有未完成的事项",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    items(pending, key = { it.taskId }) { task ->
                        TaskRow(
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
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(done, key = { it.taskId }) { task ->
                            TaskRow(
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
private fun TaskRow(
    task: CampusTaskItem,
    nowMs: Long,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    val urgent = isUrgent(task, nowMs)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = task.isDone, onCheckedChange = { onToggle() })
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (task.taskKind == TaskKind.EXAM) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Text(
                            text = taskKindLabel(task.taskKind),
                            fontSize = 11.sp,
                            color = if (task.taskKind == TaskKind.EXAM) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = task.taskTitle,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp,
                        textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (task.isDone) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                val coursePart = if (task.relatedCourseName.isNotBlank()) "${task.relatedCourseName} · " else ""
                Text(
                    text = "${coursePart}截止 ${formatDeadline(task.dueAtMs)}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = countdownLabel(task, nowMs),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = when {
                    task.isDone -> MaterialTheme.colorScheme.onSurfaceVariant
                    urgent -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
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
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "新增事项" else "编辑事项") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        val current = task
        if (!initialized) {
            Box(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) { CircularProgressIndicator() }
        } else if (loadFailed || current == null) {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("事项不存在或已被删除")
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(onClick = onBack) { Text("返回") }
            }
        } else {
            val zone = ZoneId.systemDefault()
            val dueZdt = Instant.ofEpochMilli(current.dueAtMs).atZone(zone)

            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionCard(title = "事项") {
                    OutlinedTextField(
                        value = current.taskTitle,
                        onValueChange = { task = current.copy(taskTitle = it) },
                        label = { Text("标题 *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = current.taskKind == TaskKind.HOMEWORK,
                            onClick = { task = current.copy(taskKind = TaskKind.HOMEWORK) },
                            label = { Text("作业") }
                        )
                        FilterChip(
                            selected = current.taskKind == TaskKind.EXAM,
                            onClick = { task = current.copy(taskKind = TaskKind.EXAM) },
                            label = { Text("考试") }
                        )
                    }
                    Box {
                        OutlinedButton(
                            onClick = { courseMenuExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "关联课程：${current.relatedCourseName.ifBlank { "不关联" }}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        DropdownMenu(
                            expanded = courseMenuExpanded,
                            onDismissRequest = { courseMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("不关联") },
                                onClick = {
                                    task = current.copy(relatedCourseId = "", relatedCourseName = "")
                                    courseMenuExpanded = false
                                }
                            )
                            for (course in courses) {
                                DropdownMenuItem(
                                    text = { Text("${course.courseName}（${dayLabel(course.dayOfWeek)}）") },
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

                SectionCard(title = "截止时间") {
                    Text(
                        text = "当前：${formatDeadline(current.dueAtMs)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showDatePicker = true }) { Text("选择日期") }
                        OutlinedButton(onClick = { showTimePicker = true }) { Text("选择时间") }
                    }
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

                SectionCard(title = "备注") {
                    OutlinedTextField(
                        value = current.remarkText,
                        onValueChange = { task = current.copy(remarkText = it) },
                        label = { Text("备注") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (errorMsg.isNotEmpty()) {
                    Text(
                        text = errorMsg,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Button(
                    onClick = {
                        if (saving) return@Button
                        saving = true
                        errorMsg = ""
                        scope.launch {
                            val err = vm.saveTask(task ?: current)
                            saving = false
                            if (err != null) errorMsg = err else onBack()
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text(if (saving) "保存中…" else "保存事项") }

                if (!isNew) {
                    TextButton(
                        onClick = { showDelete = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("删除事项", color = MaterialTheme.colorScheme.error)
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
                        }) { Text("确定") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDatePicker = false }) { Text("取消") }
                    }
                ) {
                    DatePicker(state = dateState)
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
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onConfirm) { Text("确定") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        text = { content() }
    )
}

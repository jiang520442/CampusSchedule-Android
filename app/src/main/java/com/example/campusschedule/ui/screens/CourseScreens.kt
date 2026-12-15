package com.example.campusschedule.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campusschedule.domain.AppConstants
import com.example.campusschedule.domain.courseTimeRangeText
import com.example.campusschedule.domain.dayLabel
import com.example.campusschedule.domain.periodRangeLabel
import com.example.campusschedule.domain.scheduleSummary
import com.example.campusschedule.domain.weekRangeLabel
import com.example.campusschedule.domain.weekTypeLabel
import com.example.campusschedule.model.Course
import com.example.campusschedule.model.WeekType
import com.example.campusschedule.model.createEmptyCourse
import com.example.campusschedule.ui.AppViewModel
import com.example.campusschedule.ui.components.ColorDot
import com.example.campusschedule.ui.components.ConfirmDialog
import com.example.campusschedule.ui.components.LabelValueRow
import com.example.campusschedule.ui.components.SectionCard
import com.example.campusschedule.ui.components.StepperRow
import com.example.campusschedule.ui.components.parseCourseColor
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailScreen(
    vm: AppViewModel,
    courseId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit
) {
    val courses by vm.courses.collectAsState()
    val course = courses.firstOrNull { it.courseId == courseId }
    val scope = rememberCoroutineScope()
    var showDelete by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("课程详情") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    if (course != null) {
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Default.Edit, contentDescription = "编辑")
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (course == null) {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("课程不存在或已被删除")
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(onClick = onBack) { Text("返回") }
            }
        } else {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(
                                    parseCourseColor(course.colorHex, MaterialTheme.colorScheme.primary)
                                )
                        )
                        Spacer(modifier = Modifier.size(10.dp))
                        Text(
                            text = course.courseName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = scheduleSummary(course),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                SectionCard(title = "课程信息") {
                    LabelValueRow("教师", course.teacherName.ifBlank { "未填写" })
                    LabelValueRow("地点", course.locationName.ifBlank { "未填写" })
                    LabelValueRow("星期", dayLabel(course.dayOfWeek))
                    LabelValueRow("节次", periodRangeLabel(course))
                    LabelValueRow("时间", courseTimeRangeText(course).ifBlank { "—" })
                    LabelValueRow("周次", weekRangeLabel(course))
                    LabelValueRow("单双周", weekTypeLabel(course.weekType))
                    LabelValueRow("备注", course.remarkText.ifBlank { "无" })
                }

                Button(
                    onClick = onEdit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("编辑课程") }

                TextButton(
                    onClick = { showDelete = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("删除课程", color = MaterialTheme.colorScheme.error)
                }
            }

            if (showDelete) {
                ConfirmDialog(
                    title = "删除课程",
                    message = "确定删除「${course.courseName}」吗？删除后不可恢复。",
                    confirmText = "删除",
                    danger = true,
                    onDismiss = { showDelete = false },
                    onConfirm = {
                        scope.launch {
                            vm.deleteCourse(courseId)
                            onBack()
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseEditScreen(
    vm: AppViewModel,
    courseId: String,
    onBack: () -> Unit
) {
    val isNew = courseId == "new" || courseId.isBlank()
    val config by vm.config.collectAsState()
    val scope = rememberCoroutineScope()

    var course by remember { mutableStateOf<Course?>(null) }
    var initialized by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(courseId) {
        initialized = false
        loadFailed = false
        if (isNew) {
            course = createEmptyCourse(AppConstants.COURSE_COLORS[0]).copy(
                startWeek = 1,
                endWeek = config.totalWeeks.coerceAtMost(20)
            )
            initialized = true
        } else {
            val loaded = vm.loadCourse(courseId)
            if (loaded == null) {
                loadFailed = true
            } else {
                course = loaded
            }
            initialized = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "新增课程" else "编辑课程") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        val current = course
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
                Text("课程不存在或已被删除")
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(onClick = onBack) { Text("返回") }
            }
        } else {
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionCard(title = "基本信息") {
                    OutlinedTextField(
                        value = current.courseName,
                        onValueChange = { course = current.copy(courseName = it) },
                        label = { Text("课程名称 *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = current.teacherName,
                        onValueChange = { course = current.copy(teacherName = it) },
                        label = { Text("任课教师") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = current.locationName,
                        onValueChange = { course = current.copy(locationName = it) },
                        label = { Text("上课地点") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                SectionCard(title = "上课时间") {
                    Text("星期", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (day in 1..7) {
                            FilterChip(
                                selected = current.dayOfWeek == day,
                                onClick = { course = current.copy(dayOfWeek = day) },
                                label = { Text(dayLabel(day)) }
                            )
                        }
                    }

                    StepperRow(
                        label = "起始节次",
                        valueText = "第 ${current.startPeriod} 节",
                        onDecrease = {
                            val value = (current.startPeriod - 1).coerceAtLeast(1)
                            course = current.copy(
                                startPeriod = value,
                                endPeriod = current.endPeriod.coerceAtLeast(value)
                            )
                        },
                        increaseEnabled = current.startPeriod < AppConstants.PERIODS_PER_DAY,
                        onIncrease = {
                            val value = (current.startPeriod + 1).coerceAtMost(AppConstants.PERIODS_PER_DAY)
                            course = current.copy(
                                startPeriod = value,
                                endPeriod = current.endPeriod.coerceAtLeast(value)
                            )
                        }
                    )
                    StepperRow(
                        label = "结束节次",
                        valueText = "第 ${current.endPeriod} 节",
                        decreaseEnabled = current.endPeriod > 1,
                        onDecrease = {
                            val value = (current.endPeriod - 1).coerceAtLeast(1)
                            course = current.copy(
                                endPeriod = value,
                                startPeriod = current.startPeriod.coerceAtMost(value)
                            )
                        },
                        onIncrease = {
                            val value = (current.endPeriod + 1).coerceAtMost(AppConstants.PERIODS_PER_DAY)
                            course = current.copy(endPeriod = value)
                        }
                    )
                    Text(
                        text = "时段：${courseTimeRangeText(current).ifBlank { "—" }}（作息对齐学校 12 节课表）",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                SectionCard(title = "周次") {
                    StepperRow(
                        label = "起始周",
                        valueText = "第 ${current.startWeek} 周",
                        decreaseEnabled = current.startWeek > 1,
                        onDecrease = {
                            val value = (current.startWeek - 1).coerceAtLeast(1)
                            course = current.copy(
                                startWeek = value,
                                endWeek = current.endWeek.coerceAtLeast(value)
                            )
                        },
                        increaseEnabled = current.startWeek < 30,
                        onIncrease = {
                            val value = (current.startWeek + 1).coerceAtMost(30)
                            course = current.copy(
                                startWeek = value,
                                endWeek = current.endWeek.coerceAtLeast(value)
                            )
                        }
                    )
                    StepperRow(
                        label = "结束周",
                        valueText = "第 ${current.endWeek} 周",
                        decreaseEnabled = current.endWeek > 1,
                        onDecrease = {
                            val value = (current.endWeek - 1).coerceAtLeast(1)
                            course = current.copy(
                                endWeek = value,
                                startWeek = current.startWeek.coerceAtMost(value)
                            )
                        },
                        increaseEnabled = current.endWeek < 30,
                        onIncrease = {
                            val value = (current.endWeek + 1).coerceAtMost(30)
                            course = current.copy(endWeek = value)
                        }
                    )
                    Text("单双周", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = current.weekType == WeekType.EVERY_WEEK,
                            onClick = { course = current.copy(weekType = WeekType.EVERY_WEEK) },
                            label = { Text("每周") }
                        )
                        FilterChip(
                            selected = current.weekType == WeekType.ODD_WEEK,
                            onClick = { course = current.copy(weekType = WeekType.ODD_WEEK) },
                            label = { Text("单周") }
                        )
                        FilterChip(
                            selected = current.weekType == WeekType.EVEN_WEEK,
                            onClick = { course = current.copy(weekType = WeekType.EVEN_WEEK) },
                            label = { Text("双周") }
                        )
                    }
                    OutlinedTextField(
                        value = current.weekSetText,
                        onValueChange = { course = current.copy(weekSetText = it) },
                        label = { Text("离散周次（可选）") },
                        placeholder = { Text("如 1-5,7-18") },
                        supportingText = { Text("留空按起止周；填写后优先使用，支持区间写法，保存时展开为具体周次") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                SectionCard(title = "颜色与备注") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (hex in AppConstants.COURSE_COLORS) {
                            ColorDot(
                                color = parseCourseColor(hex, MaterialTheme.colorScheme.primary),
                                selected = current.colorHex.equals(hex, ignoreCase = true),
                                onClick = { course = current.copy(colorHex = hex) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = current.remarkText,
                        onValueChange = { course = current.copy(remarkText = it) },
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
                            val err = vm.saveCourse(course ?: current)
                            saving = false
                            if (err != null) {
                                errorMsg = err
                            } else {
                                onBack()
                            }
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text(if (saving) "保存中…" else "保存课程") }
            }
        }
    }
}

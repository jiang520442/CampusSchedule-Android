package com.example.campusschedule.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.campusschedule.ui.components.InfoRow
import com.example.campusschedule.ui.components.OriginChip
import com.example.campusschedule.ui.components.OriginHeader
import com.example.campusschedule.ui.components.OriginPrimaryButton
import com.example.campusschedule.ui.components.OriginTextField
import com.example.campusschedule.ui.components.SectionCard
import com.example.campusschedule.ui.components.SoftTag
import com.example.campusschedule.ui.components.StepperRow
import com.example.campusschedule.ui.components.parseCourseColor
import com.example.campusschedule.ui.theme.Origin
import kotlinx.coroutines.launch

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
        containerColor = Origin.Bg,
        topBar = {
            OriginHeader(
                title = "课程详情",
                onBack = onBack,
                actions = {
                    if (course != null) {
                        Surface(
                            onClick = onEdit,
                            shape = CircleShape,
                            color = Color.White,
                            border = BorderStroke(1.dp, Origin.Line),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "编辑",
                                    tint = Origin.Blue,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (course == null) {
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("课程不存在或已被删除", fontSize = 15.sp, color = Origin.Sub)
                Spacer(modifier = Modifier.height(16.dp))
                OriginPrimaryButton(text = "返回", onClick = onBack, modifier = Modifier.width(160.dp))
            }
        } else {
            val accent = parseCourseColor(course.colorHex, Origin.Blue)
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 顶部课程色渐变卡片
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(accent.copy(alpha = 0.24f), Color.White, Color.White)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = course.courseName.take(1),
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = course.courseName,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Origin.Ink,
                                    lineHeight = 28.sp
                                )
                                Text(
                                    text = scheduleSummary(course),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Origin.Blue,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                        if (course.teacherName.isNotBlank() || course.locationName.isNotBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (course.teacherName.isNotBlank()) {
                                    SoftTag(
                                        text = "教师 · ${course.teacherName}",
                                        container = Color.White.copy(alpha = 0.9f),
                                        content = Origin.Sub
                                    )
                                }
                                if (course.locationName.isNotBlank()) {
                                    SoftTag(
                                        text = "地点 · ${course.locationName}",
                                        container = Color.White.copy(alpha = 0.9f),
                                        content = Origin.Sub
                                    )
                                }
                            }
                        }
                    }
                }

                SectionCard(title = "课程信息") {
                    InfoRow("教师", course.teacherName.ifBlank { "未填写" })
                    InfoRow("地点", course.locationName.ifBlank { "未填写" })
                    InfoRow("星期", dayLabel(course.dayOfWeek))
                    InfoRow("节次", periodRangeLabel(course))
                    InfoRow("时间", courseTimeRangeText(course).ifBlank { "—" })
                    InfoRow("周次", weekRangeLabel(course))
                    InfoRow("单双周", weekTypeLabel(course.weekType))
                    InfoRow("备注", course.remarkText.ifBlank { "无" })
                }

                OriginPrimaryButton(text = "编辑课程", onClick = onEdit)

                TextButton(
                    onClick = { showDelete = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("删除课程", color = Origin.Danger, fontSize = 14.sp, fontWeight = FontWeight.Medium)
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
        containerColor = Origin.Bg,
        topBar = {
            OriginHeader(
                title = if (isNew) "新增课程" else "编辑课程",
                subtitle = if (isNew) "填写基本信息、上课时间与周次" else "修改后保存会重新校验时间冲突",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        val current = course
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
                Text("课程不存在或已被删除", fontSize = 15.sp, color = Origin.Sub)
                Spacer(modifier = Modifier.height(16.dp))
                OriginPrimaryButton(text = "返回", onClick = onBack, modifier = Modifier.width(160.dp))
            }
        } else {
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
                SectionCard(title = "基本信息") {
                    OriginTextField(
                        value = current.courseName,
                        onValueChange = { course = current.copy(courseName = it) },
                        label = "课程名称 *"
                    )
                    OriginTextField(
                        value = current.teacherName,
                        onValueChange = { course = current.copy(teacherName = it) },
                        label = "任课教师"
                    )
                    OriginTextField(
                        value = current.locationName,
                        onValueChange = { course = current.copy(locationName = it) },
                        label = "上课地点"
                    )
                }

                SectionCard(title = "上课时间") {
                    Text("星期", fontSize = 12.sp, color = Origin.Sub)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (day in 1..7) {
                            OriginChip(
                                text = dayLabel(day),
                                selected = current.dayOfWeek == day,
                                onClick = { course = current.copy(dayOfWeek = day) }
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
                    Surface(shape = RoundedCornerShape(14.dp), color = Origin.BlueSoft) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("时段", fontSize = 12.sp, color = Origin.Blue)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${courseTimeRangeText(current).ifBlank { "—" }}（作息对齐学校 12 节课表）",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Origin.Blue
                            )
                        }
                    }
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
                    Text("单双周", fontSize = 12.sp, color = Origin.Sub)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OriginChip(
                            text = "每周",
                            selected = current.weekType == WeekType.EVERY_WEEK,
                            onClick = { course = current.copy(weekType = WeekType.EVERY_WEEK) }
                        )
                        OriginChip(
                            text = "单周",
                            selected = current.weekType == WeekType.ODD_WEEK,
                            onClick = { course = current.copy(weekType = WeekType.ODD_WEEK) }
                        )
                        OriginChip(
                            text = "双周",
                            selected = current.weekType == WeekType.EVEN_WEEK,
                            onClick = { course = current.copy(weekType = WeekType.EVEN_WEEK) }
                        )
                    }
                    OriginTextField(
                        value = current.weekSetText,
                        onValueChange = { course = current.copy(weekSetText = it) },
                        label = "离散周次（可选）",
                        placeholder = "如 1-5,7-18",
                        hint = "留空按起止周；填写后优先使用，支持区间写法，保存时展开为具体周次"
                    )
                }

                SectionCard(title = "颜色与备注") {
                    Text("课程颜色", fontSize = 12.sp, color = Origin.Sub)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (hex in AppConstants.COURSE_COLORS) {
                            ColorDot(
                                color = parseCourseColor(hex, Origin.Blue),
                                selected = current.colorHex.equals(hex, ignoreCase = true),
                                onClick = { course = current.copy(colorHex = hex) }
                            )
                        }
                    }
                    OriginTextField(
                        value = current.remarkText,
                        onValueChange = { course = current.copy(remarkText = it) },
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
                    text = if (saving) "保存中…" else "保存课程",
                    enabled = !saving,
                    onClick = {
                        if (saving) return@OriginPrimaryButton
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
                    }
                )
            }
        }
    }
}

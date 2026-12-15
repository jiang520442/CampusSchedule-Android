package com.example.campusschedule.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campusschedule.domain.AppConstants
import com.example.campusschedule.domain.ScheduleRules
import com.example.campusschedule.domain.padTwo
import com.example.campusschedule.domain.periodStartTimeLabel
import com.example.campusschedule.model.Course
import com.example.campusschedule.ui.AppViewModel
import com.example.campusschedule.ui.components.EmptyStateCard
import com.example.campusschedule.ui.components.OriginDock
import com.example.campusschedule.ui.components.OriginFab
import com.example.campusschedule.ui.components.OriginHeader
import com.example.campusschedule.ui.components.parseCourseColor
import com.example.campusschedule.ui.theme.Origin
import kotlinx.coroutines.launch
import java.time.LocalDate

private val SLOT_HEIGHT = 62.dp
private val TIME_COL_WIDTH = 34.dp

/** 某天拍平后的槽位：course 为 null 是空白占位 */
private data class DaySlot(
    val course: Course?,
    val span: Int,
    val periodText: String
)

/**
 * 把某天课程拍平成占 N 节的槽位序列（移植自鸿蒙版 ScheduleLayout）。
 * 对重叠课程做夹紧，保证任何脏数据都不会画出重叠色块。
 */
private fun buildDaySlots(dayCourses: List<Course>, totalPeriods: Int): List<DaySlot> {
    val slots = mutableListOf<DaySlot>()
    var cursor = 1
    for (course in dayCourses) {
        val rawStart = course.startPeriod
        val rawEnd = course.endPeriod
        val effectiveStart = if (rawStart > cursor) rawStart else cursor
        if (effectiveStart > totalPeriods) continue
        val effectiveEnd = if (rawEnd > totalPeriods) totalPeriods else rawEnd
        if (effectiveEnd < effectiveStart) continue
        if (effectiveStart > cursor) {
            slots.add(DaySlot(null, effectiveStart - cursor, ""))
        }
        val end = if (effectiveEnd > effectiveStart) effectiveEnd else effectiveStart
        val label = if (course.startPeriod == course.endPeriod) "第${course.startPeriod}节"
        else "第${course.startPeriod}-${course.endPeriod}节"
        slots.add(DaySlot(course, end - effectiveStart + 1, label))
        cursor = end + 1
    }
    if (cursor <= totalPeriods) {
        slots.add(DaySlot(null, totalPeriods - cursor + 1, ""))
    }
    return slots
}

private fun formatMd(date: LocalDate): String = "${padTwo(date.monthValue)}-${padTwo(date.dayOfMonth)}"

@Composable
fun ScheduleScreen(
    vm: AppViewModel,
    onAddCourse: () -> Unit,
    onCourseClick: (String) -> Unit,
    onOpenTasks: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val courses by vm.courses.collectAsState()
    val tasks by vm.tasks.collectAsState()
    val config by vm.config.collectAsState()
    val scope = rememberCoroutineScope()

    // -1 表示跟随当前教学周；手动切周后记录具体周次
    var week by rememberSaveable { mutableStateOf(-1) }

    val nowMs = System.currentTimeMillis()
    val currentWeek = ScheduleRules.resolveTeachingWeek(config, nowMs)
    val displayedWeek = (if (week <= 0) currentWeek else week).coerceIn(1, config.totalWeeks)
    val today = LocalDate.now()
    val weekStartDate = ScheduleRules.localDate(ScheduleRules.weekStartMs(config, displayedWeek))
    val daysShown = if (config.showWeekend) 7 else 5
    val isCurrentWeekShown = displayedWeek == currentWeek
    val pendingCount = tasks.count { !it.isDone }
    val subtitle = buildString {
        append(config.semesterName)
        if (pendingCount > 0) append(" · $pendingCount 项待办")
    }

    Scaffold(
        containerColor = Origin.Bg,
        topBar = {
            OriginHeader(
                title = "课程表",
                subtitle = subtitle
            )
        },
        bottomBar = {
            OriginDock(
                selected = 0,
                onSelect = { index ->
                    when (index) {
                        1 -> onOpenTasks()
                        2 -> onOpenSettings()
                    }
                }
            )
        },
        floatingActionButton = { OriginFab(onAddCourse) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            // 蓝色周次主卡片（OriginOS 原子组件风格）
            Box(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(listOf(Origin.Blue, Color(0xFF72A3FF)))
                    )
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "第 $displayedWeek 周",
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = config.semesterName,
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.82f),
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WeekNavButton("‹", enabled = displayedWeek > 1) {
                                week = (displayedWeek - 1).coerceAtLeast(1)
                            }
                            WeekNavButton("›", enabled = displayedWeek < config.totalWeeks) {
                                week = (displayedWeek + 1).coerceAtMost(config.totalWeeks)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val rangeText = "${formatMd(weekStartDate)} ~ ${formatMd(weekStartDate.plusDays((daysShown - 1).toLong()))}"
                        Text(
                            text = rangeText,
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        if (displayedWeek != currentWeek) {
                            Surface(
                                onClick = { week = -1 },
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = "回到本周",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val fraction = (displayedWeek.toFloat() / config.totalWeeks.coerceAtLeast(1))
                        .coerceIn(0.04f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White)
                        )
                    }
                }
            }

            // 辅助操作行：开学提示 / 周末开关
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (ScheduleRules.isBeforeSemesterStart(config, nowMs)) {
                    val daysToStart = -ScheduleRules.dayGap(nowMs, config.startDateMs)
                    Text(
                        text = "距开学还有 $daysToStart 天（按第 1 周预览）",
                        fontSize = 11.sp,
                        color = Origin.Warm,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                Text("显示周末", fontSize = 12.sp, color = Origin.Sub)
                Spacer(modifier = Modifier.width(6.dp))
                Switch(
                    checked = config.showWeekend,
                    onCheckedChange = { checked ->
                        scope.launch { vm.saveConfig(config.copy(showWeekend = checked)) }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Origin.Blue,
                        checkedBorderColor = Origin.Blue,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFFD5DCE8),
                        uncheckedBorderColor = Color(0xFFD5DCE8)
                    )
                )
            }

            if (courses.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        icon = Icons.Default.DateRange,
                        title = "还没有课程",
                        description = "点右下角＋手动添加，或到「设置 → 导入与导出」从教务系统导入。导入的真实课表会按周次自动显隐。",
                        actionText = "添加课程",
                        onAction = onAddCourse
                    )
                }
            } else {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    color = Origin.Card,
                    shadowElevation = 1.dp,
                    border = BorderStroke(1.dp, Origin.Line.copy(alpha = 0.55f))
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // 星期表头
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 6.dp, start = 4.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Spacer(modifier = Modifier.width(TIME_COL_WIDTH))
                            for (day in 1..daysShown) {
                                val date = weekStartDate.plusDays((day - 1).toLong())
                                val isToday = isCurrentWeekShown && date == today
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(if (isToday) Origin.Blue else Color.Transparent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = AppConstants.WEEKDAY_LABELS[day - 1],
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isToday) Color.White else Origin.Sub
                                        )
                                    }
                                    Text(
                                        text = formatMd(date),
                                        fontSize = 9.sp,
                                        color = if (isToday) Origin.Blue else Origin.Faint,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                            }
                        }

                        // 节次时间列 + 各天列
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(TIME_COL_WIDTH)
                                    .padding(top = 2.dp)
                            ) {
                                for (period in 1..AppConstants.PERIODS_PER_DAY) {
                                    Column(
                                        modifier = Modifier.height(SLOT_HEIGHT),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            "$period",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Origin.Sub
                                        )
                                        Text(
                                            periodStartTimeLabel(period),
                                            fontSize = 8.sp,
                                            color = Origin.Faint
                                        )
                                    }
                                }
                            }
                            for (day in 1..daysShown) {
                                DayColumn(
                                    modifier = Modifier.weight(1f),
                                    courses = courses,
                                    week = displayedWeek,
                                    dayOfWeek = day,
                                    onCourseClick = onCourseClick
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekNavButton(symbol: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = Color.White.copy(alpha = if (enabled) 0.22f else 0.08f),
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = symbol,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = if (enabled) 1f else 0.45f)
            )
        }
    }
}

@Composable
private fun DayColumn(
    modifier: Modifier,
    courses: List<Course>,
    week: Int,
    dayOfWeek: Int,
    onCourseClick: (String) -> Unit
) {
    val dayCourses = remember(courses, week, dayOfWeek) {
        ScheduleRules.pickCoursesOfDay(courses, week, dayOfWeek)
    }
    val slots = remember(dayCourses) { buildDaySlots(dayCourses, AppConstants.PERIODS_PER_DAY) }
    Column(modifier = modifier) {
        for (slot in slots) {
            val course = slot.course
            if (course == null) {
                BlankCell(span = slot.span)
            } else {
                CourseCell(course, slot, onCourseClick)
            }
        }
    }
}

@Composable
private fun BlankCell(span: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(SLOT_HEIGHT * span)
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 3.dp)
                .height(0.5.dp)
                .background(Origin.Line.copy(alpha = 0.8f))
        )
    }
}

@Composable
private fun CourseCell(
    course: Course,
    slot: DaySlot,
    onCourseClick: (String) -> Unit
) {
    val blockHeight: Dp = SLOT_HEIGHT * slot.span
    val accent = parseCourseColor(course.colorHex, Origin.Blue)
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(blockHeight)
            .padding(2.dp)
            .clip(shape)
            .background(accent.copy(alpha = 0.15f))
            .border(1.dp, accent.copy(alpha = 0.25f), shape)
            .clickable { onCourseClick(course.courseId) }
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
            Column(
                modifier = Modifier.padding(start = 5.dp, end = 3.dp, top = 4.dp, bottom = 2.dp)
            ) {
                Text(
                    text = course.courseName,
                    color = Origin.Ink,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 13.sp,
                    maxLines = if (slot.span >= 2) 3 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (slot.span >= 2) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = course.locationName.ifBlank { slot.periodText },
                        color = Origin.Sub,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

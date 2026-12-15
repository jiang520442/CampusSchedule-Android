package com.example.campusschedule.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campusschedule.domain.AppConstants
import com.example.campusschedule.domain.ScheduleRules
import com.example.campusschedule.domain.dayLabel
import com.example.campusschedule.domain.padTwo
import com.example.campusschedule.domain.periodRangeLabel
import com.example.campusschedule.domain.periodStartTimeLabel
import com.example.campusschedule.model.Course
import com.example.campusschedule.ui.AppViewModel
import com.example.campusschedule.ui.components.parseCourseColor
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

private val SLOT_HEIGHT = 64.dp
private val TIME_COL_WIDTH = 42.dp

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    vm: AppViewModel,
    onAddCourse: () -> Unit,
    onCourseClick: (String) -> Unit,
    onOpenTasks: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val courses by vm.courses.collectAsState()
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("课程表", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "${config.semesterName} · 共 ${config.totalWeeks} 周",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = true,
                    onClick = { },
                    icon = { Icon(Icons.Default.Home, contentDescription = "课表") },
                    label = { Text("课表") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onOpenTasks,
                    icon = { Icon(Icons.Default.List, contentDescription = "事项") },
                    label = { Text("事项") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onOpenSettings,
                    icon = { Icon(Icons.Default.Settings, contentDescription = "设置") },
                    label = { Text("设置") }
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddCourse) {
                Icon(Icons.Default.Add, contentDescription = "添加课程")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // 周次切换
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { week = (displayedWeek - 1).coerceAtLeast(1) },
                    enabled = displayedWeek > 1
                ) { Text("‹ 上一周") }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "第 $displayedWeek 周",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val rangeText = "${formatMd(weekStartDate)} ~ ${formatMd(weekStartDate.plusDays((daysShown - 1).toLong()))}"
                    Text(
                        rangeText,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TextButton(
                    onClick = { week = (displayedWeek + 1).coerceAtMost(config.totalWeeks) },
                    enabled = displayedWeek < config.totalWeeks
                ) { Text("下一周 ›") }
            }

            // 辅助操作：回到本周、周末开关、开学提示
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (displayedWeek != currentWeek) {
                    TextButton(onClick = { week = -1 }) { Text("回到本周") }
                }
                if (ScheduleRules.isBeforeSemesterStart(config, nowMs)) {
                    val daysToStart = -ScheduleRules.dayGap(nowMs, config.startDateMs)
                    Text(
                        "距开学还有 $daysToStart 天（当前按第 1 周预览）",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text("周末", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Switch(
                    checked = config.showWeekend,
                    onCheckedChange = { checked ->
                        scope.launch { vm.saveConfig(config.copy(showWeekend = checked)) }
                    }
                )
            }

            if (courses.isEmpty()) {
                EmptySchedule(modifier = Modifier.weight(1f), onAddCourse = onAddCourse)
            } else {
                // 星期表头（固定在顶部）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(vertical = 4.dp)
                ) {
                    Spacer(modifier = Modifier.width(TIME_COL_WIDTH))
                    for (day in 1..daysShown) {
                        val date = weekStartDate.plusDays((day - 1).toLong())
                        val isToday = isCurrentWeekShown && date == today
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = dayLabel(day).substring(1, 2),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isToday) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatMd(date),
                                fontSize = 10.sp,
                                color = if (isToday) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 课表主体：左侧节次时间列 + 各天列，整体纵向滚动
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    Column(modifier = Modifier.width(TIME_COL_WIDTH)) {
                        for (period in 1..AppConstants.PERIODS_PER_DAY) {
                            Column(
                                modifier = Modifier.height(SLOT_HEIGHT),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    "$period",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    periodStartTimeLabel(period),
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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

private fun formatMd(date: LocalDate): String = "${padTwo(date.monthValue)}-${padTwo(date.dayOfMonth)}"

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
                blankSlot(Modifier.height(SLOT_HEIGHT * slot.span))
            } else {
                CourseBlock(course, slot, onCourseClick)
            }
        }
    }
}

@Composable
private fun blankSlot(modifier: Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )
    )
}

@Composable
private fun CourseBlock(
    course: Course,
    slot: DaySlot,
    onCourseClick: (String) -> Unit
) {
    val cardColor = parseCourseColor(course.colorHex, MaterialTheme.colorScheme.primary)
    val blockHeight: Dp = SLOT_HEIGHT * slot.span
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(blockHeight)
            .padding(2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(cardColor)
            .clickable { onCourseClick(course.courseId) }
            .padding(horizontal = 4.dp, vertical = 3.dp)
    ) {
        Text(
            text = course.courseName,
            color = Color.White,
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
                color = Color.White.copy(alpha = 0.92f),
                fontSize = 9.sp,
                lineHeight = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptySchedule(modifier: Modifier, onAddCourse: () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "还没有课程",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "点右下角＋手动添加，或到「设置 → 导入与导出」从教务系统导入。导入的真实课表会按周次自动显隐。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onAddCourse) { Text("添加课程") }
    }
}

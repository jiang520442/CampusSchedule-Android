package com.example.campusschedule.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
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
import com.example.campusschedule.ui.components.DockSpacer
import com.example.campusschedule.ui.components.PressSpec
import com.example.campusschedule.ui.components.OriginFab
import com.example.campusschedule.ui.components.OriginHeader
import com.example.campusschedule.ui.components.UiSkinToggle
import com.example.campusschedule.ui.components.pressScale
import com.example.campusschedule.ui.components.rememberInteraction
import com.example.campusschedule.ui.components.skinRipple
import com.example.campusschedule.ui.components.parseCourseColor
import com.example.campusschedule.ui.theme.GlassTokens
import com.example.campusschedule.ui.theme.Origin
import com.example.campusschedule.ui.theme.SkinState
import java.time.LocalDate

/** 节次高度：360dp 宽的 vivo 真机上 8 节可一屏完整露出（字号不变，仅压缩行高） */
private val SLOT_HEIGHT = 56.dp

/** 左侧节次时间列：加宽并内缩，时间不再贴卡片边缘；右侧主体列宽几乎不变 */
private val TIME_COL_WIDTH = 44.dp
private val TIME_COL_INSET = 8.dp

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

/**
 * 课表首页（紧凑版）：
 * 顶部标题与「第 N 周」蓝色条都向上压缩，不再放周末开关（已移到设置），
 * 课表主体卡片占满剩余高度，不动字号与节次高度，一屏可直接看到第 8 节及以后。
 */
@Composable
fun ScheduleScreen(
    vm: AppViewModel,
    onAddCourse: () -> Unit,
    onCourseClick: (String) -> Unit
) {
    val courses by vm.courses.collectAsState()
    val config by vm.config.collectAsState()

    // -1 表示跟随当前教学周；手动切周后记录具体周次
    var week by rememberSaveable { mutableStateOf(-1) }

    val nowMs = System.currentTimeMillis()
    val currentWeek = ScheduleRules.resolveTeachingWeek(config, nowMs)
    val displayedWeek = (if (week <= 0) currentWeek else week).coerceIn(1, config.totalWeeks)
    val today = LocalDate.now()
    val weekStartDate = ScheduleRules.localDate(ScheduleRules.weekStartMs(config, displayedWeek))
    val daysShown = if (config.showWeekend) 7 else 5
    // 窄屏（如 360dp 宽的 vivo 真机）显示 7 天时每列仅约 42dp：课程块用紧凑排版（隐藏地点、缩小字号与内边距）
    val compactDays = daysShown == 7 && LocalConfiguration.current.screenWidthDp < 400
    val isCurrentWeekShown = displayedWeek == currentWeek
    val beforeStart = ScheduleRules.isBeforeSemesterStart(config, nowMs)
    val glass = SkinState.isGlass
    val subtitle = if (beforeStart) {
        "${config.semesterName} · 距开学还有 ${-ScheduleRules.dayGap(nowMs, config.startDateMs)} 天（按第 1 周预览）"
    } else {
        "${config.semesterName} · 共 ${config.totalWeeks} 周"
    }

    Scaffold(
        containerColor = Origin.Bg,
        topBar = {
            OriginHeader(
                title = "课程表",
                subtitle = subtitle,
                compact = true,
                actions = { UiSkinToggle() }
            )
        },
        bottomBar = { DockSpacer() },
        floatingActionButton = { OriginFab(onAddCourse) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            // 压缩后的周次蓝色条：单行大号周次 + 日期区间 + 切周按钮 + 进度细线
            val rangeText = "${formatMd(weekStartDate)} ~ ${formatMd(weekStartDate.plusDays((daysShown - 1).toLong()))}"
            val weekBarShape = RoundedCornerShape(22.dp)
            Box(
                modifier = Modifier
                    .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 6.dp)
                    .fillMaxWidth()
                    .then(
                        if (glass) {
                            Modifier.shadow(12.dp, weekBarShape, ambientColor = GlassTokens.ShadowSoft, spotColor = GlassTokens.ShadowSoft)
                        } else {
                            Modifier
                        }
                    )
                    .clip(weekBarShape)
                    .background(Brush.linearGradient(listOf(Origin.Blue, Color(0xFF72A3FF))))
                    .then(if (glass) Modifier.border(1.dp, Color.White.copy(alpha = 0.55f), weekBarShape) else Modifier)
                    .padding(start = 16.dp, end = 8.dp, top = 9.dp, bottom = 8.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // 非当前周时右侧还会出现「本周」按钮，360dp 窄屏下副文案只保留日期区间，避免「共 N 周」被省略号截断
                        val weekBarMeta = if (displayedWeek == currentWeek) {
                            "$rangeText · 共 ${config.totalWeeks} 周"
                        } else {
                            rangeText
                        }
                        Text(
                            text = "第 $displayedWeek 周",
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            lineHeight = 24.sp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = weekBarMeta,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (displayedWeek != currentWeek) {
                            val thisWeekInteraction = rememberInteraction()
                            Surface(
                                onClick = { week = -1 },
                                interactionSource = thisWeekInteraction,
                                shape = RoundedCornerShape(50),
                                color = Color.White.copy(alpha = 0.22f),
                                modifier = Modifier.pressScale(thisWeekInteraction, PressSpec.CHIP)
                            ) {
                                Text(
                                    "本周",
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        WeekNavButton("‹", enabled = displayedWeek > 1) {
                            week = (displayedWeek - 1).coerceAtLeast(1)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        WeekNavButton("›", enabled = displayedWeek < config.totalWeeks) {
                            week = (displayedWeek + 1).coerceAtMost(config.totalWeeks)
                        }
                    }
                    Spacer(modifier = Modifier.height(7.dp))
                    val fraction = (displayedWeek.toFloat() / config.totalWeeks.coerceAtLeast(1))
                        .coerceIn(0.04f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(3.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White)
                        )
                    }
                }
            }

            if (courses.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp),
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
                // 课表主体卡片：向外铺满，字号与节次高度保持原尺寸（不缩放）
                val gridShape = RoundedCornerShape(24.dp)
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp, end = 10.dp, bottom = 8.dp)
                        .fillMaxWidth()
                        .then(
                            if (glass) {
                                Modifier.shadow(18.dp, gridShape, ambientColor = GlassTokens.ShadowSoft, spotColor = GlassTokens.ShadowSoft)
                            } else {
                                Modifier
                            }
                        ),
                    shape = gridShape,
                    color = Origin.Card,
                    shadowElevation = if (glass) 0.dp else 1.dp,
                    border = BorderStroke(
                        1.dp,
                        if (glass) GlassTokens.Highlight else Origin.Line.copy(alpha = 0.55f)
                    )
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // 星期表头
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 9.dp, bottom = 4.dp),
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
                                    .padding(start = TIME_COL_INSET, top = 2.dp)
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
                                            fontWeight = FontWeight.SemiBold,
                                            color = Origin.Sub
                                        )
                                        Text(
                                            periodStartTimeLabel(period),
                                            fontSize = 9.sp,
                                            color = Origin.Faint,
                                            maxLines = 1,
                                            softWrap = false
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
                                    compact = compactDays,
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
    val interaction = rememberInteraction()
    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = CircleShape,
        color = Color.White.copy(alpha = if (enabled) 0.22f else 0.08f),
        modifier = Modifier.size(30.dp).pressScale(interaction, PressSpec.ICON, enabled)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = symbol,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = if (enabled) 1f else 0.45f),
                lineHeight = 18.sp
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
    compact: Boolean,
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
                CourseCell(course, slot, compact, onCourseClick)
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
    compact: Boolean,
    onCourseClick: (String) -> Unit
) {
    val blockHeight: Dp = SLOT_HEIGHT * slot.span
    val accent = parseCourseColor(course.colorHex, Origin.Blue)
    val shape = RoundedCornerShape(if (compact) 10.dp else 12.dp)
    val interaction = rememberInteraction()
    val pressed by interaction.collectIsPressedAsState()
    val bg by androidx.compose.animation.animateColorAsState(
        targetValue = accent.copy(alpha = if (pressed) 0.30f else 0.15f),
        animationSpec = androidx.compose.animation.core.tween(160),
        label = "courseCellBg"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(blockHeight)
            .padding(if (compact) 1.dp else 2.dp)
            .pressScale(interaction, 0.955f)
            .clip(shape)
            .background(bg)
            .border(1.dp, accent.copy(alpha = if (pressed) 0.55f else 0.25f), shape)
            .clickable(
                interactionSource = interaction,
                indication = skinRipple(accent, radius = 28.dp),
                onClick = { onCourseClick(course.courseId) }
            )
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .width(if (compact) 2.dp else 3.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
            Column(
                modifier = Modifier.padding(
                    start = if (compact) 3.dp else 5.dp,
                    end = if (compact) 1.dp else 3.dp,
                    top = if (compact) 3.dp else 4.dp,
                    bottom = 2.dp
                )
            ) {
                Text(
                    text = course.courseName,
                    color = Origin.Ink,
                    fontSize = if (compact) 10.5.sp else 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = if (compact) 11.5.sp else 14.sp,
                    maxLines = if (compact) {
                        if (slot.span >= 2) 5 else 4
                    } else {
                        if (slot.span >= 2) 3 else 2
                    },
                    overflow = TextOverflow.Ellipsis
                )
                if (!compact && slot.span >= 2) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = course.locationName.ifBlank { slot.periodText },
                        color = Origin.Sub,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

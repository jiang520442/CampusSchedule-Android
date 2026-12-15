package com.example.campusschedule.domain

import com.example.campusschedule.model.CampusTaskItem
import com.example.campusschedule.model.Course
import com.example.campusschedule.model.TaskKind
import com.example.campusschedule.model.WeekType
import java.time.Instant
import java.time.ZoneId

/** 全局常量（对应鸿蒙版 AppConstants） */
object AppConstants {
    const val PERIODS_PER_DAY = 12
    val WEEKDAY_LABELS = listOf("一", "二", "三", "四", "五", "六", "日")
    val WEEKDAY_FULL_LABELS = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    /** 课程色板：白底上更柔和的蓝系为主，搭配少量青/紫/橙/粉便于区分 */
    val COURSE_COLORS = listOf(
        "#3B6CFF", "#39B8A6", "#6E7BFF", "#F2994A",
        "#F26D85", "#3FA9F5", "#8E7CF5", "#2F9E77"
    )

    data class PeriodSlot(
        val periodIndex: Int,
        val startMinute: Int,
        val endMinute: Int
    )

    /** 作息时间：对齐南宁学院 2026-2027 学年，每天 12 节，08:20 起 */
    val DEFAULT_PERIODS = listOf(
        PeriodSlot(1, 8 * 60 + 20, 9 * 60),
        PeriodSlot(2, 9 * 60 + 10, 9 * 60 + 50),
        PeriodSlot(3, 10 * 60 + 10, 10 * 60 + 50),
        PeriodSlot(4, 11 * 60, 11 * 60 + 40),
        PeriodSlot(5, 14 * 60 + 30, 15 * 60 + 10),
        PeriodSlot(6, 15 * 60 + 20, 16 * 60),
        PeriodSlot(7, 16 * 60 + 20, 17 * 60),
        PeriodSlot(8, 17 * 60 + 10, 17 * 60 + 50),
        PeriodSlot(9, 18 * 60 + 40, 19 * 60 + 20),
        PeriodSlot(10, 19 * 60 + 25, 20 * 60 + 5),
        PeriodSlot(11, 20 * 60 + 15, 20 * 60 + 55),
        PeriodSlot(12, 21 * 60, 21 * 60 + 40)
    )
}

fun padTwo(raw: Int): String = if (raw < 10) "0$raw" else "$raw"

fun formatMinuteOfDay(minuteOfDay: Int): String =
    "${padTwo(minuteOfDay / 60)}:${padTwo(minuteOfDay % 60)}"

fun formatMonthDay(ms: Long): String {
    val d = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
    return "${padTwo(d.monthValue)}-${padTwo(d.dayOfMonth)}"
}

fun formatDate(ms: Long): String {
    val d = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
    return "${d.year}-${padTwo(d.monthValue)}-${padTwo(d.dayOfMonth)}"
}

fun formatClock(ms: Long): String {
    val t = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalTime()
    return "${padTwo(t.hour)}:${padTwo(t.minute)}"
}

fun formatDeadline(ms: Long): String = "${formatMonthDay(ms)} ${formatClock(ms)}"

fun dayLabel(dayOfWeek: Int): String =
    AppConstants.WEEKDAY_FULL_LABELS.getOrElse(dayOfWeek - 1) { "未知" }

fun weekTypeLabel(weekType: Int): String = when (weekType) {
    WeekType.ODD_WEEK -> "单周"
    WeekType.EVEN_WEEK -> "双周"
    else -> "每周"
}

fun periodRangeLabel(course: Course): String =
    if (course.startPeriod == course.endPeriod) "第 ${course.startPeriod} 节"
    else "第 ${course.startPeriod} - ${course.endPeriod} 节"

fun weekRangeLabel(course: Course): String {
    val typeText = weekTypeLabel(course.weekType)
    if (course.weekSetText.isNotBlank()) {
        val packed = ScheduleRules.compressWeeks(ScheduleRules.expandCourseWeeks(course))
        return "第 $packed 周 · $typeText"
    }
    if (course.startWeek == course.endWeek) return "第 ${course.startWeek} 周 · $typeText"
    return "第 ${course.startWeek} - ${course.endWeek} 周 · $typeText"
}

/** "周三 第3-4节 · 10:10-11:50" 形式的一行摘要 */
fun scheduleSummary(course: Course): String {
    val time = courseTimeRangeText(course)
    val base = "${dayLabel(course.dayOfWeek)} ${periodRangeLabel(course)}"
    return if (time.isNotEmpty()) "$base · $time" else base
}

fun courseTimeRangeText(course: Course): String {
    val startSlot = AppConstants.DEFAULT_PERIODS.firstOrNull { it.periodIndex == course.startPeriod }
    val endSlot = AppConstants.DEFAULT_PERIODS.firstOrNull { it.periodIndex == course.endPeriod }
    if (startSlot == null || endSlot == null) return ""
    return "${formatMinuteOfDay(startSlot.startMinute)} - ${formatMinuteOfDay(endSlot.endMinute)}"
}

fun periodStartTimeLabel(periodIndex: Int): String {
    val slot = AppConstants.DEFAULT_PERIODS.firstOrNull { it.periodIndex == periodIndex }
    return if (slot == null) "" else formatMinuteOfDay(slot.startMinute)
}

fun taskKindLabel(kind: Int): String = if (kind == TaskKind.EXAM) "考试" else "作业"

/** 倒计时：今天截止 / 明天截止 / 剩 N 天 / 已截止 / 已完成 */
fun countdownLabel(item: CampusTaskItem, nowMs: Long): String {
    if (item.isDone) return "已完成"
    if (item.dueAtMs < nowMs) return "已截止"
    val gap = ScheduleRules.dayGap(nowMs, item.dueAtMs)
    return when {
        gap <= 0 -> "今天截止"
        gap == 1 -> "明天截止"
        else -> "剩 $gap 天"
    }
}

fun isUrgent(item: CampusTaskItem, nowMs: Long): Boolean {
    if (item.isDone || item.dueAtMs < nowMs) return false
    return ScheduleRules.dayGap(nowMs, item.dueAtMs) <= 3
}

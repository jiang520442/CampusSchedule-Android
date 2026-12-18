package com.example.campusschedule.domain

import com.example.campusschedule.model.Course
import com.example.campusschedule.model.SemesterConfig
import com.example.campusschedule.model.WeekType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/**
 * 课表核心规则（纯 Kotlin，不依赖 Android API，可直接单元测试）。
 * 逻辑从鸿蒙版 domain/ScheduleRules.ets 移植，并修复了两处已知缺陷：
 * 1) weekSetText 支持 "1-5,7-18" 区间写法（旧版区间会被解析成只有第 1 周）；
 * 2) 周次比较用离散集合求交，单双周互斥判断保留。
 */
object ScheduleRules {

    private const val MS_PER_WEEK = 7L * 24 * 60 * 60 * 1000
    private const val MAX_WEEK = 30

    private val zone: ZoneId
        get() = ZoneId.systemDefault()

    fun localDate(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    fun startOfDayMs(ms: Long): Long =
        localDate(ms).atStartOfDay(zone).toInstant().toEpochMilli()

    fun dayGap(aMs: Long, bMs: Long): Int =
        ChronoUnit.DAYS.between(localDate(aMs), localDate(bMs)).toInt()

    /** 给定时刻所在自然周的周一 00:00 */
    fun mondayStartOfWeek(ms: Long): Long =
        localDate(ms).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .atStartOfDay(zone).toInstant().toEpochMilli()

    /**
     * 学期第 1 周的周一。
     * 开学第一天未必是周一，统一对齐到「开学日所在自然周的周一」，避免表头日期与星期错位。
     */
    fun semesterFirstMondayMs(config: SemesterConfig): Long =
        mondayStartOfWeek(config.startDateMs)

    /**
     * 不夹紧的原始教学周：< 1 表示尚未开学，> totalWeeks 表示本学期已结束。
     * 提醒排程用它判断学期是否已经结束，避免结课后按最后一周的课表无限重复提醒。
     */
    fun rawTeachingWeek(config: SemesterConfig, nowMs: Long): Int {
        val gapDays = dayGap(semesterFirstMondayMs(config), nowMs)
        return Math.floorDiv(gapDays, 7) + 1
    }

    /** 由开学日推算给定时刻处于第几教学周，夹紧到 [1, totalWeeks]（用于界面展示） */
    fun resolveTeachingWeek(config: SemesterConfig, nowMs: Long): Int {
        val rawWeek = rawTeachingWeek(config, nowMs)
        return rawWeek.coerceIn(1, config.totalWeeks.coerceAtLeast(1))
    }

    fun isBeforeSemesterStart(config: SemesterConfig, nowMs: Long): Boolean =
        localDate(nowMs).isBefore(localDate(config.startDateMs))

    /** 某教学周对应周的周一 00:00 */
    fun weekStartMs(config: SemesterConfig, week: Int): Long =
        semesterFirstMondayMs(config) + (week - 1) * MS_PER_WEEK

    fun matchWeekType(weekType: Int, week: Int): Boolean {
        if (weekType == WeekType.EVERY_WEEK) return true
        val isOdd = week % 2 != 0
        return if (weekType == WeekType.ODD_WEEK) isOdd else !isOdd
    }

    /**
     * 解析周次文本，支持 "1-5,7-18"、"1,2,3"、"1-5周,7-18周"。
     * 返回升序去重后的周次列表；无法解析的片段直接跳过。
     */
    fun parseWeekSetText(text: String): List<Int> {
        if (text.isBlank()) return emptyList()
        val cleaned = text
            .replace("，", ",")
            .replace("（", "(")
            .replace("）", ")")
            .replace("(", "")
            .replace(")", "")
            .replace("双周", "")
            .replace("单周", "")
            .replace("周", "")
            .replace("单", "")
            .replace("双", "")
            .trim()
        if (cleaned.isEmpty()) return emptyList()
        val result = sortedSetOf<Int>()
        for (segment in cleaned.split(",")) {
            val part = segment.trim()
            if (part.isEmpty()) continue
            if (part.contains("-")) {
                val pair = part.split("-")
                if (pair.size < 2) continue
                val start = pair[0].trim().toIntOrNull() ?: continue
                val end = pair[1].trim().toIntOrNull() ?: continue
                if (end < start) continue
                for (w in start..minOf(end, MAX_WEEK)) {
                    if (w >= 1) result.add(w)
                }
            } else {
                val single = part.toIntOrNull() ?: continue
                if (single in 1..MAX_WEEK) result.add(single)
            }
        }
        return result.toList()
    }

    /**
     * 把课程展开成实际的上课周次。
     * 有 weekSetText（离散/区间写法）时按其解析，否则按 startWeek~endWeek 连续展开。
     */
    fun expandCourseWeeks(course: Course): List<Int> {
        if (course.weekSetText.isNotBlank()) {
            val parsed = parseWeekSetText(course.weekSetText)
            if (parsed.isNotEmpty()) return parsed
        }
        val start = course.startWeek.coerceAtLeast(1)
        val end = course.endWeek.coerceAtLeast(start)
        return (start..end).toList()
    }

    /** 把周次列表压成 "1-5,7-18" 形式 */
    fun compressWeeks(weeks: List<Int>): String {
        if (weeks.isEmpty()) return ""
        val sorted = weeks.distinct().sorted()
        val parts = mutableListOf<String>()
        var rangeStart = sorted[0]
        var rangeEnd = sorted[0]
        for (i in 1 until sorted.size) {
            val current = sorted[i]
            if (current == rangeEnd + 1) {
                rangeEnd = current
                continue
            }
            parts.add(if (rangeStart == rangeEnd) "$rangeStart" else "$rangeStart-$rangeEnd")
            rangeStart = current
            rangeEnd = current
        }
        parts.add(if (rangeStart == rangeEnd) "$rangeStart" else "$rangeStart-$rangeEnd")
        return parts.joinToString(",")
    }

    /** 课程在指定教学周是否上课（周次集合命中 + 单双周相容） */
    fun isCourseActiveInWeek(course: Course, week: Int): Boolean {
        val weeks = expandCourseWeeks(course)
        if (weeks.isEmpty() || weeks.none { it == week }) return false
        // 离散周次已在集合里写明具体周，单双周标记只在「连续周次」时才有额外筛选意义。
        // 为保持与鸿蒙版一致，单双周始终参与判定。
        return matchWeekType(course.weekType, week)
    }

    private fun isWeekTypeCompatible(a: Int, b: Int): Boolean {
        if (a == WeekType.EVERY_WEEK || b == WeekType.EVERY_WEEK) return true
        return a == b
    }

    private fun isWeekRangeOverlapped(a: Course, b: Course, fromWeek: Int): Boolean {
        if (!isWeekTypeCompatible(a.weekType, b.weekType)) return false
        val aWeeks = expandCourseWeeks(a)
        val bWeeks = expandCourseWeeks(b)
        // 只比较 fromWeek（当前教学周）及以后：已经上完的周次不再算冲突
        return aWeeks.any { week -> week >= fromWeek && bWeeks.contains(week) }
    }

    /**
     * 时间冲突检测：同一天 + 节次区间重叠 + 周次集合在 [fromWeek, ∞) 内有交集。
     * fromWeek 传当前教学周：学期中后期新增/编辑课程时，不会再被早已结课的课程误拦。
     * 返回冲突课程；无冲突返回 null。
     */
    fun findConflictCourse(candidate: Course, existing: List<Course>, fromWeek: Int = 1): Course? {
        val minWeek = fromWeek.coerceAtLeast(1)
        for (other in existing) {
            if (other.courseId == candidate.courseId) continue
            if (other.dayOfWeek != candidate.dayOfWeek) continue
            val periodOverlap = candidate.startPeriod <= other.endPeriod &&
                other.startPeriod <= candidate.endPeriod
            if (!periodOverlap) continue
            if (isWeekRangeOverlapped(candidate, other, minWeek)) return other
        }
        return null
    }

    /** 某教学周某天的课程，按起始节次升序 */
    fun pickCoursesOfDay(courses: List<Course>, week: Int, dayOfWeek: Int): List<Course> =
        courses.filter { it.dayOfWeek == dayOfWeek && isCourseActiveInWeek(it, week) }
            .sortedBy { it.startPeriod }
}

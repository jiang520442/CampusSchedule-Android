package com.example.campusschedule.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 单双周类型（与鸿蒙版 weekType 数值保持一致，备份 JSON 可直接互通） */
object WeekType {
    const val EVERY_WEEK = 0
    const val ODD_WEEK = 1
    const val EVEN_WEEK = 2
}

/** 事项类型 */
object TaskKind {
    const val HOMEWORK = 0
    const val EXAM = 1
}

/** 成绩等级分类：不及格 < 60；良好 [60,80)；优秀 [80,100] */
object GradeLevel {
    const val EXCELLENT = "excellent"
    const val GOOD = "good"
    const val FAIL = "fail"
    const val UNKNOWN = "unknown"
}

/** 课程实体，对应表 course。字段名与鸿蒙版备份 JSON 完全一致 */
@Entity(tableName = "course")
data class Course(
    @PrimaryKey val courseId: String = "",
    val courseName: String = "",
    val teacherName: String = "",
    val locationName: String = "",
    /** 星期 1-7 */
    val dayOfWeek: Int = 1,
    /** 起始节次 1-12 */
    val startPeriod: Int = 1,
    val endPeriod: Int = 2,
    val startWeek: Int = 1,
    val endWeek: Int = 16,
    /** 离散周次集合，逗号分隔，如 "1,2,3,5,7"；非空时优先于 startWeek~endWeek */
    val weekSetText: String = "",
    val weekType: Int = WeekType.EVERY_WEEK,
    val colorHex: String = "#4E8DF5",
    val remarkText: String = ""
)

/** 作业 / 考试事项实体，对应表 campus_task */
@Entity(tableName = "campus_task")
data class CampusTaskItem(
    @PrimaryKey val taskId: String = "",
    val taskTitle: String = "",
    val taskKind: Int = TaskKind.HOMEWORK,
    val relatedCourseId: String = "",
    val relatedCourseName: String = "",
    val dueAtMs: Long = 0L,
    val isDone: Boolean = false,
    val remarkText: String = ""
)

/** 成绩实体，对应表 grade（正方成绩接口字段映射） */
@Entity(tableName = "grade")
data class GradeRecord(
    @PrimaryKey val gradeId: String = "",
    val courseName: String = "",
    val courseCode: String = "",
    /** 教务原始成绩文本，如 "92"、"优秀" */
    val scoreText: String = "",
    /** 百分制数值；等级制课程为 null */
    val numericScore: Double? = null,
    val credit: Double? = null,
    val gradePoint: Double? = null,
    /** 课程性质，如 必修 / 选修 */
    val courseNature: String = "",
    /** 教学班名称 */
    val teachingClass: String = "",
    /** 学年学期展示文本，如 "2026-2027 第一学期" */
    val termLabel: String = "",
    /** 正方学年（如 2026）与学期码（3/12/16），用于按学期分组 */
    val xnm: String = "",
    val xqm: String = "",
    /** 补考成绩（原始文本与百分制数值）；无补考为空 / null */
    val makeupScoreText: String = "",
    val makeupNumericScore: Double? = null,
    /** 重修成绩（原始文本与百分制数值）；无重修为空 / null */
    val retakeScoreText: String = "",
    val retakeNumericScore: Double? = null,
    val importedAt: Long = 0L
)

/** 学期与偏好配置（存 DataStore） */
data class SemesterConfig(
    val semesterName: String = "本学期",
    /** 开学第一天 00:00 的时间戳 */
    val startDateMs: Long = 0L,
    val totalWeeks: Int = 20,
    val remindEnabled: Boolean = true,
    val remindAheadMinutes: Int = 15,
    val showWeekend: Boolean = true
)

fun createEmptyCourse(defaultColor: String): Course = Course(
    courseId = "",
    courseName = "",
    teacherName = "",
    locationName = "",
    dayOfWeek = 1,
    startPeriod = 1,
    endPeriod = 2,
    startWeek = 1,
    endWeek = 16,
    weekSetText = "",
    weekType = WeekType.EVERY_WEEK,
    colorHex = defaultColor,
    remarkText = ""
)

fun createEmptyTask(nowMs: Long): CampusTaskItem = CampusTaskItem(
    taskId = "",
    taskTitle = "",
    taskKind = TaskKind.HOMEWORK,
    relatedCourseId = "",
    relatedCourseName = "",
    dueAtMs = nowMs + 24 * 60 * 60 * 1000L,
    isDone = false,
    remarkText = ""
)

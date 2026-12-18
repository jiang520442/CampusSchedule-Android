package com.example.campusschedule.util

import com.example.campusschedule.domain.AppConstants
import com.example.campusschedule.domain.GradeRules
import com.example.campusschedule.domain.ScheduleRules
import com.example.campusschedule.model.CampusTaskItem
import com.example.campusschedule.model.Course
import com.example.campusschedule.model.GradeRecord
import com.example.campusschedule.model.SemesterConfig
import com.example.campusschedule.model.TaskKind
import com.example.campusschedule.model.WeekType
import org.json.JSONArray
import org.json.JSONObject

/**
 * 备份编解码。与鸿蒙版 BackupPayload 字段保持兼容，并修复了三个已知缺陷：
 * 1) 节次上限从 10 改回 12；
 * 2) weekSetText 支持 "1-5,7-18" 区间写法并规范化为展开后的集合；
 * 3) 新增 tasks 字段（可选）：新版备份包含作业/考试，旧版备份无此字段时保留本机事项。
 */
data class BackupPayload(
    val schemaVersion: Int,
    val exportedAt: Long,
    val semesterName: String,
    val startDateMs: Long,
    val totalWeeks: Int,
    val courses: List<Course>,
    /** null 表示老备份不含事项字段 */
    val tasks: List<CampusTaskItem>?
)

const val BACKUP_SCHEMA_VERSION = 1

fun buildBackupJson(courses: List<Course>, tasks: List<CampusTaskItem>, conf: SemesterConfig): String {
    val root = JSONObject()
    root.put("schemaVersion", BACKUP_SCHEMA_VERSION)
    root.put("exportedAt", System.currentTimeMillis())
    root.put("semesterName", conf.semesterName)
    root.put("startDateMs", conf.startDateMs)
    root.put("totalWeeks", conf.totalWeeks)

    val courseArray = JSONArray()
    for (c in courses) {
        courseArray.put(JSONObject().apply {
            put("courseId", c.courseId)
            put("courseName", c.courseName)
            put("teacherName", c.teacherName)
            put("locationName", c.locationName)
            put("dayOfWeek", c.dayOfWeek)
            put("startPeriod", c.startPeriod)
            put("endPeriod", c.endPeriod)
            put("startWeek", c.startWeek)
            put("endWeek", c.endWeek)
            put("weekSetText", c.weekSetText)
            put("weekType", c.weekType)
            put("colorHex", c.colorHex)
            put("remarkText", c.remarkText)
        })
    }
    root.put("courses", courseArray)

    val taskArray = JSONArray()
    for (t in tasks) {
        taskArray.put(JSONObject().apply {
            put("taskId", t.taskId)
            put("taskTitle", t.taskTitle)
            put("taskKind", t.taskKind)
            put("relatedCourseId", t.relatedCourseId)
            put("relatedCourseName", t.relatedCourseName)
            put("dueAtMs", t.dueAtMs)
            put("isDone", t.isDone)
            put("remarkText", t.remarkText)
        })
    }
    root.put("tasks", taskArray)
    return root.toString(2)
}

private fun normalizeCourse(raw: JSONObject, fallbackColor: String): Course {
    val rawId = raw.optString("courseId", "").trim()
    val id = if (rawId.isNotEmpty()) rawId
    else "imp_${System.currentTimeMillis()}_${(10000..99999).random()}"

    var day = raw.optInt("dayOfWeek", 1).coerceIn(1, 7)
    var startPeriod = raw.optInt("startPeriod", 1).coerceIn(1, AppConstants.PERIODS_PER_DAY)
    var endPeriod = raw.optInt("endPeriod", startPeriod).coerceIn(1, AppConstants.PERIODS_PER_DAY)
    if (endPeriod < startPeriod) endPeriod = startPeriod
    var startWeek = raw.optInt("startWeek", 1).coerceAtLeast(1)
    var endWeek = raw.optInt("endWeek", 16).coerceAtLeast(startWeek)
    var weekSetText = raw.optString("weekSetText", "")
    if (weekSetText.isNotBlank()) {
        val weeks = ScheduleRules.parseWeekSetText(weekSetText)
        if (weeks.isNotEmpty()) {
            startWeek = weeks.first()
            endWeek = weeks.last()
            weekSetText = weeks.joinToString(",")
        } else {
            weekSetText = ""
        }
    }
    val weekType = when (raw.optInt("weekType", WeekType.EVERY_WEEK)) {
        WeekType.ODD_WEEK -> WeekType.ODD_WEEK
        WeekType.EVEN_WEEK -> WeekType.EVEN_WEEK
        else -> WeekType.EVERY_WEEK
    }
    val color = raw.optString("colorHex", "").ifBlank { fallbackColor }
    val name = raw.optString("courseName", "").ifBlank { "未命名课程" }
    return Course(
        courseId = id,
        courseName = name,
        teacherName = raw.optString("teacherName", ""),
        locationName = raw.optString("locationName", ""),
        dayOfWeek = day,
        startPeriod = startPeriod,
        endPeriod = endPeriod,
        startWeek = startWeek,
        endWeek = endWeek,
        weekSetText = weekSetText,
        weekType = weekType,
        colorHex = color,
        remarkText = raw.optString("remarkText", "")
    )
}

private fun normalizeTask(raw: JSONObject, index: Int): CampusTaskItem {
    val rawId = raw.optString("taskId", "").trim()
    val id = if (rawId.isNotEmpty()) rawId
    else "task_imp_${System.currentTimeMillis()}_${index}_${(100..999).random()}"
    return CampusTaskItem(
        taskId = id,
        taskTitle = raw.optString("taskTitle", "").ifBlank { "未命名事项" },
        taskKind = if (raw.optInt("taskKind", TaskKind.HOMEWORK) == TaskKind.EXAM) TaskKind.EXAM else TaskKind.HOMEWORK,
        relatedCourseId = raw.optString("relatedCourseId", ""),
        relatedCourseName = raw.optString("relatedCourseName", ""),
        dueAtMs = raw.optLong("dueAtMs", System.currentTimeMillis()),
        isDone = raw.optBoolean("isDone", false),
        remarkText = raw.optString("remarkText", "")
    )
}

/** 解析备份文本；不合法返回 null。字段越界会被夹紧而不是整包拒绝 */
fun parseBackupJson(text: String, fallbackColor: String): BackupPayload? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null
    val root = try {
        JSONObject(trimmed)
    } catch (e: Exception) {
        return null
    }
    val courseArray = root.optJSONArray("courses") ?: return null
    val courses = mutableListOf<Course>()
    for (i in 0 until courseArray.length()) {
        val item = courseArray.optJSONObject(i) ?: continue
        courses.add(normalizeCourse(item, fallbackColor))
    }
    val tasks: List<CampusTaskItem>? = if (root.has("tasks") && !root.isNull("tasks")) {
        val taskArray = root.optJSONArray("tasks") ?: JSONArray()
        val list = mutableListOf<CampusTaskItem>()
        for (i in 0 until taskArray.length()) {
            val item = taskArray.optJSONObject(i) ?: continue
            list.add(normalizeTask(item, i))
        }
        list
    } else {
        null
    }
    return BackupPayload(
        schemaVersion = root.optInt("schemaVersion", BACKUP_SCHEMA_VERSION),
        exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
        semesterName = root.optString("semesterName", "导入学期"),
        startDateMs = root.optLong("startDateMs", System.currentTimeMillis()),
        totalWeeks = root.optInt("totalWeeks", 20).coerceIn(1, 30),
        courses = courses,
        tasks = tasks
    )
}

/* ------------------------------- 成绩备份 ------------------------------- */

const val GRADE_BACKUP_TYPE = "grade_backup"

data class GradeBackupPayload(
    val schemaVersion: Int,
    val exportedAt: Long,
    val semesterName: String,
    val grades: List<GradeRecord>
)

fun buildGradeBackupJson(grades: List<GradeRecord>, semesterName: String): String {
    val root = JSONObject()
    root.put("schemaVersion", BACKUP_SCHEMA_VERSION)
    root.put("type", GRADE_BACKUP_TYPE)
    root.put("exportedAt", System.currentTimeMillis())
    root.put("semesterName", semesterName)
    val array = JSONArray()
    for (g in grades) {
        array.put(JSONObject().apply {
            put("gradeId", g.gradeId)
            put("courseName", g.courseName)
            put("courseCode", g.courseCode)
            put("scoreText", g.scoreText)
            put("numericScore", g.numericScore)
            put("credit", g.credit)
            put("gradePoint", g.gradePoint)
            put("courseNature", g.courseNature)
            put("teachingClass", g.teachingClass)
            put("termLabel", g.termLabel)
            put("importedAt", g.importedAt)
        })
    }
    root.put("grades", array)
    return root.toString(2)
}

private fun optNullableDouble(raw: JSONObject, key: String): Double? {
    if (!raw.has(key) || raw.isNull(key)) return null
    val text = raw.optString(key, "").trim()
    if (text.isEmpty() || text.equals("null", ignoreCase = true)) return null
    return text.toDoubleOrNull()
}

private fun normalizeGrade(raw: JSONObject, index: Int): GradeRecord? {
    val name = raw.optString("courseName", "").trim()
    if (name.isEmpty()) return null
    val scoreText = raw.optString("scoreText", "").trim()
    val numeric = optNullableDouble(raw, "numericScore") ?: GradeRules.parseNumericScore(scoreText)
    val rawId = raw.optString("gradeId", "").trim()
    val id = rawId.ifEmpty { "grade_imp_${System.currentTimeMillis()}_${index}_${(100..999).random()}" }
    return GradeRecord(
        gradeId = id,
        courseName = name,
        courseCode = raw.optString("courseCode", "").trim(),
        scoreText = scoreText.ifEmpty { numeric?.let { GradeRules.formatNumber(it) } ?: "" },
        numericScore = numeric,
        credit = optNullableDouble(raw, "credit"),
        gradePoint = optNullableDouble(raw, "gradePoint"),
        courseNature = raw.optString("courseNature", "").trim(),
        teachingClass = raw.optString("teachingClass", "").trim(),
        termLabel = raw.optString("termLabel", "").trim(),
        importedAt = raw.optLong("importedAt", System.currentTimeMillis())
    )
}

/** 解析成绩备份；结构不对返回 null，空成绩列表合法 */
fun parseGradeBackupJson(text: String): GradeBackupPayload? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null
    val root = try {
        JSONObject(trimmed)
    } catch (e: Exception) {
        return null
    }
    val array = root.optJSONArray("grades") ?: return null
    val grades = mutableListOf<GradeRecord>()
    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        normalizeGrade(item, i)?.let { grades.add(it) }
    }
    return GradeBackupPayload(
        schemaVersion = root.optInt("schemaVersion", BACKUP_SCHEMA_VERSION),
        exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
        semesterName = root.optString("semesterName", "成绩"),
        grades = grades
    )
}

/** 识别 JSON 属于课表备份还是成绩备份：优先按顶层字段判断，避免两类文件混导 */
fun detectBackupKind(text: String): String? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null
    val root = try {
        JSONObject(trimmed)
    } catch (e: Exception) {
        return null
    }
    val type = root.optString("type", "")
    return when {
        type == GRADE_BACKUP_TYPE || root.has("grades") -> "grade"
        root.has("courses") -> "schedule"
        else -> null
    }
}

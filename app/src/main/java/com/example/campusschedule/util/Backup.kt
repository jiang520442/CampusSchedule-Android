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
 * 统一备份编解码：
 * 一份 JSON 可同时包含 课表(courses)、事项(tasks)、成绩(grades) 与 学期配置(semesterName/startDateMs/totalWeeks)。
 *
 * 导入时按「文件里实际包含的字段」自动识别并分别替换：
 * - 只有 grades → 只导入成绩，不影响课表/事项/配置；
 * - 只有 courses（可带 tasks/配置）→ 导入课表与配置（含 tasks 时一并导入），成绩保持不变；
 * - courses + grades 都有 → 全部导入；
 * - 兼容旧版课表备份（无 grades）与旧版成绩备份（仅有 grades）。
 *
 * 与鸿蒙版课表备份字段保持兼容，并修复/扩展了：
 * 1) 节次上限从 10 改回 12；
 * 2) weekSetText 支持 "1-5,7-18" 区间写法并规范化为展开后的集合；
 * 3) tasks 可选：无该字段时保留本机事项；
 * 4) grades 可选：无该字段时保留本机成绩。
 */
data class BackupPayload(
    val schemaVersion: Int,
    val exportedAt: Long,
    /** null 表示文件不含该配置项，不改本机设置 */
    val semesterName: String?,
    val startDateMs: Long?,
    val totalWeeks: Int?,
    /** null 表示文件不含课表部分；空列表表示清空课表 */
    val courses: List<Course>?,
    /** null 表示文件不含事项部分；空列表表示清空事项 */
    val tasks: List<CampusTaskItem>?,
    /** null 表示文件不含成绩部分；空列表表示清空成绩 */
    val grades: List<GradeRecord>?
) {
    val hasCourses: Boolean get() = courses != null
    val hasGrades: Boolean get() = grades != null
    val hasTasks: Boolean get() = tasks != null
    val hasConfig: Boolean get() = semesterName != null || startDateMs != null || totalWeeks != null
    val hasAnything: Boolean get() = hasCourses || hasGrades || hasTasks
}

const val BACKUP_SCHEMA_VERSION = 1
const val FULL_BACKUP_TYPE = "full_backup"

fun buildBackupJson(
    courses: List<Course>,
    tasks: List<CampusTaskItem>,
    grades: List<GradeRecord>,
    conf: SemesterConfig
): String {
    val root = JSONObject()
    root.put("schemaVersion", BACKUP_SCHEMA_VERSION)
    root.put("type", FULL_BACKUP_TYPE)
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

    val gradeArray = JSONArray()
    for (g in grades) {
        gradeArray.put(JSONObject().apply {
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
            put("xnm", g.xnm)
            put("xqm", g.xqm)
            put("makeupScoreText", g.makeupScoreText)
            put("makeupNumericScore", g.makeupNumericScore)
            put("retakeScoreText", g.retakeScoreText)
            put("retakeNumericScore", g.retakeNumericScore)
            put("importedAt", g.importedAt)
        })
    }
    root.put("grades", gradeArray)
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
    val xnm = raw.optString("xnm", "").trim()
    val xqm = raw.optString("xqm", "").trim()
    val termLabel = raw.optString("termLabel", "").trim().ifEmpty { GradeRules.termLabel(xnm, xqm) }
    val makeupText = raw.optString("makeupScoreText", "").trim()
    val retakeText = raw.optString("retakeScoreText", "").trim()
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
        termLabel = termLabel,
        xnm = xnm,
        xqm = xqm,
        makeupScoreText = makeupText,
        makeupNumericScore = optNullableDouble(raw, "makeupNumericScore")
            ?: GradeRules.parseNumericScore(makeupText),
        retakeScoreText = retakeText,
        retakeNumericScore = optNullableDouble(raw, "retakeNumericScore")
            ?: GradeRules.parseNumericScore(retakeText),
        importedAt = raw.optLong("importedAt", System.currentTimeMillis())
    )
}

/**
 * 统一解析任意备份文本（完整备份 / 旧课表备份 / 旧成绩备份 / 单独成绩 JSON / 单独课表 JSON）。
 * 无法识别（非 JSON 或不含 courses/tasks/grades 任一数组）返回 null；字段越界会被夹紧而不是整包拒绝。
 */
fun parseBackupJson(text: String, fallbackColor: String): BackupPayload? {
    val trimmed = text.trim().removePrefix("\uFEFF")
    if (trimmed.isEmpty()) return null
    val root = try {
        JSONObject(trimmed)
    } catch (e: Exception) {
        return null
    }

    var courses: List<Course>? = null
    if (root.has("courses") && !root.isNull("courses")) {
        val array = root.optJSONArray("courses") ?: return null
        val list = mutableListOf<Course>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            list.add(normalizeCourse(item, fallbackColor))
        }
        courses = list
    }

    var tasks: List<CampusTaskItem>? = null
    if (root.has("tasks") && !root.isNull("tasks")) {
        val array = root.optJSONArray("tasks") ?: return null
        val list = mutableListOf<CampusTaskItem>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            list.add(normalizeTask(item, i))
        }
        tasks = list
    }

    var grades: List<GradeRecord>? = null
    if (root.has("grades") && !root.isNull("grades")) {
        val array = root.optJSONArray("grades") ?: return null
        val list = mutableListOf<GradeRecord>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            normalizeGrade(item, i)?.let { list.add(it) }
        }
        grades = list
    }

    val semesterName = if (root.has("semesterName") && !root.isNull("semesterName")) {
        root.optString("semesterName", "").trim().ifEmpty { null }
    } else null
    val startDateMs = if (root.has("startDateMs") && !root.isNull("startDateMs")) {
        root.optLong("startDateMs", 0L).takeIf { it > 0L }
    } else null
    val totalWeeks = if (root.has("totalWeeks") && !root.isNull("totalWeeks")) {
        val w = root.optInt("totalWeeks", 0)
        if (w > 0) w.coerceIn(1, 30) else null
    } else null

    if (courses == null && tasks == null && grades == null) return null
    return BackupPayload(
        schemaVersion = root.optInt("schemaVersion", BACKUP_SCHEMA_VERSION),
        exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
        semesterName = semesterName,
        startDateMs = startDateMs,
        totalWeeks = totalWeeks,
        courses = courses,
        tasks = tasks,
        grades = grades
    )
}

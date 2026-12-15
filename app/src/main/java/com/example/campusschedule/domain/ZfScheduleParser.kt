package com.example.campusschedule.domain

import com.example.campusschedule.model.Course
import com.example.campusschedule.model.createEmptyCourse
import org.json.JSONObject

/**
 * 正方教务（jwglxt）课表解析。
 * 与鸿蒙版 ZfScheduleParser 行为一致：字段全部按可选处理，多个别名兜底，
 * 单条解析失败只跳过该条，不整体失败。
 *
 * 接口返回：POST /kbcx/xskbcx_cxXsgrkb.html → {"kbList":[...],"sjkList":[...],"xsxx":{...}}
 */
object ZfScheduleParser {

    private val WEEK_DAY_NAMES = listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")

    private fun optText(obj: JSONObject, key: String): String {
        if (!obj.has(key) || obj.isNull(key)) return ""
        return obj.optString(key, "").trim()
    }

    private fun parseDayOfWeek(raw: JSONObject): Int {
        val digit = optText(raw, "xqj")
        val parsed = digit.toIntOrNull()
        if (parsed != null && parsed in 1..7) return parsed
        val name = optText(raw, "xqjmc")
        val index = WEEK_DAY_NAMES.indexOf(name)
        return if (index >= 0) index + 1 else 0
    }

    /** "1-2" / "1-2节" / "3" → [起, 止] */
    private fun parsePeriodRange(raw: JSONObject): IntArray? {
        val jcs = optText(raw, "jcs")
        val source = if (jcs.isNotEmpty()) jcs else optText(raw, "jc")
        val cleaned = source.replace("节", "").trim()
        if (cleaned.isEmpty()) return null
        if (cleaned.contains("-")) {
            val pair = cleaned.split("-")
            if (pair.size < 2) return null
            val start = pair[0].trim().toIntOrNull() ?: return null
            val end = pair[1].trim().toIntOrNull() ?: return null
            if (end < start) return null
            return intArrayOf(start, end)
        }
        val single = cleaned.toIntOrNull() ?: return null
        return intArrayOf(single, single)
    }

    private fun pickColor(courseName: String): String {
        var hash = 0
        for (ch in courseName) hash += ch.code
        return AppConstants.COURSE_COLORS[Math.floorMod(hash, AppConstants.COURSE_COLORS.size)]
    }

    /** 解析课表 JSON；解析不到有效课程时返回 null */
    fun parseZfSchedule(jsonText: String): List<Course>? {
        if (jsonText.isBlank()) return null
        val root = try {
            JSONObject(jsonText)
        } catch (e: Exception) {
            return null
        }
        val kbList = root.optJSONArray("kbList") ?: return null
        val result = mutableListOf<Course>()
        for (index in 0 until kbList.length()) {
            val raw = kbList.optJSONObject(index) ?: continue
            val courseName = optText(raw, "kcmc")
            if (courseName.isEmpty()) continue
            val dayOfWeek = parseDayOfWeek(raw)
            if (dayOfWeek == 0) continue
            val range = parsePeriodRange(raw) ?: continue
            val zcd = optText(raw, "zcd")
            val weeks = if (zcd.isNotEmpty()) {
                ScheduleRules.parseWeekSetText(zcd)
            } else {
                ScheduleRules.parseWeekSetText(optText(raw, "qsjsz"))
            }

            var course = createEmptyCourse(pickColor(courseName))
            course = course.copy(
                courseId = "zf_${index}_${dayOfWeek}_${range[0]}",
                courseName = courseName,
                teacherName = optText(raw, "xm").ifEmpty { optText(raw, "jsxm") },
                locationName = optText(raw, "cdmc"),
                dayOfWeek = dayOfWeek,
                startPeriod = range[0],
                endPeriod = range[1]
            )
            if (weeks.isNotEmpty()) {
                course = course.copy(
                    startWeek = weeks.first(),
                    endWeek = weeks.last(),
                    weekSetText = weeks.joinToString(",")
                )
            }
            result.add(course)
        }
        return if (result.isEmpty()) null else result
    }

    /** 诊断用：取 kbList 首条的字段名，字段不符时定位真实字段 */
    fun describeZfFields(jsonText: String): String {
        return try {
            val root = JSONObject(jsonText)
            val kbList = root.optJSONArray("kbList")
            if (kbList == null || kbList.length() == 0) {
                "kbList 为空"
            } else {
                kbList.optJSONObject(0)?.keys()?.asSequence()?.joinToString(",") ?: "首条为空"
            }
        } catch (e: Exception) {
            "无法解析 JSON"
        }
    }
}

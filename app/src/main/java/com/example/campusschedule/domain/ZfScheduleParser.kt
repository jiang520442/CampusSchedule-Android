package com.example.campusschedule.domain

import com.example.campusschedule.model.Course
import com.example.campusschedule.model.WeekType
import com.example.campusschedule.model.createEmptyCourse
import org.json.JSONObject

/**
 * 正方教务（jwglxt）课表解析。
 * 字段全部按可选处理，多个别名兜底；单条解析失败只跳过该条，不整体失败。
 *
 * 接口返回：POST /kbcx/xskbcx_cxXsgrkb.html → {"kbList":[...],"sjkList":[...],"xsxx":{...}}
 */
object ZfScheduleParser {

    private const val MAX_WEEK = 30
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
        val cleaned = source.replace("节", "").replace("第", "").trim()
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

    /** 周次文案解析结果：weeks 为精确周次列表，weekType 为单双周类型 */
    private data class ParsedWeeks(val weeks: List<Int>, val weekType: Int)

    private fun keepByType(week: Int, type: Int): Boolean = when (type) {
        WeekType.ODD_WEEK -> week % 2 != 0
        WeekType.EVEN_WEEK -> week % 2 == 0
        else -> true
    }

    private fun addSegmentWeeks(cleaned: String, segType: Int, weeks: MutableSet<Int>) {
        val dash = cleaned.indexOf('-')
        if (dash >= 0) {
            val start = cleaned.substring(0, dash).trim().toIntOrNull() ?: return
            val end = cleaned.substring(dash + 1).trim().toIntOrNull() ?: return
            if (end < start) return
            for (w in start..minOf(end, MAX_WEEK)) {
                if (w >= 1 && keepByType(w, segType)) weeks.add(w)
            }
        } else {
            val single = cleaned.toIntOrNull() ?: return
            if (single in 1..MAX_WEEK && keepByType(single, segType)) weeks.add(single)
        }
    }

    /**
     * 解析正方周次文案，兼容真实教务返回的多种写法：
     * "1-16周"、"1-17周"、"10-16周(双)"、"11-15周(单)"、"第9周"、"1-6周,8周"、
     * "第1-16周"、"1~16周" 等。
     *
     * 关键点：单双周标记不能只从文本里删掉就完事，必须同时：
     * 1) 按单/双过滤出精确周次（写入 weekSetText）；
     * 2) 把单双周类型写进 weekType，否则单周课/双周课会在所有周都显示并和其它课撞格。
     */
    private fun parseWeekText(text: String): ParsedWeeks? {
        if (text.isBlank()) return null
        val normalized = text
            .replace("，", ",")
            .replace("、", ",")
            .replace("；", ",")
            .replace(";", ",")
            .replace("（", "(")
            .replace("）", ")")
        val weeks = sortedSetOf<Int>()
        // 0=未出现单双周标记；ODD/EVEN=所有带内容的段落标记一致；-1=混合或部分段落无标记
        var explicitType = 0
        var standaloneType = WeekType.EVERY_WEEK
        for (rawSeg in normalized.split(",")) {
            val seg = rawSeg.trim()
            if (seg.isEmpty()) continue
            val hasOdd = seg.contains("单")
            val hasEven = seg.contains("双")
            val segType = when {
                hasOdd && !hasEven -> WeekType.ODD_WEEK
                hasEven && !hasOdd -> WeekType.EVEN_WEEK
                else -> WeekType.EVERY_WEEK
            }
            val cleaned = seg
                .replace("第", "")
                .replace("周", "")
                .replace("(", "")
                .replace(")", "")
                .replace("单", "")
                .replace("双", "")
                .replace("~", "-")
                .replace("～", "-")
                .replace("—", "-")
                .replace("－", "-")
                .replace("至", "-")
                .trim()
            if (cleaned.isEmpty()) {
                // 独立成段的“单周/双周”作用于整个表达式
                if (segType != WeekType.EVERY_WEEK) standaloneType = segType
                continue
            }
            explicitType = when {
                segType == WeekType.EVERY_WEEK -> -1
                explicitType == 0 -> segType
                explicitType == segType -> explicitType
                else -> -1
            }
            addSegmentWeeks(cleaned, segType, weeks)
        }
        if (weeks.isEmpty()) return null
        if (standaloneType != WeekType.EVERY_WEEK) {
            weeks.removeAll { !keepByType(it, standaloneType) }
            if (weeks.isEmpty()) return null
        }
        val weekType = when {
            standaloneType != WeekType.EVERY_WEEK -> standaloneType
            explicitType == WeekType.ODD_WEEK || explicitType == WeekType.EVEN_WEEK -> explicitType
            else -> WeekType.EVERY_WEEK
        }
        return ParsedWeeks(weeks.toList(), weekType)
    }

    /** 精确周次列表 zcds（如 "10,12,14,16"） */
    private fun parsePlainWeekList(text: String): ParsedWeeks? {
        if (text.isBlank()) return null
        val weeks = sortedSetOf<Int>()
        for (seg in text.replace("，", ",").split(",")) {
            val part = seg.trim().replace("周", "").replace("(", "").replace(")", "").trim()
            if (part.isEmpty()) continue
            addSegmentWeeks(part, WeekType.EVERY_WEEK, weeks)
        }
        return if (weeks.isEmpty()) null else ParsedWeeks(weeks.toList(), WeekType.EVERY_WEEK)
    }

    /** 正方精确周次位掩码 oldzc：第 w 周 = 第 w-1 位（如 255→1-8 周，43520→10/12/14/16 周） */
    private fun parseOldZcMask(text: String): ParsedWeeks? {
        if (text.isBlank()) return null
        val mask = text.trim().toLongOrNull() ?: return null
        if (mask <= 0L) return null
        val weeks = (1..MAX_WEEK).filter { (mask shr (it - 1)) and 1L == 1L }
        if (weeks.isEmpty()) return null
        val weekType = when {
            weeks.all { it % 2 != 0 } -> WeekType.ODD_WEEK
            weeks.all { it % 2 == 0 } -> WeekType.EVEN_WEEK
            else -> WeekType.EVERY_WEEK
        }
        return ParsedWeeks(weeks, weekType)
    }

    private fun parseZfWeeks(raw: JSONObject): ParsedWeeks? {
        parseWeekText(optText(raw, "zcd"))?.let { return it }
        parsePlainWeekList(optText(raw, "zcds"))?.let { return it }
        parseOldZcMask(optText(raw, "oldzc"))?.let { return it }
        // qsjsz 仅作最后兜底（部分版本实践课字段）
        return parseWeekText(optText(raw, "qsjsz"))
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
            JSONObject(jsonText.trim().removePrefix("\uFEFF"))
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
            val parsed = parseZfWeeks(raw)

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
            if (parsed != null && parsed.weeks.isNotEmpty()) {
                course = course.copy(
                    startWeek = parsed.weeks.first(),
                    endWeek = parsed.weeks.last(),
                    weekSetText = parsed.weeks.joinToString(","),
                    weekType = parsed.weekType
                )
            }
            result.add(course)
        }
        return if (result.isEmpty()) null else result
    }

    /** 诊断用：课表前几行的 课程/周次，便于核对单双周解析是否正确 */
    fun describeWeekSamples(jsonText: String, limit: Int = 8): String {
        return try {
            val root = JSONObject(jsonText.trim().removePrefix("\uFEFF"))
            val kbList = root.optJSONArray("kbList") ?: return "kbList 为空"
            val samples = mutableListOf<String>()
            for (i in 0 until minOf(kbList.length(), limit)) {
                val raw = kbList.optJSONObject(i) ?: continue
                val name = optText(raw, "kcmc").take(10)
                val zcd = optText(raw, "zcd")
                samples.add("$name[$zcd]")
            }
            samples.joinToString("; ")
        } catch (e: Exception) {
            "无法解析 JSON"
        }
    }

    /** 诊断用：取 kbList 首条的字段名，字段不符时定位真实字段 */
    fun describeZfFields(jsonText: String): String {
        return try {
            val root = JSONObject(jsonText.trim().removePrefix("\uFEFF"))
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

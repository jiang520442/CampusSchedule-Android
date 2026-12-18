package com.example.campusschedule.domain

import com.example.campusschedule.model.GradeRecord
import org.json.JSONObject

/**
 * 正方教务（jwglxt）本学期成绩解析。
 *
 * 接口：POST /cjcx/cjcx_cxXsgrcj.html?doType=query&gnmkdm=N305005
 * 返回：{"items":[{"kcmc":"课程名","kch":"课号","xf":"3.0","cj":"92","bfzcj":"92","jd":"3.8",
 *        "kcxzmc":"必修","jxbmc":"教学班","xnm":"2026","xqm":"3",...}],"totalResult":[...]}
 * 字段全部按可选处理，多个别名兜底；单条解析失败只跳过该条。
 */
object ZfGradeParser {

    private fun optText(obj: JSONObject, key: String): String {
        if (!obj.has(key) || obj.isNull(key)) return ""
        val raw = obj.optString(key, "").trim()
        return if (raw.equals("null", ignoreCase = true)) "" else raw
    }

    private fun optDouble(obj: JSONObject, key: String): Double? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val raw = obj.optString(key, "").trim()
        if (raw.isEmpty() || raw.equals("null", ignoreCase = true)) return null
        return raw.toDoubleOrNull()
    }

    private fun extractItems(root: JSONObject): Pair<Boolean, org.json.JSONArray?> {
        val items = root.optJSONArray("items")
        if (items != null) return true to items
        // 正方无成绩时可能返回仅含 totalResult/queryModel 的空 DataTables 结构，视为 0 条
        if (root.has("totalResult") || root.has("queryModel")) {
            return true to null
        }
        return false to null
    }

    /** 解析成绩 JSON；结构不对（如未登录返回 HTML / 缺少 items）返回 null；无成绩返回空列表 */
    fun parseZfGrades(jsonText: String, xnm: String = "", xqm: String = ""): List<GradeRecord>? {
        val cleaned = jsonText.trim().removePrefix("\uFEFF")
        if (cleaned.isBlank()) return null
        val root = try {
            JSONObject(cleaned)
        } catch (e: Exception) {
            return null
        }
        val (valid, items) = extractItems(root)
        if (!valid) return null
        if (items == null || items.length() == 0) return emptyList()

        val now = System.currentTimeMillis()
        val result = mutableListOf<GradeRecord>()
        for (index in 0 until items.length()) {
            val raw = items.optJSONObject(index) ?: continue
            val courseName = optText(raw, "kcmc").ifEmpty { optText(raw, "kcname") }
            if (courseName.isEmpty()) continue

            val cjText = optText(raw, "cj")
            val bfzcjText = optText(raw, "bfzcj")
            val rawScore = cjText.ifEmpty { bfzcjText }.ifEmpty { optText(raw, "xmcj") }
            val numeric = optDouble(raw, "bfzcj")
                ?: optDouble(raw, "numericScore")
                ?: GradeRules.parseNumericScore(rawScore)
            val scoreText = rawScore.ifEmpty { numeric?.let { GradeRules.formatNumber(it) } ?: "" }

            val courseCode = optText(raw, "kch").ifEmpty { optText(raw, "courseCode") }
            val itemXnm = optText(raw, "xnm").ifEmpty { xnm }
            val itemXqm = optText(raw, "xqm").ifEmpty { xqm }
            val termLabel = GradeRules.termLabel(
                itemXnm,
                itemXqm,
                optText(raw, "xnmc"),
                optText(raw, "xqmmc")
            )
            val teachingClass = optText(raw, "jxbmc").ifEmpty { optText(raw, "jxb_id") }
            val idSuffix = courseCode.ifEmpty { courseName.hashCode().toString() }
            val indexKey = index.toString().padStart(3, '0')
            result.add(
                GradeRecord(
                    gradeId = "zf_${itemXnm}_${itemXqm}_${indexKey}_$idSuffix",
                    courseName = courseName,
                    courseCode = courseCode,
                    scoreText = scoreText,
                    numericScore = numeric,
                    credit = optDouble(raw, "xf") ?: optDouble(raw, "credit"),
                    gradePoint = optDouble(raw, "jd") ?: optDouble(raw, "gradePoint"),
                    courseNature = optText(raw, "kcxzmc").ifEmpty { optText(raw, "kcxzmc_mc") },
                    teachingClass = teachingClass,
                    termLabel = termLabel,
                    importedAt = now
                )
            )
        }
        return result
    }

    /** 诊断用：字段不符时展示 items 首条字段名 / 顶层字段 */
    fun describeZfFields(jsonText: String): String {
        val cleaned = jsonText.trim().removePrefix("\uFEFF")
        return try {
            val root = JSONObject(cleaned)
            val items = root.optJSONArray("items")
            if (items == null) {
                "无 items；顶层字段: " + root.keys().asSequence().joinToString(",")
            } else if (items.length() == 0) {
                "items 为空（本学期暂无成绩记录）"
            } else {
                items.optJSONObject(0)?.keys()?.asSequence()?.joinToString(",") ?: "items[0] 为空"
            }
        } catch (e: Exception) {
            val head = cleaned.take(40).replace("\n", " ")
            if (head.startsWith("<")) "返回的不是 JSON（可能是登录页）: $head"
            else "无法解析 JSON: $head"
        }
    }
}

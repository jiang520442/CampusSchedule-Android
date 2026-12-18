package com.example.campusschedule.domain

import com.example.campusschedule.model.GradeRecord
import org.json.JSONObject

/**
 * 正方教务（jwglxt）成绩解析。
 *
 * 接口：POST /cjcx/cjcx_cxXsgrcj.html?doType=query&gnmkdm=N305005
 * 返回：{"items":[{"kcmc":"课程名","kch":"课号","xf":"3.0","cj":"92","bfzcj":"92","jd":"3.8",
 *        "kcxzmc":"必修","jxbmc":"教学班","xnm":"2026","xqm":"3","bkcj":"补考成绩","cxcj":"重修成绩",...}]}
 * 字段全部按可选处理，多个别名兜底；单条解析失败只跳过该条。
 */
object ZfGradeParser {

    /** 补考成绩字段别名（正方常见 bkcj，部分版本为 bcj / bkzcj） */
    private val MAKEUP_KEYS = listOf("bkcj", "bcj", "bkzcj", "bkcjStr", "makeupScore", "makeupCj", "cj_bk")

    /** 重修成绩字段别名（正方常见 cxcj，部分版本为 xccj / cxzcj） */
    private val RETAKE_KEYS = listOf("cxcj", "xccj", "cxzcj", "cxcjStr", "retakeScore", "retakeCj", "cj_cx")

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

    /** 补考/重修等附加成绩：空值、占位符、默认 0 视为没有 */
    private fun firstScore(obj: JSONObject, keys: List<String>): String {
        for (key in keys) {
            val text = optText(obj, key)
            if (text.isEmpty()) continue
            if (text == "-" || text == "--" || text == "—" || text == "无") continue
            val numeric = GradeRules.parseNumericScore(text)
            if (numeric != null && numeric == 0.0) continue
            return text
        }
        return ""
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

    /** 解析单个学期的成绩 JSON；结构不对（如未登录返回 HTML / 缺少 items）返回 null；无成绩返回空列表 */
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
            val parsedFromText = GradeRules.parseNumericScore(rawScore)
            // 文本制成绩（优秀/良好/合格…）按文本分类，不拿 bfzcj 里折算的 95/85 当百分制
            val numeric = if (rawScore.isNotBlank() && parsedFromText == null) {
                null
            } else {
                optDouble(raw, "bfzcj")
                    ?: optDouble(raw, "numericScore")
                    ?: parsedFromText
            }
            val scoreText = rawScore.ifEmpty { numeric?.let { GradeRules.formatNumber(it) } ?: "" }

            val makeupText = firstScore(raw, MAKEUP_KEYS)
            val retakeText = firstScore(raw, RETAKE_KEYS)
            val makeupNumeric = GradeRules.parseNumericScore(makeupText)
            val retakeNumeric = GradeRules.parseNumericScore(retakeText)

            val courseCode = optText(raw, "kch").ifEmpty { optText(raw, "courseCode") }
            val itemXnm = optText(raw, "xnm").ifEmpty { xnm }
            val itemXqm = optText(raw, "xqm").ifEmpty { xqm }
            val derivedLabel = GradeRules.termLabel(itemXnm, itemXqm)
            val termLabel = if (derivedLabel.isNotBlank()) derivedLabel else {
                listOf(optText(raw, "xnmmc"), optText(raw, "xqmmc"))
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
            }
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
                    xnm = itemXnm,
                    xqm = itemXqm,
                    makeupScoreText = makeupText,
                    makeupNumericScore = makeupNumeric,
                    retakeScoreText = retakeText,
                    retakeNumericScore = retakeNumeric,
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
                "items 为空（该学期暂无成绩记录）"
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

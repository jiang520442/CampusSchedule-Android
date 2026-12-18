package com.example.campusschedule.domain

import com.example.campusschedule.model.GradeLevel
import com.example.campusschedule.model.GradeRecord
import java.util.Locale

/**
 * 成绩等级与统计规则（纯 Kotlin，不依赖 Android API）：
 * - 百分制：< 60 不及格；[60, 80) 良好；[80, 100] 优秀
 * - 五级制 / 二级制文本：优秀→优秀；良好/中等/及格/合格/通过→良好；
 *   不及格/不合格/不通过→不及格；其余（缓考、缺考等）→未评定
 * - 平均分只统计有百分制数值的成绩；有学分时按学分加权，否则为简单平均
 */
object GradeRules {

    fun levelLabel(level: String): String = when (level) {
        GradeLevel.EXCELLENT -> "优秀"
        GradeLevel.GOOD -> "良好"
        GradeLevel.FAIL -> "不及格"
        else -> "未评定"
    }

    /** 从成绩文本解析百分制数值；"优秀"、"合格" 等文本返回 null */
    fun parseNumericScore(text: String): Double? {
        val cleaned = text.trim().replace("分", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()
    }

    fun numericOf(record: GradeRecord): Double? {
        record.numericScore?.let { return it }
        return parseNumericScore(record.scoreText)
    }

    fun levelOf(record: GradeRecord): String {
        val numeric = numericOf(record)
        if (numeric != null) {
            return when {
                numeric < 60.0 -> GradeLevel.FAIL
                numeric < 80.0 -> GradeLevel.GOOD
                numeric <= 100.0 -> GradeLevel.EXCELLENT
                else -> GradeLevel.EXCELLENT
            }
        }
        val text = record.scoreText.trim()
        if (text.isEmpty()) return GradeLevel.UNKNOWN
        return when (text) {
            "优秀", "优" -> GradeLevel.EXCELLENT
            "良好", "良", "中等", "中", "及格", "合格", "通过" -> GradeLevel.GOOD
            "不及格", "不合格", "不通过" -> GradeLevel.FAIL
            else -> GradeLevel.UNKNOWN
        }
    }

    fun scoreDisplay(record: GradeRecord): String {
        if (record.scoreText.isNotBlank()) return record.scoreText.trim()
        return numericOf(record)?.let { formatNumber(it) } ?: "—"
    }

    fun formatNumber(value: Double): String {
        val rounded = Math.round(value * 100.0) / 100.0
        return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString()
        else String.format(Locale.CHINA, "%.2f", rounded).trimEnd('0').trimEnd('.')
    }

    /** 总学分（有学分的课程合计） */
    fun totalCredits(grades: List<GradeRecord>): Double =
        grades.mapNotNull { it.credit }.sum()

    /** 平均分：仅统计有百分制数值的成绩；有学分时学分加权，否则简单平均 */
    fun averageScore(grades: List<GradeRecord>): Double? {
        val numeric = grades.mapNotNull { record ->
            numericOf(record)?.let { score -> record to score }
        }
        if (numeric.isEmpty()) return null
        val weighted = numeric.filter { (record, _) -> (record.credit ?: 0.0) > 0.0 }
        if (weighted.isNotEmpty() && weighted.size == numeric.size) {
            val creditSum = weighted.sumOf { (record, _) -> record.credit ?: 0.0 }
            if (creditSum > 0.0) {
                return weighted.sumOf { (record, score) -> score * (record.credit ?: 0.0) } / creditSum
            }
        }
        return numeric.sumOf { (_, score) -> score } / numeric.size
    }

    /** 把正方 xnm/xqm 转为展示文本，如 "2026-2027 第一学期" */
    fun termLabel(xnm: String, xqm: String, xnmc: String = "", xqmmc: String = ""): String {
        val yearText = xnmc.ifBlank {
            val year = xnm.trim().toIntOrNull()
            if (year != null) "$year-${year + 1}" else xnm.trim()
        }
        val termText = xqmmc.ifBlank {
            when (xqm.trim()) {
                "3", "1" -> "第一学期"
                "12", "2" -> "第二学期"
                "16" -> "第三学期"
                else -> if (xqm.isNotBlank()) "第${xqm.trim()}学期" else ""
            }
        }
        return listOf(yearText, termText).filter { it.isNotBlank() }.joinToString(" ")
    }
}

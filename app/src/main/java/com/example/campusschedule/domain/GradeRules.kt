package com.example.campusschedule.domain

import com.example.campusschedule.model.GradeLevel
import com.example.campusschedule.model.GradeRecord
import java.util.Locale

/**
 * 成绩等级与统计规则（纯 Kotlin，不依赖 Android API）：
 * - 百分制：< 60 不及格；[60, 80) 良好；[80, 100] 优秀
 * - 五级制 / 二级制文本：优秀→优秀；良好/中等/及格/合格/通过→良好；
 *   不及格/不合格/不通过→不及格；其余（缓考、缺考等）→未评定
 * - 同一门课有原成绩、补考成绩、重修成绩时，取等级最高的一次作为有效成绩：
 *   原成绩不及格但补考/重修及格的，按及格后的成绩计算等级与平均分，并保留原始成绩展示
 * - 平均分只统计有效成绩中带百分制数值的记录；有学分时按学分加权，否则为简单平均
 * - 按学年学期分组：xnm/xqm 存在时以二者为准，否则按 termLabel 兜底
 */
object GradeRules {

    /** 一次有效成绩（原成绩 / 补考 / 重修 中最好的一次） */
    data class EffectiveGrade(
        val scoreText: String,
        val numericScore: Double?,
        val level: String,
        /** null=原成绩；"补考"=采用补考成绩；"重修"=采用重修成绩 */
        val source: String?
    )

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

    private fun levelOfRaw(text: String, numeric: Double?): String {
        if (numeric != null) {
            return when {
                numeric < 60.0 -> GradeLevel.FAIL
                numeric < 80.0 -> GradeLevel.GOOD
                else -> GradeLevel.EXCELLENT
            }
        }
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return GradeLevel.UNKNOWN
        return when (cleaned) {
            "优秀", "优" -> GradeLevel.EXCELLENT
            "良好", "良", "中等", "中", "及格", "合格", "通过" -> GradeLevel.GOOD
            "不及格", "不合格", "不通过" -> GradeLevel.FAIL
            else -> GradeLevel.UNKNOWN
        }
    }

    private fun levelRank(level: String): Int = when (level) {
        GradeLevel.EXCELLENT -> 4
        GradeLevel.GOOD -> 3
        GradeLevel.FAIL -> 0
        // 缓考/旷考等未评定结果不覆盖已有的不及格或更高成绩
        else -> -1
    }

    private fun toEffective(score: String, numeric: Double?, source: String?): EffectiveGrade {
        val cleaned = score.trim()
        val parsedNumeric = numeric ?: parseNumericScore(cleaned)
        return EffectiveGrade(
            scoreText = cleaned,
            numericScore = parsedNumeric,
            level = levelOfRaw(cleaned, parsedNumeric),
            source = source
        )
    }

    /** 取原成绩 / 补考成绩 / 重修成绩中等级最高的一次；同等级优先保留原成绩或更高分数 */
    fun effectiveOf(record: GradeRecord): EffectiveGrade {
        val primary = toEffective(record.scoreText, record.numericScore, null)
        val attempts = mutableListOf(primary)
        if (record.makeupScoreText.isNotBlank()) {
            attempts.add(toEffective(record.makeupScoreText, record.makeupNumericScore, "补考"))
        }
        if (record.retakeScoreText.isNotBlank()) {
            attempts.add(toEffective(record.retakeScoreText, record.retakeNumericScore, "重修"))
        }
        var best = primary
        var bestRank = levelRank(primary.level)
        for (attempt in attempts.drop(1)) {
            val rank = levelRank(attempt.level)
            val better = when {
                rank > bestRank -> true
                rank < bestRank -> false
                else -> {
                    val an = attempt.numericScore
                    val bn = best.numericScore
                    if (an != null && bn != null) an > bn else false
                }
            }
            if (better) {
                best = attempt
                bestRank = rank
            }
        }
        return best
    }

    fun levelOf(record: GradeRecord): String = effectiveOf(record).level

    fun scoreDisplay(record: GradeRecord): String {
        val effective = effectiveOf(record)
        return effective.scoreText.ifBlank {
            effective.numericScore?.let { formatNumber(it) } ?: "—"
        }
    }

    /** 有效成绩来源："补考" / "重修"；原成绩有效返回 null */
    fun effectiveSource(record: GradeRecord): String? = effectiveOf(record).source

    /** 原成绩 + 补考/重修记录说明；无补考/重修时返回 null */
    fun attemptNote(record: GradeRecord): String? {
        if (record.makeupScoreText.isBlank() && record.retakeScoreText.isBlank()) return null
        val parts = mutableListOf<String>()
        val primaryText = record.scoreText.trim().ifEmpty {
            numericOf(record)?.let { formatNumber(it) } ?: ""
        }
        if (primaryText.isNotEmpty()) parts.add("初修 $primaryText")
        if (record.makeupScoreText.isNotBlank()) parts.add("补考 ${record.makeupScoreText.trim()}")
        if (record.retakeScoreText.isNotBlank()) parts.add("重修 ${record.retakeScoreText.trim()}")
        return parts.joinToString(" · ").ifEmpty { null }
    }

    fun hasExtraAttempt(record: GradeRecord): Boolean =
        record.makeupScoreText.isNotBlank() || record.retakeScoreText.isNotBlank()

    fun formatNumber(value: Double): String {
        val rounded = Math.round(value * 100.0) / 100.0
        return if (rounded == rounded.toLong().toDouble()) rounded.toLong().toString()
        else String.format(Locale.ROOT, "%.2f", rounded).trimEnd('0').trimEnd('.')
    }

    /** 总学分（有学分的课程合计） */
    fun totalCredits(grades: List<GradeRecord>): Double =
        grades.mapNotNull { it.credit }.sum()

    /** 平均分：按有效成绩统计，仅统计有百分制数值的成绩；有学分时学分加权，否则简单平均 */
    fun averageScore(grades: List<GradeRecord>): Double? {
        val numeric = grades.mapNotNull { record ->
            effectiveOf(record).numericScore?.let { score -> record to score }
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

    /** 学期分组 key：优先 xnm_xqm，缺失时退化为 termLabel */
    fun termKey(record: GradeRecord): String {
        val xnm = record.xnm.trim()
        val xqm = record.xqm.trim()
        return if (xnm.isNotEmpty() || xqm.isNotEmpty()) "$xnm-$xqm"
        else "label-${record.termLabel.trim().ifEmpty { "未标学期" }}"
    }

    fun termLabelOf(record: GradeRecord): String {
        val label = record.termLabel.trim()
        if (label.isNotEmpty()) return label
        val derived = termLabel(record.xnm, record.xqm)
        return derived.ifBlank { "未标学期" }
    }

    /** 学期排序权重：学年越大越新；同一学年内 第三学期 > 第二学期 > 第一学期 */
    fun termSortOrder(record: GradeRecord): Long {
        val year = record.xnm.trim().toIntOrNull()
            ?: Regex("(\\d{4})").find(record.termLabel)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: 0
        val termWeight = when (record.xqm.trim()) {
            "3", "1" -> 1
            "12", "2" -> 2
            "16" -> 3
            else -> when {
                record.termLabel.contains("第三") || record.termLabel.contains("小学期") -> 3
                record.termLabel.contains("第二") || record.termLabel.contains("2学期") -> 2
                record.termLabel.contains("第一") || record.termLabel.contains("1学期") -> 1
                else -> 0
            }
        }
        return year.toLong() * 10L + termWeight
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

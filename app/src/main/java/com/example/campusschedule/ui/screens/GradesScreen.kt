package com.example.campusschedule.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campusschedule.domain.GradeRules
import com.example.campusschedule.model.GradeLevel
import com.example.campusschedule.model.GradeRecord
import com.example.campusschedule.model.SemesterConfig
import com.example.campusschedule.ui.AppViewModel
import com.example.campusschedule.ui.components.EmptyStateCard
import com.example.campusschedule.ui.components.DockSpacer
import com.example.campusschedule.ui.components.PressSpec
import com.example.campusschedule.ui.components.OriginHeader
import com.example.campusschedule.ui.components.SegmentedControl
import com.example.campusschedule.ui.components.SoftTag
import com.example.campusschedule.ui.components.pressScale
import com.example.campusschedule.ui.components.rememberInteraction
import com.example.campusschedule.ui.components.skinRipple
import com.example.campusschedule.ui.theme.GlassTokens
import com.example.campusschedule.ui.theme.Origin
import com.example.campusschedule.ui.theme.SkinState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private data class LevelColors(val container: Color, val content: Color)

private data class TermTab(
    val key: String,
    val label: String,
    val shortLabel: String,
    val yearLabel: String,
    val order: Long,
    val isCurrent: Boolean,
    val grades: List<GradeRecord>
)

private data class YearSection(val yearLabel: String, val terms: List<TermTab>)

private data class CurrentTerm(
    val key: String,
    val label: String,
    val shortLabel: String,
    val yearLabel: String,
    val order: Long
)

private fun yearLabelOf(xnm: String, termLabel: String): String {
    val y = xnm.trim().toIntOrNull()
    if (y != null) return "$y-${y + 1} 学年"
    val match = Regex("(\\d{4}-\\d{4})").find(termLabel)
    return if (match != null) "${match.groupValues[1]} 学年" else "其他学年"
}

private fun shortTermLabelOf(label: String): String {
    val cleaned = label.trim()
    val idx = cleaned.lastIndexOf(' ')
    val tail = if (idx >= 0 && idx < cleaned.length - 1) cleaned.substring(idx + 1) else cleaned
    return tail.ifBlank { cleaned }
}

/** 当前学年学期：优先按学期配置的开学日期推算（春季开学→上一学年第二学期，秋季→本学年第一学期），缺省按系统日期 */
private fun resolveCurrentTerm(config: SemesterConfig): CurrentTerm {
    var year: Int
    var xqm: String
    if (config.startDateMs > 0L) {
        val d = Instant.ofEpochMilli(config.startDateMs).atZone(ZoneId.systemDefault()).toLocalDate()
        if (d.monthValue <= 6) {
            year = d.year - 1
            xqm = "12"
        } else {
            year = d.year
            xqm = "3"
        }
    } else {
        val now = LocalDate.now()
        when {
            now.monthValue >= 8 -> { year = now.year; xqm = "3" }
            now.monthValue <= 1 -> { year = now.year - 1; xqm = "3" }
            else -> { year = now.year - 1; xqm = "12" }
        }
    }
    val label = GradeRules.termLabel(year.toString(), xqm)
    val weight = if (xqm == "12") 2L else 1L
    return CurrentTerm(
        key = "$year-$xqm",
        label = label,
        shortLabel = shortTermLabelOf(label),
        yearLabel = "$year-${year + 1} 学年",
        order = year.toLong() * 10L + weight
    )
}

/**
 * 生成学期列表：成绩里出现过的学期 + 永远补上当前学期（即使本学期成绩未出/为 0 条）。
 * 按新到旧排序（学年越大越新；同一学年内 第二学期 > 第一学期）。
 */
private fun buildTermTabs(grades: List<GradeRecord>, current: CurrentTerm): List<TermTab> {
    val grouped = LinkedHashMap<String, MutableList<GradeRecord>>()
    for (record in grades) {
        val key = GradeRules.termKey(record)
        grouped.getOrPut(key) { mutableListOf() }.add(record)
    }
    val tabs = grouped.map { (key, list) ->
        val sample = list.first()
        val label = GradeRules.termLabelOf(sample)
        TermTab(
            key = key,
            label = label,
            shortLabel = shortTermLabelOf(label),
            yearLabel = yearLabelOf(sample.xnm, label),
            order = GradeRules.termSortOrder(sample),
            isCurrent = false,
            grades = list
        )
    }.toMutableList()
    val existingCurrentIndex = tabs.indexOfFirst { it.key == current.key || it.label == current.label }
    if (existingCurrentIndex >= 0) {
        tabs[existingCurrentIndex] = tabs[existingCurrentIndex].copy(isCurrent = true)
    } else {
        tabs.add(
            TermTab(
                key = current.key,
                label = current.label,
                shortLabel = current.shortLabel,
                yearLabel = current.yearLabel,
                order = current.order,
                isCurrent = true,
                grades = emptyList()
            )
        )
    }
    return tabs.sortedWith(compareByDescending<TermTab> { it.order }.thenByDescending { it.label })
}

private fun levelColors(level: String): LevelColors = when (level) {
    GradeLevel.EXCELLENT -> LevelColors(Color(0xFFEAF0FF), Origin.Blue)
    GradeLevel.GOOD -> LevelColors(Color(0xFFE4F7F0), Color(0xFF0F9D7A))
    GradeLevel.FAIL -> LevelColors(Origin.DangerSoft, Origin.Danger)
    else -> LevelColors(Origin.Track, Origin.Sub)
}

@Composable
private fun GradeSummaryCard(
    grades: List<GradeRecord>,
    termText: String
) {
    val average = GradeRules.averageScore(grades)
    val totalCredits = GradeRules.totalCredits(grades)
    val excellent = grades.count { GradeRules.levelOf(it) == GradeLevel.EXCELLENT }
    val good = grades.count { GradeRules.levelOf(it) == GradeLevel.GOOD }
    val fail = grades.count { GradeRules.levelOf(it) == GradeLevel.FAIL }
    val unknown = grades.count { GradeRules.levelOf(it) == GradeLevel.UNKNOWN }

    val glass = SkinState.isGlass
    val summaryShape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(summaryShape)
            .background(Brush.linearGradient(listOf(Origin.Blue, Color(0xFF72A3FF))))
            .then(if (glass) Modifier.border(1.dp, Color.White.copy(alpha = 0.42f), summaryShape) else Modifier)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "平均分",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.86f)
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = average?.let { GradeRules.formatNumber(it) } ?: "--",
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            lineHeight = 44.sp
                        )
                        if (average != null) {
                            Text(
                                text = "分",
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.padding(start = 4.dp, bottom = 5.dp)
                            )
                        }
                    }
                    Text(
                        text = termText,
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.86f),
                        modifier = Modifier.padding(top = 2.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color.White.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "${grades.size} 门课程",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Text(
                        text = "总学分 ${GradeRules.formatNumber(totalCredits)}",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.88f),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                SummaryStat("优秀", excellent, Modifier.weight(1f))
                SummaryStat("良好", good, Modifier.weight(1f))
                SummaryStat("不及格", fail, Modifier.weight(1f))
                SummaryStat("未评定", unknown, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, count: Int, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "$count",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            lineHeight = 22.sp
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.84f),
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun GradeCard(record: GradeRecord) {
    val effective = GradeRules.effectiveOf(record)
    val level = effective.level
    val colors = levelColors(level)
    val levelName = GradeRules.levelLabel(level)
    val score = GradeRules.scoreDisplay(record)
    val sourceLabel = effective.source
    val showLevelTag = score != levelName
    val attemptNote = GradeRules.attemptNote(record)

    val metaParts = buildList {
        record.credit?.let { add("学分 ${GradeRules.formatNumber(it)}") }
        record.gradePoint?.let { add("绩点 ${GradeRules.formatNumber(it)}") }
        record.courseNature.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
    }
    val detailParts = buildList {
        record.courseCode.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
        record.teachingClass.trim().takeIf { it.isNotEmpty() }?.let { add(it) }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Origin.Card,
        shadowElevation = if (SkinState.isGlass) 0.dp else 1.dp,
        border = BorderStroke(
            1.dp,
            if (SkinState.isGlass) GlassTokens.Highlight else Origin.Line.copy(alpha = 0.7f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(58.dp)
                    .height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.container),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = score,
                    fontSize = if (score.length <= 4) 17.sp else 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.content,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.courseName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Origin.Ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (showLevelTag || sourceLabel != null || metaParts.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 5.dp)
                    ) {
                        if (showLevelTag) {
                            SoftTag(levelName, colors.container, colors.content)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        if (sourceLabel != null) {
                            SoftTag(sourceLabel, Origin.WarmSoft, Color(0xFFD97706))
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        if (metaParts.isNotEmpty()) {
                            Text(
                                text = metaParts.joinToString(" · "),
                                fontSize = 11.sp,
                                color = Origin.Sub,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (attemptNote != null) {
                    Text(
                        text = attemptNote,
                        fontSize = 11.sp,
                        color = if (sourceLabel != null) Color(0xFFD97706) else Origin.Sub,
                        modifier = Modifier.padding(top = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (detailParts.isNotEmpty()) {
                    Text(
                        text = detailParts.joinToString(" · "),
                        fontSize = 10.sp,
                        color = Origin.Faint,
                        modifier = Modifier.padding(top = 4.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyTermCard(
    termLabel: String,
    isCurrent: Boolean,
    allEmpty: Boolean,
    onAction: () -> Unit
) {
    val glass = SkinState.isGlass
    val emptyShape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(emptyShape)
            .background(Brush.linearGradient(listOf(Origin.Blue, Color(0xFF72A3FF))))
            .then(if (glass) Modifier.border(1.dp, Color.White.copy(alpha = 0.42f), emptyShape) else Modifier)
            .padding(horizontal = 20.dp, vertical = 20.dp)
    ) {
        Column {
            Text(
                text = "学期成绩",
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.86f)
            )
            Text(
                text = termLabel,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                text = when {
                    isCurrent && allEmpty -> "本学期成绩尚未公布"
                    isCurrent -> "本学期暂无成绩"
                    else -> "该学期暂无成绩记录"
                },
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                modifier = Modifier.padding(top = 12.dp)
            )
            Text(
                text = when {
                    isCurrent && allEmpty -> "成绩发布后在「导入与导出」重新登录教务抓取即可；也可以展开上方往年学年查看历史成绩。"
                    isCurrent -> "可展开上方其他学年查看往期学期成绩，或重新抓取教务成绩。"
                    else -> "可展开上方其他学年查看其他学期成绩，或重新抓取教务成绩。"
                },
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.9f),
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
            if (allEmpty || isCurrent) {
                Spacer(modifier = Modifier.height(14.dp))
                val actionInteraction = rememberInteraction()
                Surface(
                    onClick = onAction,
                    interactionSource = actionInteraction,
                    shape = RoundedCornerShape(50),
                    color = Color.White,
                    modifier = Modifier.pressScale(actionInteraction, PressSpec.CHIP)
                ) {
                    Text(
                        text = "去导入成绩",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Origin.Blue,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

/** 紧凑学期胶囊（学年展开面板内的学期切换；白底细边，选中蓝底白字） */
@Composable
private fun TermPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interaction = rememberInteraction()
    val bg by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) Origin.Blue else Origin.Card,
        animationSpec = androidx.compose.animation.core.tween(200),
        label = "termPillBg"
    )
    val fg by androidx.compose.animation.animateColorAsState(
        targetValue = if (selected) Color.White else Origin.Sub,
        animationSpec = androidx.compose.animation.core.tween(200),
        label = "termPillFg"
    )
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(50),
        color = bg,
        border = if (selected) null else BorderStroke(1.dp, Origin.Line),
        modifier = Modifier.height(28.dp).pressScale(interaction, PressSpec.CHIP)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = fg,
                maxLines = 1
            )
        }
    }
}

/**
 * 学年折叠面板：
 * - 折叠时是一张单行紧凑卡片（约 28dp），整张卡片就是标题行，标题旁直接显示该学年已选学期摘要；
 * - 展开时同一张卡片展开为面板，标题行下方内嵌浅色抽屉，横向排列该学年的学期胶囊；
 * - 包含当前所选学期的学年用蓝色描边与浅蓝标题带标识，蓝色带直接铺满整张卡片（无白边）。
 */
@Composable
private fun YearAccordionPanel(
    section: YearSection,
    expanded: Boolean,
    containsActive: Boolean,
    activeTab: TermTab?,
    termCountText: String,
    onToggle: () -> Unit,
    onSelectTerm: (TermTab) -> Unit
) {
    val cardShape = RoundedCornerShape(if (expanded) 16.dp else 12.dp)
    val headerBackground by androidx.compose.animation.animateColorAsState(
        targetValue = if (containsActive) Origin.BlueSoft else Origin.Card,
        animationSpec = androidx.compose.animation.core.tween(220),
        label = "yearHeaderBg"
    )
    val headerBorder by androidx.compose.animation.animateColorAsState(
        targetValue = if (containsActive) Origin.Blue.copy(alpha = 0.30f) else Origin.Line,
        animationSpec = androidx.compose.animation.core.tween(220),
        label = "yearHeaderBorder"
    )
    val headerInteraction = rememberInteraction()
    // 外层 Surface 只负责卡片底色、描边与阴影；标题行自行绘制背景并铺满整宽整高。
    // 不用可点击 Surface：Material3 会给它加 48dp 最小触控高度，导致蓝带上下露出白边。
    Surface(
        shape = cardShape,
        color = Origin.Card,
        shadowElevation = if (expanded) 2.dp else 0.dp,
        border = BorderStroke(1.dp, headerBorder),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(modifier = Modifier.clip(cardShape)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBackground)
                    .clickable(
                        interactionSource = headerInteraction,
                        indication = skinRipple(Origin.Blue, radius = 48.dp),
                        onClick = onToggle
                    )
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = section.yearLabel,
                        fontSize = 14.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (containsActive) Origin.Blue else Origin.Ink,
                        maxLines = 1
                    )
                    if (containsActive && activeTab != null) {
                        Text(
                            text = "· ${activeTab.shortLabel} · $termCountText",
                            fontSize = 11.sp,
                            color = Origin.Blue.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (expanded) "收起 ▴" else "展开 ▾",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (containsActive) Origin.Blue else Origin.Sub
                )
            }
            if (expanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 6.dp, top = 3.dp, bottom = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Origin.Track.copy(alpha = 0.55f))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (term in section.terms) {
                        TermPill(
                            text = if (term.grades.isEmpty()) "${term.shortLabel} · 暂无"
                            else "${term.shortLabel} · ${term.grades.size}",
                            selected = term.key == activeTab?.key,
                            onClick = { onSelectTerm(term) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun GradesScreen(
    vm: AppViewModel,
    onOpenImport: () -> Unit
) {
    val grades by vm.grades.collectAsState()
    val config by vm.config.collectAsState()

    var filter by remember { mutableStateOf(0) }
    var selectedTermKey by remember { mutableStateOf("") }
    val currentTerm = remember(config.startDateMs) { resolveCurrentTerm(config) }
    val termTabs = remember(grades, currentTerm) { buildTermTabs(grades, currentTerm) }
    val yearSections = remember(termTabs) {
        val map = LinkedHashMap<String, MutableList<TermTab>>()
        for (tab in termTabs) {
            map.getOrPut(tab.yearLabel) { mutableListOf() }.add(tab)
        }
        map.map { (yearLabel, terms) -> YearSection(yearLabel, terms) }
    }
    val activeTab = termTabs.firstOrNull { it.key == selectedTermKey }
        ?: termTabs.firstOrNull { it.isCurrent }
        ?: termTabs.firstOrNull()
    var expandedYear by remember(termTabs) {
        mutableStateOf(activeTab?.yearLabel ?: "")
    }
    val termGrades = activeTab?.grades ?: emptyList()
    val filterLabels = listOf("全部", "优秀", "良好", "不及格", "未评定")
    val filterLevels = listOf(null, GradeLevel.EXCELLENT, GradeLevel.GOOD, GradeLevel.FAIL, GradeLevel.UNKNOWN)
    val filtered = if (filter == 0) termGrades else termGrades.filter { GradeRules.levelOf(it) == filterLevels[filter] }

    Scaffold(
        containerColor = Origin.Bg,
        topBar = {
            OriginHeader(
                title = "成绩",
                subtitle = "各学期成绩 · ${termTabs.size} 个学期 · ${grades.size} 门课程"
            )
        },
        bottomBar = { DockSpacer() }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 学年折叠面板：每个学年独立成卡，折叠时单行紧凑，展开时卡片内嵌学期胶囊抽屉
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val termCountText = if (termGrades.isEmpty()) "暂无成绩" else "${termGrades.size} 门"
                for (section in yearSections) {
                    YearAccordionPanel(
                        section = section,
                        expanded = expandedYear == section.yearLabel,
                        containsActive = section.terms.any { it.key == activeTab?.key },
                        activeTab = activeTab,
                        termCountText = termCountText,
                        onToggle = {
                            expandedYear = if (expandedYear == section.yearLabel) "" else section.yearLabel
                        },
                        onSelectTerm = { term ->
                            selectedTermKey = term.key
                            filter = 0
                            expandedYear = section.yearLabel
                        }
                    )
                }
            }

            val tab = activeTab
            if (tab == null) {
                EmptyStateCard(
                    icon = Icons.Default.Star,
                    title = "还没有成绩",
                    description = "在「导入与导出」登录正方教务后会自动抓取各学期成绩（含补考、重修），也可以导入成绩 JSON 备份。",
                    actionText = "去导入成绩",
                    onAction = onOpenImport
                )
            } else if (termGrades.isEmpty()) {
                EmptyTermCard(
                    termLabel = tab.label,
                    isCurrent = tab.isCurrent,
                    allEmpty = grades.isEmpty(),
                    onAction = onOpenImport
                )
            } else {
                GradeSummaryCard(grades = termGrades, termText = tab.label)
                SegmentedControl(
                    options = filterLabels,
                    selectedIndex = filter,
                    onSelect = { filter = it }
                )
                if (filtered.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Origin.Card,
                        border = BorderStroke(1.dp, Origin.Line.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "「${filterLabels[filter]}」分类下暂无成绩",
                            fontSize = 13.sp,
                            color = Origin.Sub,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (record in filtered) {
                            GradeCard(record)
                        }
                    }
                }
            }

            Text(
                text = "等级规则：百分制 < 60 不及格，60–79 良好，80–100 优秀；五级制“优秀”计优秀，“良好 / 中等 / 及格 / 合格 / 通过”计良好。同一门课有补考/重修成绩时取最高一次作为有效成绩，并保留初修与补考/重修记录；平均分只统计百分制有效成绩，有学分时按学分加权。",
                fontSize = 11.sp,
                color = Origin.Faint,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

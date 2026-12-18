package com.example.campusschedule.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import com.example.campusschedule.ui.AppViewModel
import com.example.campusschedule.ui.components.EmptyStateCard
import com.example.campusschedule.ui.components.OriginChip
import com.example.campusschedule.ui.components.OriginDock
import com.example.campusschedule.ui.components.OriginHeader
import com.example.campusschedule.ui.components.SegmentedControl
import com.example.campusschedule.ui.components.SoftTag
import com.example.campusschedule.ui.theme.Origin

private data class LevelColors(val container: Color, val content: Color)

private data class TermGroup(
    val key: String,
    val label: String,
    val order: Long,
    val grades: List<GradeRecord>
)

/** 按学年学期分组，按学年从新到旧、学期从后往前排序 */
private fun buildTermGroups(grades: List<GradeRecord>): List<TermGroup> {
    val grouped = LinkedHashMap<String, MutableList<GradeRecord>>()
    for (record in grades) {
        val key = GradeRules.termKey(record)
        grouped.getOrPut(key) { mutableListOf() }.add(record)
    }
    return grouped.map { (key, list) ->
        val sample = list.first()
        TermGroup(
            key = key,
            label = GradeRules.termLabelOf(sample),
            order = GradeRules.termSortOrder(sample),
            grades = list
        )
    }.sortedWith(compareByDescending<TermGroup> { it.order }.thenByDescending { it.label })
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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Origin.Blue, Color(0xFF72A3FF))))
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
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, Origin.Line.copy(alpha = 0.7f)),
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
fun GradesScreen(
    vm: AppViewModel,
    onOpenSchedule: () -> Unit,
    onOpenTasks: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenImport: () -> Unit
) {
    val grades by vm.grades.collectAsState()
    val config by vm.config.collectAsState()
    val tasks by vm.tasks.collectAsState()

    var filter by remember { mutableStateOf(0) }
    var selectedTermKey by remember { mutableStateOf("") }
    val termGroups = remember(grades) { buildTermGroups(grades) }
    val activeGroup = termGroups.firstOrNull { it.key == selectedTermKey } ?: termGroups.firstOrNull()
    val termGrades = activeGroup?.grades ?: emptyList()
    val filterLabels = listOf("全部", "优秀", "良好", "不及格", "未评定")
    val filterLevels = listOf(null, GradeLevel.EXCELLENT, GradeLevel.GOOD, GradeLevel.FAIL, GradeLevel.UNKNOWN)
    val filtered = if (filter == 0) termGrades else termGrades.filter { GradeRules.levelOf(it) == filterLevels[filter] }
    val pendingCount = tasks.count { !it.isDone }
    val termText = activeGroup?.label ?: grades.firstOrNull()?.let { GradeRules.termLabelOf(it) } ?: config.semesterName

    Scaffold(
        containerColor = Origin.Bg,
        topBar = {
            OriginHeader(
                title = "成绩",
                subtitle = if (grades.isEmpty()) "各学期成绩 · 暂无记录"
                else "各学期成绩 · ${termGroups.size} 个学期 · ${grades.size} 门课程"
            )
        },
        bottomBar = {
            OriginDock(
                selected = 2,
                badgeCount = pendingCount,
                onSelect = { index ->
                    when (index) {
                        0 -> onOpenSchedule()
                        1 -> onOpenTasks()
                        3 -> onOpenSettings()
                    }
                }
            )
        }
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
            if (grades.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.Star,
                    title = "还没有成绩",
                    description = "在「导入与导出」登录正方教务后会自动抓取各学期成绩（含补考、重修），也可以导入成绩 JSON 备份。",
                    actionText = "去导入成绩",
                    onAction = onOpenImport
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (group in termGroups) {
                        OriginChip(
                            text = "${group.label} · ${group.grades.size}",
                            selected = group.key == activeGroup?.key,
                            onClick = {
                                selectedTermKey = group.key
                                filter = 0
                            }
                        )
                    }
                }
                GradeSummaryCard(grades = termGrades, termText = termText)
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

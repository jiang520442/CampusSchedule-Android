package com.example.campusschedule.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campusschedule.domain.AppConstants
import com.example.campusschedule.domain.GradeRules
import com.example.campusschedule.ui.AppViewModel
import com.example.campusschedule.ui.components.ConfirmDialog
import com.example.campusschedule.ui.components.OriginHeader
import com.example.campusschedule.ui.components.OriginPrimaryButton
import com.example.campusschedule.ui.components.SectionCard
import com.example.campusschedule.ui.theme.Origin
import com.example.campusschedule.util.BackupPayload
import com.example.campusschedule.util.GradeBackupPayload
import com.example.campusschedule.util.detectBackupKind
import com.example.campusschedule.util.parseBackupJson
import com.example.campusschedule.util.parseGradeBackupJson
import kotlinx.coroutines.launch
import java.io.File

@Composable
private fun TransferActionTile(
    symbol: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = Origin.Field,
        border = BorderStroke(1.dp, Origin.Line),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(Origin.BlueSoft),
                contentAlignment = Alignment.Center
            ) {
                Text(symbol, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Origin.Blue)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Origin.Ink)
                Text(subtitle, fontSize = 11.sp, color = Origin.Sub, modifier = Modifier.padding(top = 2.dp))
            }
            Text("›", fontSize = 20.sp, color = Origin.Faint)
        }
    }
}

@Composable
fun TransferScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onOpenZfImport: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var exportInfo by remember { mutableStateOf("") }
    var exportPath by remember { mutableStateOf("") }
    var exporting by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var parsed by remember { mutableStateOf<BackupPayload?>(null) }
    var parsedGrade by remember { mutableStateOf<GradeBackupPayload?>(null) }
    var parseError by remember { mutableStateOf("") }
    var showConfirm by remember { mutableStateOf(false) }
    var showGradeConfirm by remember { mutableStateOf(false) }
    var gradeExporting by remember { mutableStateOf(false) }
    var gradeExportInfo by remember { mutableStateOf("") }
    var gradeExportPath by remember { mutableStateOf("") }

    // 自动区分课表备份（courses）与成绩备份（grades），分别导入，互不影响
    val applyParsed: (String) -> Unit = { text ->
        when (detectBackupKind(text)) {
            "grade" -> {
                val result = parseGradeBackupJson(text)
                if (result == null) {
                    parsedGrade = null
                    parseError = "不是有效的成绩备份格式"
                } else {
                    parsed = null
                    parsedGrade = result
                    parseError = ""
                }
            }
            "schedule" -> {
                val result = parseBackupJson(text, AppConstants.COURSE_COLORS[0])
                if (result == null) {
                    parsed = null
                    parseError = "不是有效的课表备份格式"
                } else {
                    parsedGrade = null
                    parsed = result
                    parseError = ""
                }
            }
            else -> {
                parsed = null
                parsedGrade = null
                parseError = "不是有效的备份格式：只支持课表备份或成绩备份 JSON"
            }
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)
                    ?.use { it.bufferedReader(Charsets.UTF_8).readText() } ?: ""
                applyParsed(text)
            } catch (e: Exception) {
                parsed = null
                parseError = "读取文件失败：${e.message}"
            }
        }
    }

    fun readClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = clipboard.primaryClip
        if (clip == null || clip.itemCount == 0) {
            Toast.makeText(context, "剪贴板里没有文本", Toast.LENGTH_SHORT).show()
            return
        }
        val text = clip.getItemAt(0).coerceToText(context).toString()
        if (text.isBlank()) {
            Toast.makeText(context, "剪贴板里没有文本", Toast.LENGTH_SHORT).show()
            return
        }
        applyParsed(text)
    }

    Scaffold(
        containerColor = Origin.Bg,
        topBar = {
            OriginHeader(
                title = "导入与导出",
                subtitle = "JSON 备份 / 剪贴板 / 教务系统",
                onBack = onBack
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionCard(
                title = "导出课表",
                subtitle = "把课程、事项与学期配置打包成 JSON，写入应用私有目录并复制到剪贴板"
            ) {
                OriginPrimaryButton(
                    text = if (exporting) "导出中…" else "导出并复制到剪贴板",
                    enabled = !exporting,
                    onClick = {
                        if (exporting) return@OriginPrimaryButton
                        exporting = true
                        scope.launch {
                            try {
                                val json = vm.exportBackupJson()
                                val file = File(context.filesDir, "schedule-backup.json")
                                file.writeText(json, Charsets.UTF_8)
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("课程表备份", json))
                                exportPath = file.absolutePath
                                exportInfo = "已导出并复制到剪贴板（${json.length} 字符）"
                                Toast.makeText(context, "已导出并复制到剪贴板", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, "导出失败：${e.message}", Toast.LENGTH_SHORT).show()
                            } finally {
                                exporting = false
                            }
                        }
                    }
                )
                if (exportInfo.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(16.dp), color = Origin.BlueSoft) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(
                                text = exportInfo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Origin.Blue
                            )
                            Text(
                                text = "文件：$exportPath",
                                fontSize = 11.sp,
                                color = Origin.Sub,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }

            SectionCard(
                title = "导出成绩",
                subtitle = "把本学期成绩单独打包成 JSON，写入应用私有目录并复制到剪贴板"
            ) {
                OriginPrimaryButton(
                    text = if (gradeExporting) "导出中…" else "导出成绩并复制到剪贴板",
                    enabled = !gradeExporting,
                    onClick = {
                        if (gradeExporting) return@OriginPrimaryButton
                        gradeExporting = true
                        scope.launch {
                            try {
                                val json = vm.exportGradeBackupJson()
                                val file = File(context.filesDir, "grades-backup.json")
                                file.writeText(json, Charsets.UTF_8)
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("成绩备份", json))
                                gradeExportPath = file.absolutePath
                                gradeExportInfo = "已导出并复制到剪贴板（${json.length} 字符）"
                                Toast.makeText(context, "已导出成绩并复制到剪贴板", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(context, "导出成绩失败：${e.message}", Toast.LENGTH_SHORT).show()
                            } finally {
                                gradeExporting = false
                            }
                        }
                    }
                )
                if (gradeExportInfo.isNotEmpty()) {
                    Surface(shape = RoundedCornerShape(16.dp), color = Origin.BlueSoft) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(
                                text = gradeExportInfo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Origin.Blue
                            )
                            Text(
                                text = "文件：$gradeExportPath",
                                fontSize = 11.sp,
                                color = Origin.Sub,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }

            SectionCard(
                title = "导入课表 / 成绩",
                subtitle = "自动识别课表备份或成绩备份，分别导入互不影响；确认前不会写入"
            ) {
                TransferActionTile(
                    symbol = "教",
                    title = "从教务系统导入",
                    subtitle = "登录正方教务同时抓取课表与本学期成绩",
                    onClick = onOpenZfImport
                )
                TransferActionTile(
                    symbol = "文",
                    title = "选择 JSON 文件",
                    subtitle = "从文件管理器选择备份文件",
                    onClick = { filePicker.launch(arrayOf("*/*")) }
                )
                TransferActionTile(
                    symbol = "剪",
                    title = "读取剪贴板",
                    subtitle = "粘贴已导出的 JSON 文本",
                    onClick = { readClipboard() }
                )

                val payload = parsed
                if (payload != null) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Origin.BlueSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val taskPart = if (payload.tasks != null) "、${payload.tasks.size} 个事项" else "（旧版备份不含事项）"
                            Text(
                                text = "识别到 ${payload.courses.size} 门课程$taskPart",
                                color = Origin.Blue,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "学期：${payload.semesterName} · 开学 ${com.example.campusschedule.domain.formatDate(payload.startDateMs)} · 共 ${payload.totalWeeks} 周",
                                fontSize = 12.sp,
                                color = Origin.Sub
                            )
                            for (name in payload.courses.take(5).map { it.courseName }) {
                                Text(text = "· $name", fontSize = 12.sp, color = Origin.Sub)
                            }
                            if (payload.courses.size > 5) {
                                Text(
                                    text = "…等共 ${payload.courses.size} 门",
                                    fontSize = 12.sp,
                                    color = Origin.Sub
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            OriginPrimaryButton(
                                text = if (importing) "导入中…" else "确认导入",
                                enabled = !importing,
                                onClick = { showConfirm = true }
                            )
                        }
                    }
                }
                val gradePayload = parsedGrade
                if (gradePayload != null) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Origin.BlueSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "识别到成绩文件 · ${gradePayload.grades.size} 条成绩",
                                color = Origin.Blue,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            if (gradePayload.semesterName.isNotBlank()) {
                                Text(
                                    text = "学期：${gradePayload.semesterName}",
                                    fontSize = 12.sp,
                                    color = Origin.Sub
                                )
                            }
                            for (g in gradePayload.grades.take(5)) {
                                Text(
                                    text = "· ${g.courseName} ${GradeRules.scoreDisplay(g)}（${GradeRules.levelLabel(GradeRules.levelOf(g))}）",
                                    fontSize = 12.sp,
                                    color = Origin.Sub
                                )
                            }
                            if (gradePayload.grades.size > 5) {
                                Text(
                                    text = "…等共 ${gradePayload.grades.size} 条",
                                    fontSize = 12.sp,
                                    color = Origin.Sub
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            OriginPrimaryButton(
                                text = if (importing) "导入中…" else "确认导入成绩",
                                enabled = !importing,
                                onClick = { showGradeConfirm = true }
                            )
                        }
                    }
                }
                if (parseError.isNotEmpty()) {
                    Text(
                        text = parseError,
                        color = Origin.Danger,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Text(
                text = "说明：备份格式为 JSON，课表备份含 courses 字段，成绩备份含 grades 字段，导入时会自动识别并分别替换；本应用不解析 xlsx，PDF 课表需先在电脑端转成 JSON 再导入。",
                fontSize = 11.sp,
                color = Origin.Faint,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }

    if (showGradeConfirm && parsedGrade != null) {
        val payload = parsedGrade!!
        ConfirmDialog(
            title = "确认导入成绩",
            message = "将用备份中的 ${payload.grades.size} 条成绩替换当前全部成绩，不影响课程、事项与学期配置。此操作不可撤销。",
            confirmText = "确定导入",
            onDismiss = { showGradeConfirm = false },
            onConfirm = {
                if (!importing) {
                    importing = true
                    scope.launch {
                        try {
                            vm.importGradeBackup(payload)
                            Toast.makeText(context, "已导入 ${payload.grades.size} 条成绩", Toast.LENGTH_SHORT).show()
                            parsedGrade = null
                        } catch (e: Exception) {
                            Toast.makeText(context, "导入成绩失败，已回滚：${e.message}", Toast.LENGTH_SHORT).show()
                        } finally {
                            importing = false
                        }
                    }
                }
            }
        )
    }

    if (showConfirm && parsed != null) {
        val payload = parsed!!
        ConfirmDialog(
            title = "确认导入",
            message = "将用备份中的 ${payload.courses.size} 门课程替换当前全部课程，并覆盖学期配置（学期名称、开学日、总周数）。此操作不可撤销。",
            confirmText = "确定导入",
            onDismiss = { showConfirm = false },
            onConfirm = {
                if (!importing) {
                    importing = true
                    scope.launch {
                        try {
                            vm.importBackup(payload)
                            Toast.makeText(context, "已导入 ${payload.courses.size} 门课程", Toast.LENGTH_SHORT).show()
                            parsed = null
                        } catch (e: Exception) {
                            Toast.makeText(context, "导入失败，已回滚：${e.message}", Toast.LENGTH_SHORT).show()
                        } finally {
                            importing = false
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun FeatureItem(title: String, desc: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .padding(top = 7.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(Origin.Blue)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Origin.Ink)
            Text(
                text = desc,
                fontSize = 12.sp,
                color = Origin.Sub,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(
        containerColor = Origin.Bg,
        topBar = {
            OriginHeader(
                title = "关于与隐私",
                onBack = onBack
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 品牌主卡片
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(Origin.Blue, Color(0xFF72A3FF))))
                    .padding(22.dp)
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("课", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text("ff课程表", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(
                        text = "Android 版 1.0.0 · Kotlin + Jetpack Compose",
                        fontSize = 13.sp,
                        color = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Text(
                        text = "由鸿蒙版 CampusSchedule 迁移，界面采用白底蓝调 OriginOS 风格",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            SectionCard(title = "已实现功能") {
                FeatureItem("周课表", "切周、回到本周、今天高亮、周末开关、单双周与离散周次过滤")
                FeatureItem("课程管理", "新增 / 编辑 / 删除，同天节次与周次交集的时间冲突检测")
                FeatureItem("教务导入", "正方 jwglxt 账号密码登录后在应用内 WebView 注入抓取课表与本学期成绩")
                FeatureItem("成绩", "成绩页汇总平均分、学分与优秀/良好/不及格统计；等级按 <60 不及格、60–79 良好、80–100 优秀")
                FeatureItem("作业与考试", "分类筛选、截止倒计时、完成勾选、关联课程、删除")
                FeatureItem("课前提醒", "系统闹钟 + 常驻通知，只提醒本周实际开课；单双周与结课后不误响，上课后自动消失")
                FeatureItem("数据备份", "课表与成绩 JSON 分别导出（文件 + 剪贴板）、自动识别导入、旧版鸿蒙备份兼容")
            }

            SectionCard(title = "数据与隐私") {
                Text(
                    text = "本应用不采集、不上传任何个人信息，没有后端服务器。课程、事项、成绩与学期配置仅保存在本机数据库与偏好设置中。\n\n" +
                        "教务系统导入在应用内 WebView 中完成，学号与密码只提交给你所访问的学校教务系统；默认不保存登录态（进入导入页会清除 Cookie 与缓存），只有在设置中勾选「记住教务账号密码」后才保留。\n\n" +
                        "应用仅申请联网（教务导入）、通知（课前提醒）、开机自启（重排提醒）与精确闹钟权限。",
                    fontSize = 13.sp,
                    color = Origin.Sub,
                    lineHeight = 21.sp
                )
            }

            SectionCard(title = "说明") {
                Text(
                    text = "本应用为非学校官方工具。作息时间按南宁学院 2026-2027 学年、每天 12 节（08:20 起）预设；教务导入适配正方 jwglxt 9.0 的课表接口与成绩接口（cjcx_cxXsgrcj，gnmkdm=N305005）。导入后如识别失败，页面会显示 kbList / items 首条的字段名便于排查。",
                    fontSize = 13.sp,
                    color = Origin.Sub,
                    lineHeight = 21.sp
                )
            }
        }
    }
}

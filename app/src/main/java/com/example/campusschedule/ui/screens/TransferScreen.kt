package com.example.campusschedule.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.campusschedule.domain.AppConstants
import com.example.campusschedule.ui.AppViewModel
import com.example.campusschedule.ui.components.ConfirmDialog
import com.example.campusschedule.ui.components.SectionCard
import com.example.campusschedule.util.BackupPayload
import com.example.campusschedule.util.parseBackupJson
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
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
    var parseError by remember { mutableStateOf("") }
    var showConfirm by remember { mutableStateOf(false) }

    val applyParsed: (String) -> Unit = { text ->
        val result = parseBackupJson(text, AppConstants.COURSE_COLORS[0])
        if (result == null) {
            parsed = null
            parseError = "不是有效的课表备份格式"
        } else {
            parsed = result
            parseError = ""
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
        topBar = {
            TopAppBar(
                title = { Text("导入与导出") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionCard(title = "导出课表") {
                Text(
                    "把当前课程、作业/考试与学期配置打包成 JSON，写入应用私有目录并复制到剪贴板，可粘贴到电脑或其他应用做备份。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        if (exporting) return@Button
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
                    },
                    enabled = !exporting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text(if (exporting) "导出中…" else "导出并复制") }
                if (exportInfo.isNotEmpty()) {
                    Text(
                        text = exportInfo,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "文件：$exportPath",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SectionCard(title = "导入课表") {
                Text(
                    "可登录教务系统自动抓取，也可选择 JSON 备份文件或读取剪贴板。导入会整表替换当前课程（备份含事项时同时替换事项），确认前不会写入。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onOpenZfImport,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("从教务系统导入") }

                Button(
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("选择 JSON 文件") }

                OutlinedButton(
                    onClick = { readClipboard() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("读取剪贴板") }

                val payload = parsed
                if (payload != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val taskPart = if (payload.tasks != null) "、${payload.tasks.size} 个事项" else "（旧版备份不含事项）"
                        Text(
                            text = "识别到 ${payload.courses.size} 门课程$taskPart",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "学期：${payload.semesterName} · 开学 ${com.example.campusschedule.domain.formatDate(payload.startDateMs)} · 共 ${payload.totalWeeks} 周",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        for (name in payload.courses.take(5).map { it.courseName }) {
                            Text(
                                text = "· $name",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (payload.courses.size > 5) {
                            Text(
                                text = "…等共 ${payload.courses.size} 门",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = { showConfirm = true },
                            enabled = !importing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(if (importing) "导入中…" else "确认导入") }
                    }
                }
                if (parseError.isNotEmpty()) {
                    Text(
                        text = parseError,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp
                    )
                }
            }

            Text(
                text = "说明：备份格式为 JSON，字段与鸿蒙版导出结构兼容；本应用不解析 xlsx，PDF 课表需先在电脑端转成 JSON 再导入。",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showConfirm && parsed != null) {
        val payload = parsed!!
        ConfirmDialog(
            title = "确认导入",
            message = "将用备份中的 ${payload.courses.size} 门课程替换当前全部课程，并覆盖学期配置（学期名称、开学日、总周数）。此操作不可撤销。",
            confirmText = "确定导入",
            onDismiss = { showConfirm = false },
            onConfirm = {
                if (importing) return@ConfirmDialog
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
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("关于与隐私说明") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionCard {
                Text(
                    "课程表（Android 版）",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "版本 1.0.0 · 由鸿蒙版 CampusSchedule 迁移，保留应用内基本功能",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionCard(title = "已实现功能") {
                Text(
                    "· 周课表浏览：切周、回到本周、今天高亮、周末开关、单双周与离散周次过滤\n" +
                        "· 课程管理：新增 / 编辑 / 删除、时间冲突检测\n" +
                        "· 教务导入：正方 jwglxt 账号密码登录后 WebView 注入抓取\n" +
                        "· 作业与考试：分类筛选、截止倒计时、完成勾选、关联课程、删除\n" +
                        "· 课前提醒：系统闹钟（AlarmManager），只提醒本周实际开课，单双周与结课不误响\n" +
                        "· 数据备份：JSON 导出（文件 + 剪贴板）、文件导入、剪贴板导入、教务导入\n" +
                        "· 学期设置：开学第一天（自动对齐自然周周一）、总周数、自动推算当前周",
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 20.sp
                )
            }

            SectionCard(title = "数据与隐私") {
                Text(
                    "本应用不采集、不上传任何个人信息，没有后端服务器。课程、事项与学期配置仅保存在本机数据库与偏好设置中。\n\n" +
                        "教务系统导入在应用内 WebView 中完成，学号与密码只提交给你所访问的学校教务系统；默认不保存登录态（进入导入页会清除 Cookie 与缓存），只有在设置中勾选「记住教务账号密码」后才保留。\n\n" +
                        "应用仅申请联网（教务导入）、通知（课前提醒）、开机自启（重排提醒）与精确闹钟权限。",
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 20.sp
                )
            }

            SectionCard(title = "说明") {
                Text(
                    "本应用为非学校官方工具。作息时间按南宁学院 2026-2027 学年、每天 12 节（08:20 起）预设；教务导入目前适配正方 jwglxt 9.0 的课表接口。导入后如识别失败，页面会显示 kbList 首条的字段名便于排查。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )
            }
        }
    }
}

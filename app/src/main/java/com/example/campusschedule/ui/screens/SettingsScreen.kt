package com.example.campusschedule.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.campusschedule.domain.AppConstants
import com.example.campusschedule.domain.ScheduleRules
import com.example.campusschedule.domain.formatDate
import com.example.campusschedule.domain.formatMinuteOfDay
import com.example.campusschedule.domain.padTwo
import com.example.campusschedule.model.SemesterConfig
import com.example.campusschedule.ui.AppViewModel
import com.example.campusschedule.ui.components.ConfirmDialog
import com.example.campusschedule.ui.components.SectionCard
import com.example.campusschedule.ui.components.StepperRow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onOpenTransfer: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val config by vm.config.collectAsState()
    val rememberZf by vm.rememberZfAccount.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var draft by remember { mutableStateOf<SemesterConfig?>(null) }
    LaunchedEffect(config) {
        if (draft == null) draft = config
    }
    val current = draft ?: config

    var showStartPicker by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableStateOf(0) }
    var savedHint by remember { mutableStateOf("") }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshTick++
        if (!granted) {
            Toast.makeText(context, "未授予通知权限，课前提醒无法弹窗", Toast.LENGTH_SHORT).show()
        }
    }

    val notificationGranted = remember(refreshTick) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) true
        else ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }
    val exactAlarmAllowed = remember(refreshTick) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) true
        else context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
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
            SectionCard(title = "学期") {
                OutlinedTextField(
                    value = current.semesterName,
                    onValueChange = { draft = current.copy(semesterName = it) },
                    label = { Text("学期名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val startDate = ScheduleRules.localDate(current.startDateMs)
                Text(
                    text = "开学第一天：${formatDate(current.startDateMs)}（${AppConstants.WEEKDAY_FULL_LABELS.getOrElse(startDate.dayOfWeek.value - 1) { "" }}）",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val week1Start = ScheduleRules.localDate(ScheduleRules.weekStartMs(current, 1))
                val week1End = week1Start.plusDays(6)
                Text(
                    text = "第 1 周范围：${padTwo(week1Start.monthValue)}-${padTwo(week1Start.dayOfMonth)} ~ ${padTwo(week1End.monthValue)}-${padTwo(week1End.dayOfMonth)}（自动对齐到开学日所在自然周的周一）",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val nowMs = System.currentTimeMillis()
                val weekText = if (ScheduleRules.isBeforeSemesterStart(current, nowMs)) {
                    "距开学还有 ${-ScheduleRules.dayGap(nowMs, current.startDateMs)} 天"
                } else {
                    "今天是第 ${ScheduleRules.resolveTeachingWeek(current, nowMs)} 周"
                }
                Text(
                    text = weekText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
                OutlinedButton(onClick = { showStartPicker = true }) { Text("选择开学第一天") }

                StepperRow(
                    label = "总周数",
                    valueText = "${current.totalWeeks} 周",
                    decreaseEnabled = current.totalWeeks > 1,
                    onDecrease = { draft = current.copy(totalWeeks = (current.totalWeeks - 1).coerceAtLeast(1)) },
                    increaseEnabled = current.totalWeeks < 30,
                    onIncrease = { draft = current.copy(totalWeeks = (current.totalWeeks + 1).coerceAtMost(30)) }
                )
            }

            SectionCard(title = "课前提醒") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("启用课前提醒", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "系统闹钟在课前弹出通知，应用未运行也会响",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = current.remindEnabled,
                        onCheckedChange = { draft = current.copy(remindEnabled = it) }
                    )
                }

                StepperRow(
                    label = "提前提醒",
                    valueText = "${current.remindAheadMinutes} 分钟",
                    decreaseEnabled = current.remindAheadMinutes > 5,
                    onDecrease = {
                        draft = current.copy(
                            remindAheadMinutes = (current.remindAheadMinutes - 5).coerceAtLeast(5)
                        )
                    },
                    increaseEnabled = current.remindAheadMinutes < 60,
                    onIncrease = {
                        draft = current.copy(
                            remindAheadMinutes = (current.remindAheadMinutes + 5).coerceAtMost(60)
                        )
                    }
                )
                Text(
                    text = "只提醒本周实际开课的课程；同一时刻只挂一条闹钟，单双周与结课后不会误响。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (notificationGranted) "通知权限：已授予" else "通知权限：未授予",
                            fontSize = 13.sp,
                            color = if (notificationGranted) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        if (!notificationGranted) {
                            TextButton(onClick = {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }) { Text("去授权") }
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (exactAlarmAllowed) "精确闹钟：已允许" else "精确闹钟：未允许（可能延迟几分钟）",
                            fontSize = 13.sp,
                            color = if (exactAlarmAllowed) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        if (!exactAlarmAllowed) {
                            TextButton(onClick = {
                                try {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                    )
                                } catch (e: Exception) {
                                    Toast.makeText(context, "无法打开系统页面，请手动授予闹钟权限", Toast.LENGTH_SHORT).show()
                                }
                            }) { Text("去允许") }
                        }
                        TextButton(onClick = { refreshTick++ }) { Text("刷新") }
                    }
                }
            }

            SectionCard(title = "显示与教务") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("课表显示周末", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "关闭后只显示周一到周五",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = current.showWeekend,
                        onCheckedChange = { draft = current.copy(showWeekend = it) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("记住教务账号密码", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "默认不记住：进入教务导入页会清除登录态与缓存；勾选后保留 Cookie 便于下次免登录",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = rememberZf,
                        onCheckedChange = { checked ->
                            scope.launch { vm.setRememberZfAccount(checked) }
                        }
                    )
                }
            }

            SectionCard(title = "数据") {
                OutlinedButton(
                    onClick = onOpenTransfer,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("导入与导出（JSON 备份 / 剪贴板 / 文件）") }
                TextButton(
                    onClick = onOpenAbout,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("关于与隐私说明") }
                TextButton(
                    onClick = { showClearConfirm = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("清空全部数据", color = MaterialTheme.colorScheme.error) }
            }

            if (savedHint.isNotEmpty()) {
                Text(
                    text = savedHint,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Button(
                onClick = {
                    scope.launch {
                        vm.saveConfig(current)
                        if (current.remindEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGranted) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        savedHint = "已保存：今天是第 ${ScheduleRules.resolveTeachingWeek(current, System.currentTimeMillis())} 周"
                        Toast.makeText(context, "设置已保存", Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) { Text("保存设置") }

            Text(
                text = "当前作息：${formatMinuteOfDay(8 * 60 + 20)} 起，每天 12 节（对齐南宁学院 2026-2027 学年）",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showStartPicker) {
        val startLocal = ScheduleRules.localDate(current.startDateMs)
        val state = rememberDatePickerState(
            initialSelectedDateMillis = startLocal.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val picked = state.selectedDateMillis
                    if (picked != null) {
                        val date: LocalDate = Instant.ofEpochMilli(picked).atZone(ZoneOffset.UTC).toLocalDate()
                        val ms = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        draft = current.copy(startDateMs = ms)
                    }
                    showStartPicker = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showStartPicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showClearConfirm) {
        ConfirmDialog(
            title = "清空全部数据",
            message = "将删除全部课程、作业与考试，并取消已排的课前提醒。学期设置会保留，此操作不可恢复。",
            confirmText = "清空",
            danger = true,
            onDismiss = { showClearConfirm = false },
            onConfirm = {
                scope.launch {
                    vm.clearAllData()
                    Toast.makeText(context, "已清空课程与事项，并取消提醒", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

package com.example.campusschedule.ui.screens

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.campusschedule.domain.AppConstants
import com.example.campusschedule.domain.ScheduleRules
import com.example.campusschedule.domain.dayLabel
import com.example.campusschedule.domain.formatClock
import com.example.campusschedule.domain.formatDate
import com.example.campusschedule.domain.formatMinuteOfDay
import com.example.campusschedule.domain.formatMonthDay
import com.example.campusschedule.domain.padTwo
import com.example.campusschedule.model.SemesterConfig
import com.example.campusschedule.ui.AppViewModel
import com.example.campusschedule.ui.components.ConfirmDialog
import com.example.campusschedule.ui.components.DockSpacer
import com.example.campusschedule.ui.components.PressSpec
import com.example.campusschedule.ui.components.OriginHeader
import com.example.campusschedule.ui.components.OriginPrimaryButton
import com.example.campusschedule.ui.components.OriginTextField
import com.example.campusschedule.ui.components.SectionCard
import com.example.campusschedule.ui.components.StepperRow
import com.example.campusschedule.ui.components.pressScale
import com.example.campusschedule.ui.components.rememberAppVersionName
import com.example.campusschedule.ui.components.rememberInteraction
import com.example.campusschedule.ui.theme.GlassTokens
import com.example.campusschedule.ui.theme.Origin
import com.example.campusschedule.ui.theme.SkinState
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@Composable
private fun originSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = Origin.Blue,
    checkedBorderColor = Origin.Blue,
    uncheckedThumbColor = Color.White,
    uncheckedTrackColor = Color(0xFFD5DCE8),
    uncheckedBorderColor = Color(0xFFD5DCE8)
)

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Origin.Ink)
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = Origin.Faint,
                lineHeight = 16.sp,
                modifier = Modifier.padding(top = 2.dp, end = 8.dp)
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange, colors = originSwitchColors())
    }
}

@Composable
private fun SettingTile(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    danger: Boolean = false
) {
    val interaction = rememberInteraction()
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(18.dp),
        color = if (danger) Origin.DangerSoft else Origin.Field,
        border = BorderStroke(1.dp, if (danger) Origin.Danger.copy(alpha = 0.18f) else Origin.Line),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, PressSpec.CARD)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (danger) Origin.Danger else Origin.Ink
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = if (danger) Origin.Danger.copy(alpha = 0.75f) else Origin.Sub,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (!danger) {
                Text("›", fontSize = 20.sp, color = Origin.Faint)
            }
        }
    }
}

@Composable
private fun PillAction(text: String, container: Color, content: Color, onClick: () -> Unit) {
    val interaction = rememberInteraction()
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(50),
        color = container,
        modifier = Modifier.pressScale(interaction, PressSpec.CHIP)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = content
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: AppViewModel,
    onOpenTransfer: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val config by vm.config.collectAsState()
    val courses by vm.courses.collectAsState()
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

    val nextReminder = remember(config, courses, refreshTick) {
        if (config.remindEnabled) {
            vm.findNextReminder(courses, config, System.currentTimeMillis())
        } else {
            null
        }
    }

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
        containerColor = Origin.Bg,
        topBar = {
            OriginHeader(title = "设置", subtitle = "学期、提醒与数据")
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 当前教学周主卡片（白底蓝调）
            val glass = SkinState.isGlass
            val nowMs = System.currentTimeMillis()
            val beforeStart = ScheduleRules.isBeforeSemesterStart(current, nowMs)
            val weekNow = ScheduleRules.resolveTeachingWeek(current, nowMs)
            val fraction = (weekNow.toFloat() / current.totalWeeks.coerceAtLeast(1)).coerceIn(0.04f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .then(
                        if (glass) {
                            Modifier.shadow(16.dp, RoundedCornerShape(28.dp), ambientColor = GlassTokens.ShadowSoft, spotColor = GlassTokens.ShadowSoft)
                        } else {
                            Modifier
                        }
                    )
                    .background(
                        if (glass) Brush.linearGradient(listOf(Color(0xCCFFFFFF), Color(0x80EAF4FF)))
                        else Brush.linearGradient(listOf(Color(0xFFE9F0FF), Color.White))
                    )
                    .border(1.dp, if (glass) GlassTokens.Highlight else Origin.BlueSoft2, RoundedCornerShape(28.dp))
                    .padding(18.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (beforeStart) "距开学还有 ${-ScheduleRules.dayGap(nowMs, current.startDateMs)} 天" else "当前教学周",
                                fontSize = 12.sp,
                                color = Origin.Sub
                            )
                            if (beforeStart) {
                                Text(
                                    text = "未开学",
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Origin.Blue,
                                    lineHeight = 42.sp
                                )
                            } else {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "$weekNow",
                                        fontSize = 40.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Origin.Blue,
                                        lineHeight = 42.sp
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "/ ${current.totalWeeks} 周",
                                        fontSize = 13.sp,
                                        color = Origin.Sub,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${current.semesterName} · 开学 ${formatDate(current.startDateMs)}",
                                fontSize = 12.sp,
                                color = Origin.Sub,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        PillAction(
                            text = "调整开学日",
                            container = Color.White,
                            content = Origin.Blue
                        ) { showStartPicker = true }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Origin.BlueSoft2)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction)
                                .height(5.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Origin.Blue)
                        )
                    }
                }
            }

            SectionCard(title = "学期") {
                OriginTextField(
                    value = current.semesterName,
                    onValueChange = { draft = current.copy(semesterName = it) },
                    label = "学期名称"
                )
                val startDate = ScheduleRules.localDate(current.startDateMs)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("开学第一天", fontSize = 12.sp, color = Origin.Sub)
                        Text(
                            text = "${formatDate(current.startDateMs)}（${AppConstants.WEEKDAY_FULL_LABELS.getOrElse(startDate.dayOfWeek.value - 1) { "" }}）",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Origin.Ink,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    PillAction(
                        text = "修改",
                        container = Origin.BlueSoft,
                        content = Origin.Blue
                    ) { showStartPicker = true }
                }
                val week1Start = ScheduleRules.localDate(ScheduleRules.weekStartMs(current, 1))
                val week1End = week1Start.plusDays(6)
                Text(
                    text = "第 1 周范围：${padTwo(week1Start.monthValue)}-${padTwo(week1Start.dayOfMonth)} ~ ${padTwo(week1End.monthValue)}-${padTwo(week1End.dayOfMonth)}（自动对齐到开学日所在自然周的周一）",
                    fontSize = 11.sp,
                    color = Origin.Faint,
                    lineHeight = 16.sp
                )
                val weekText = if (ScheduleRules.isBeforeSemesterStart(current, System.currentTimeMillis())) {
                    "距开学还有 ${-ScheduleRules.dayGap(System.currentTimeMillis(), current.startDateMs)} 天"
                } else {
                    "今天是第 ${ScheduleRules.resolveTeachingWeek(current, System.currentTimeMillis())} 周"
                }
                Surface(shape = RoundedCornerShape(14.dp), color = Origin.BlueSoft) {
                    Text(
                        text = weekText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = Origin.Blue,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
                StepperRow(
                    label = "总周数",
                    valueText = "${current.totalWeeks} 周",
                    decreaseEnabled = current.totalWeeks > 1,
                    onDecrease = { draft = current.copy(totalWeeks = (current.totalWeeks - 1).coerceAtLeast(1)) },
                    increaseEnabled = current.totalWeeks < 30,
                    onIncrease = { draft = current.copy(totalWeeks = (current.totalWeeks + 1).coerceAtMost(30)) }
                )
            }

            SectionCard(title = "课前提醒", subtitle = "系统闹钟在课前弹出常驻通知，上课后自动消失") {
                ToggleRow(
                    title = "启用课前提醒",
                    subtitle = "到点发常驻通知并自动排下一条，上课后自动取消",
                    checked = current.remindEnabled,
                    onCheckedChange = { draft = current.copy(remindEnabled = it) }
                )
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
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (nextReminder != null) Origin.BlueSoft else Origin.Field
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp)
                    ) {
                        if (!current.remindEnabled) {
                            Text(
                                text = "课前提醒已关闭（保存后生效）",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Origin.Sub
                            )
                        } else if (nextReminder == null) {
                            Text(
                                text = "暂无待提醒课程",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Origin.Sub
                            )
                            Text(
                                text = "本周没有可提醒的课程，或学期已结束",
                                fontSize = 11.sp,
                                color = Origin.Faint,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        } else {
                            val nextDay = dayLabel(ScheduleRules.localDate(nextReminder.remindAtMs).dayOfWeek.value)
                            Text(
                                text = "下一条提醒",
                                fontSize = 11.sp,
                                color = Origin.Sub
                            )
                            Text(
                                text = "${formatMonthDay(nextReminder.remindAtMs)} $nextDay ${formatClock(nextReminder.remindAtMs)} · ${nextReminder.course.courseName}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Origin.Blue,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            Text(
                                text = "${formatClock(nextReminder.classStartMs)} 上课，常驻通知保留至上课后自动消失",
                                fontSize = 11.sp,
                                color = Origin.Sub,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "只提醒本周实际开课的课程；同一时刻只挂一条闹钟，单双周与结课后不会误响。提醒发出后为常驻通知：点通知打开应用后仍保留，到上课时间自动消失；若被左右滑动等误清除，会立即自动补发。需要提前关闭请点通知里的「知道了」；应用被强制停止后重新打开也会自动补发当前时段提醒。",
                    fontSize = 11.sp,
                    color = Origin.Faint,
                    lineHeight = 16.sp
                )

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (notificationGranted) Origin.BlueSoft else Origin.WarmSoft
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (notificationGranted) "通知权限已授予" else "通知权限未授予",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (notificationGranted) Origin.Blue else Origin.Warm
                                )
                                Text(
                                    text = if (notificationGranted) "Android 13+ 通知可正常弹出"
                                    else "Android 13+ 需授权才能弹出提醒",
                                    fontSize = 11.sp,
                                    color = Origin.Sub,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            if (!notificationGranted) {
                                PillAction(
                                    text = "去授权",
                                    container = Origin.Warm,
                                    content = Color.White
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (exactAlarmAllowed) Origin.BlueSoft else Origin.WarmSoft
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (exactAlarmAllowed) "精确闹钟已允许" else "精确闹钟未允许",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (exactAlarmAllowed) Origin.Blue else Origin.Warm
                                )
                                Text(
                                    text = if (exactAlarmAllowed) "闹钟会准点触发"
                                    else "未允许时可能延迟几分钟",
                                    fontSize = 11.sp,
                                    color = Origin.Sub,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                            if (!exactAlarmAllowed) {
                                PillAction(
                                    text = "去允许",
                                    container = Origin.Warm,
                                    content = Color.White
                                ) {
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
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                PillAction(
                                    text = "刷新",
                                    container = Color.White,
                                    content = Origin.Blue
                                ) { refreshTick++ }
                            }
                        }
                    }
                }
                Text(
                    text = "收不到提醒时：vivo/iQOO 请到 系统设置 → 电池 → 后台耗电管理 允许「ff课程表」后台高耗电，并开启自启动；再到 系统设置 → 应用 → ff课程表 → 通知 中确认「上课提醒」的响铃与震动已打开。",
                    fontSize = 11.sp,
                    color = Origin.Warm,
                    lineHeight = 16.sp
                )
            }

            SectionCard(title = "显示与教务") {
                ToggleRow(
                    title = "课表显示周末",
                    subtitle = "关闭后课表首页只显示周一到周五（该开关已从课表页移到此处，保存后生效）",
                    checked = current.showWeekend,
                    onCheckedChange = { draft = current.copy(showWeekend = it) }
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Origin.Line.copy(alpha = 0.7f))
                )
                ToggleRow(
                    title = "记住教务账号密码",
                    subtitle = "默认不记住：进入教务导入页会清除登录态与缓存；勾选后保留 Cookie 便于下次免登录",
                    checked = rememberZf,
                    onCheckedChange = { checked ->
                        scope.launch { vm.setRememberZfAccount(checked) }
                    }
                )
            }

            SectionCard(title = "数据") {
                SettingTile(
                    title = "导入与导出",
                    subtitle = "JSON 备份 / 剪贴板 / 教务系统导入",
                    onClick = onOpenTransfer
                )
                SettingTile(
                    title = "关于与隐私说明",
                    subtitle = "版本 ${rememberAppVersionName()} · 数据仅存本机",
                    onClick = onOpenAbout
                )
                SettingTile(
                    title = "清空全部数据",
                    subtitle = "删除全部课程、事项与成绩并取消提醒，学期设置保留",
                    onClick = { showClearConfirm = true },
                    danger = true
                )
            }

            if (savedHint.isNotEmpty()) {
                Text(
                    text = savedHint,
                    color = Origin.Blue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            OriginPrimaryButton(
                text = "保存设置",
                onClick = {
                    scope.launch {
                        vm.saveConfig(current)
                        if (current.remindEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationGranted) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        savedHint = "已保存：今天是第 ${ScheduleRules.resolveTeachingWeek(current, System.currentTimeMillis())} 周"
                        Toast.makeText(context, "设置已保存", Toast.LENGTH_SHORT).show()
                    }
                }
            )

            Text(
                text = "当前作息：${formatMinuteOfDay(8 * 60 + 20)} 起，每天 12 节（对齐南宁学院 2026-2027 学年）",
                fontSize = 11.sp,
                color = Origin.Faint,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }

    if (showStartPicker) {
        val startLocal = ScheduleRules.localDate(current.startDateMs)
        val state = rememberDatePickerState(
            initialSelectedDateMillis = startLocal.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            colors = DatePickerDefaults.colors(containerColor = Color.White),
            confirmButton = {
                TextButton(onClick = {
                    val picked = state.selectedDateMillis
                    if (picked != null) {
                        val date: LocalDate = Instant.ofEpochMilli(picked).atZone(ZoneOffset.UTC).toLocalDate()
                        val ms = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        draft = current.copy(startDateMs = ms)
                    }
                    showStartPicker = false
                }) { Text("确定", color = Origin.Blue, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showStartPicker = false }) { Text("取消", color = Origin.Sub) }
            }
        ) {
            DatePicker(
                state = state,
                colors = DatePickerDefaults.colors(
                    containerColor = Color.White,
                    selectedDayContainerColor = Origin.Blue,
                    todayContentColor = Origin.Blue,
                    todayDateBorderColor = Origin.Blue
                )
            )
        }
    }

    if (showClearConfirm) {
        ConfirmDialog(
            title = "清空全部数据",
            message = "将删除全部课程、事项与成绩，并取消已排的课前提醒。学期设置会保留，此操作不可恢复。",
            confirmText = "清空",
            danger = true,
            onDismiss = { showClearConfirm = false },
            onConfirm = {
                scope.launch {
                    vm.clearAllData()
                    Toast.makeText(context, "已清空课程、事项与成绩，并取消提醒", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

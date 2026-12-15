package com.example.campusschedule.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.campusschedule.CampusApp
import com.example.campusschedule.MainActivity
import com.example.campusschedule.R
import com.example.campusschedule.domain.AppConstants
import com.example.campusschedule.domain.ScheduleRules
import com.example.campusschedule.domain.formatMinuteOfDay
import com.example.campusschedule.model.Course
import com.example.campusschedule.model.SemesterConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

const val REMINDER_CHANNEL_ID = "class_reminder"
internal const val ACTION_REMIND = "com.example.campusschedule.action.CLASS_REMIND"
internal const val EXTRA_COURSE_NAME = "extra_course_name"
internal const val EXTRA_LOCATION = "extra_location"
internal const val EXTRA_START_TEXT = "extra_start_text"
private const val REQUEST_CODE_REMIND = 1001
private const val TAG = "ReminderScheduler"

/**
 * 课前提醒（Android AlarmManager 版）。
 *
 * 设计：同一时刻只挂「下一条」一次性闹钟，触发后在广播接收器里重新计算下一条。
 * 相比鸿蒙版按「每门课每周重复」注册，天然解决了三个问题：
 * - 单双周 / 结课后不会误响（每次计算都按当前周的周次集合过滤）；
 * - 没有 30 条配额上限，也不会累积残留；
 * - 修改课表、改开学日、开关提醒后重排一次即可，旧闹钟被覆盖。
 */
class ReminderScheduler(context: Context) {

    private val appContext: Context = context.applicationContext
    private val alarmManager: AlarmManager
        get() = appContext.getSystemService(AlarmManager::class.java)

    data class NextSession(val course: Course, val remindAtMs: Long)

    /** 取消旧闹钟并按当前数据排下一条；任何数据/配置变更后调用 */
    suspend fun reschedule() {
        cancel()
        val app = appContext as CampusApp
        val conf = app.settingsStore.config.first()
        if (!conf.remindEnabled) {
            Log.i(TAG, "课前提醒已关闭，不排闹钟")
            return
        }
        val courses = app.courseRepo.listAll()
        val next = findNextSession(courses, conf, System.currentTimeMillis())
        if (next == null) {
            Log.i(TAG, "没有待提醒的课程")
            return
        }
        scheduleAlarm(next, conf)
        Log.i(TAG, "下一条提醒：${next.course.courseName} @ ${next.remindAtMs}")
    }

    fun cancel() {
        val intent = Intent(appContext, ReminderReceiver::class.java).setAction(ACTION_REMIND)
        val pending = PendingIntent.getBroadcast(
            appContext, REQUEST_CODE_REMIND, intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pending != null) {
            alarmManager.cancel(pending)
            pending.cancel()
        }
    }

    private fun scheduleAlarm(next: NextSession, conf: SemesterConfig) {
        val startText = AppConstants.DEFAULT_PERIODS
            .firstOrNull { it.periodIndex == next.course.startPeriod }
            ?.let { formatMinuteOfDay(it.startMinute) } ?: ""
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ACTION_REMIND
            putExtra(EXTRA_COURSE_NAME, next.course.courseName)
            putExtra(EXTRA_LOCATION, next.course.locationName)
            putExtra(EXTRA_START_TEXT, startText)
        }
        val pending = PendingIntent.getBroadcast(
            appContext, REQUEST_CODE_REMIND, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.remindAtMs, pending)
        } else {
            // 没有精确闹钟权限时降级：系统可能延迟几分钟送达
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.remindAtMs, pending)
        }
        Log.d(TAG, "已排闹钟 exact=$canExact ahead=${conf.remindAheadMinutes}min")
    }

    /**
     * 在 nowMs 之后的 8 天内找最早的一条「上课前 N 分钟」。
     * 当前教学周按每个候选日期单独推算，开学前日期直接跳过。
     */
    fun findNextSession(courses: List<Course>, conf: SemesterConfig, nowMs: Long): NextSession? {
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val semesterStart = java.time.Instant.ofEpochMilli(conf.startDateMs).atZone(zone).toLocalDate()
        var best: NextSession? = null
        for (offset in 0..7) {
            val date = today.plusDays(offset.toLong())
            if (date.isBefore(semesterStart)) continue
            val dayOfWeek = date.dayOfWeek.value // 周一=1 ... 周日=7
            val dayStartMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val week = ScheduleRules.resolveTeachingWeek(conf, dayStartMs)
            for (course in courses) {
                if (course.dayOfWeek != dayOfWeek) continue
                if (!ScheduleRules.isCourseActiveInWeek(course, week)) continue
                val slot = AppConstants.DEFAULT_PERIODS
                    .firstOrNull { it.periodIndex == course.startPeriod } ?: continue
                val classStartMs = dayStartMs + slot.startMinute * 60_000L
                val remindAtMs = classStartMs - conf.remindAheadMinutes * 60_000L
                val currentBest = best
                if (remindAtMs > nowMs + 1000L &&
                    (currentBest == null || remindAtMs < currentBest.remindAtMs)
                ) {
                    best = NextSession(course, remindAtMs)
                }
            }
        }
        return best
    }
}

/** 闹钟到点：弹通知 → 立刻排下一条 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val courseName = intent.getStringExtra(EXTRA_COURSE_NAME) ?: "课程"
        val location = intent.getStringExtra(EXTRA_LOCATION).orEmpty()
        val startText = intent.getStringExtra(EXTRA_START_TEXT).orEmpty()
        showNotification(context, courseName, location, startText)

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                (context.applicationContext as CampusApp).reminderScheduler.reschedule()
            } catch (e: Exception) {
                Log.w(TAG, "提醒触发后重排失败", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showNotification(context: Context, courseName: String, location: String, startText: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "缺少通知权限，跳过弹窗")
            return
        }
        val text = if (location.isNotBlank()) {
            "「$courseName」将于 $startText 在 $location 开始"
        } else {
            "「$courseName」将于 $startText 开始"
        }
        val contentIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle("上课提醒")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(courseName.hashCode(), notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "发送通知失败: ${e.message}")
        }
    }
}

/** 开机、应用更新、系统时间/时区变化后重排下一次提醒 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                (context.applicationContext as CampusApp).reminderScheduler.reschedule()
            } catch (e: Exception) {
                Log.w(TAG, "开机/时间变化重排失败", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

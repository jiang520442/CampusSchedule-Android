package com.example.campusschedule.reminder

import android.Manifest
import android.app.AlarmManager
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

const val REMINDER_CHANNEL_ID = "class_reminder"
internal const val ACTION_REMIND = "com.example.campusschedule.action.CLASS_REMIND"
internal const val ACTION_DISMISS_REMIND = "com.example.campusschedule.action.DISMISS_CLASS_REMIND"
internal const val ACTION_NOTIFICATION_DISMISSED = "com.example.campusschedule.action.NOTIFICATION_DISMISSED"
internal const val EXTRA_NOTIFY_ID = "extra_notify_id"
internal const val EXTRA_CLASS_START_MS = "extra_class_start_ms"
private const val REQUEST_CODE_REMIND = 1001
private const val PREFS_NAME = "reminder_state"
private const val KEY_SHOWN = "shown_keys"
private const val KEY_DISMISSED = "dismissed_keys"
private const val TAG = "ReminderScheduler"

/**
 * 课前提醒（Android AlarmManager + 常驻通知版）。
 *
 * 设计：
 * 1. 同一时刻只挂「下一条」一次性闹钟（链式单闹钟），触发后由广播接收器重新计算；
 * 2. 到点后弹出**常驻通知**（setOngoing），从提醒时刻一直保留到上课时间，由
 *    setTimeoutAfter 在上课时自动取消；系统侧倒计时，不依赖 App 进程存活；
 * 3. 单双周、结课、学期结束都按教学周过滤；学期结束后不再排提醒；
 * 4. 每次重排都会校准常驻通知：正处于课前窗口（提醒时刻 ≤ 现在 < 上课）但通知丢失时
 *    自动补发（强制停止后重新打开、重启、回到前台都能恢复），已离开窗口的旧通知会被清理；
 * 5. 通知带「知道了」动作，用户主动关闭后本节课开始前不再补发。
 */
class ReminderScheduler(context: Context) {

    private val appContext: Context = context.applicationContext
    private val alarmManager: AlarmManager
        get() = appContext.getSystemService(AlarmManager::class.java)
    private val statePrefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val mutex = Mutex()

    data class ReminderSession(
        val course: Course,
        val remindAtMs: Long,
        val classStartMs: Long
    ) {
        /** 每节课稳定唯一的通知 id：同名课程不同节次互不覆盖 */
        val notifyId: Int get() = (course.courseId + "@" + classStartMs).hashCode()
        /** 持久化状态 key：id + 上课时间 */
        val stateKey: String get() = "$notifyId:$classStartMs"
    }

    /** 取消旧闹钟并按当前数据同步常驻通知、排下一条；任何数据/配置变更或回到前台后调用 */
    suspend fun reschedule() {
        mutex.withLock { rescheduleLocked() }
    }

    /** 仅取消已排闹钟（清空数据时用；随后 reschedule 会清理常驻通知） */
    fun cancel() {
        cancelAlarm()
    }

    /** 用户点「知道了」：关闭这条常驻通知，并在本节课开始前不再自动补发 */
    suspend fun dismiss(notifyId: Int, classStartMs: Long) {
        mutex.withLock {
            val key = "$notifyId:$classStartMs"
            val shown = statePrefs.getStringSet(KEY_SHOWN, emptySet()).orEmpty().toMutableSet()
            shown.remove(key)
            val dismissed = statePrefs.getStringSet(KEY_DISMISSED, emptySet()).orEmpty().toMutableSet()
            if (System.currentTimeMillis() < classStartMs) dismissed.add(key) else dismissed.remove(key)
            statePrefs.edit()
                .putStringSet(KEY_SHOWN, HashSet(shown))
                .putStringSet(KEY_DISMISSED, HashSet(dismissed))
                .apply()
            NotificationManagerCompat.from(appContext).cancel(notifyId)
            Log.i(TAG, "已手动关闭常驻提醒 id=$notifyId")
        }
    }

    /**
     * 常驻通知被用户滑动/一键清除（deleteIntent）且未点「知道了」时，立即补发。
     * 部分 ROM（实测 vivo OriginOS）允许滑动清除 ongoing 通知，靠这里把「常驻」兜住；
     * 应用自己取消（重排清理/关闭提醒）或到期自动取消时不会误补发。
     */
    suspend fun onNotificationDismissed(notifyId: Int, classStartMs: Long) {
        mutex.withLock {
            val key = "$notifyId:$classStartMs"
            val shown = statePrefs.getStringSet(KEY_SHOWN, emptySet()).orEmpty()
            val dismissed = statePrefs.getStringSet(KEY_DISMISSED, emptySet()).orEmpty()
            if (key !in shown || key in dismissed) return
            val app = appContext as CampusApp
            val conf = app.settingsStore.config.first()
            if (!conf.remindEnabled) return
            val nowMs = System.currentTimeMillis()
            if (nowMs >= classStartMs) return
            val courses = app.courseRepo.listAll()
            val session = findActiveSessions(courses, conf, nowMs)
                .firstOrNull { it.stateKey == key } ?: return
            postOngoingNotification(session, nowMs)
            Log.i(TAG, "常驻通知被滑动清除，已自动补发：${session.course.courseName}")
        }
    }

    private suspend fun rescheduleLocked() {
        cancelAlarm()
        val app = appContext as CampusApp
        val conf = app.settingsStore.config.first()
        val nowMs = System.currentTimeMillis()
        val nm = NotificationManagerCompat.from(appContext)
        val shown = statePrefs.getStringSet(KEY_SHOWN, emptySet()).orEmpty().toMutableSet()
        val dismissed = statePrefs.getStringSet(KEY_DISMISSED, emptySet()).orEmpty().toMutableSet()

        if (!conf.remindEnabled) {
            for (key in shown) notificationIdOf(key)?.let { nm.cancel(it) }
            nm.cancelAll()
            statePrefs.edit().remove(KEY_SHOWN).remove(KEY_DISMISSED).apply()
            Log.i(TAG, "课前提醒已关闭，已取消通知与闹钟")
            return
        }

        val courses = app.courseRepo.listAll()
        val activeSessions = findActiveSessions(courses, conf, nowMs)
        val activeKeys = activeSessions.map { it.stateKey }.toSet()
        // 已忽略标记只在对应课仍处于提醒窗口时保留
        dismissed.retainAll(activeKeys)

        val visibleSessions = activeSessions.filter { it.stateKey !in dismissed }
        val visibleKeys = visibleSessions.map { it.stateKey }.toSet()

        // 取消离开窗口 / 课程被删 / 已被忽略的旧常驻通知
        for (oldKey in shown) {
            if (oldKey !in visibleKeys) notificationIdOf(oldKey)?.let { nm.cancel(it) }
        }
        // 发布或静默刷新当前应有的常驻通知（setOnlyAlertOnce 保证刷新不再响铃）
        for (session in visibleSessions) {
            postOngoingNotification(session, nowMs)
        }
        statePrefs.edit()
            .putStringSet(KEY_SHOWN, HashSet(visibleKeys))
            .putStringSet(KEY_DISMISSED, HashSet(dismissed))
            .apply()

        val next = findNextSession(courses, conf, nowMs)
        if (next != null) {
            scheduleAlarm(next, conf)
            Log.i(TAG, "下一条提醒：${next.course.courseName} @ ${next.remindAtMs}（上课 ${next.classStartMs}）")
        } else {
            Log.i(TAG, "没有待提醒的课程")
        }
    }

    private fun cancelAlarm() {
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

    private fun scheduleAlarm(next: ReminderSession, conf: SemesterConfig) {
        val intent = Intent(appContext, ReminderReceiver::class.java).setAction(ACTION_REMIND)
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

    private fun notificationIdOf(stateKey: String): Int? =
        stateKey.substringBefore(':').toIntOrNull()

    /**
     * 在 nowMs 之后 8 天内找最早的一条「上课前 N 分钟」。
     * 开学前与学期结束后都跳过，避免结课后还按最后一周重复提醒。
     */
    fun findNextSession(courses: List<Course>, conf: SemesterConfig, nowMs: Long): ReminderSession? {
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val semesterStart = java.time.Instant.ofEpochMilli(conf.startDateMs).atZone(zone).toLocalDate()
        var best: ReminderSession? = null
        for (offset in 0..7) {
            val date = today.plusDays(offset.toLong())
            if (date.isBefore(semesterStart)) continue
            val dayStartMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val week = ScheduleRules.rawTeachingWeek(conf, dayStartMs)
            if (week < 1 || week > conf.totalWeeks) continue
            val dayOfWeek = date.dayOfWeek.value // 周一=1 ... 周日=7
            for (course in courses) {
                if (course.dayOfWeek != dayOfWeek) continue
                if (!ScheduleRules.isCourseActiveInWeek(course, week)) continue
                val slot = AppConstants.DEFAULT_PERIODS
                    .firstOrNull { it.periodIndex == course.startPeriod } ?: continue
                val classStartMs = dayStartMs + slot.startMinute * 60_000L
                val remindAtMs = classStartMs - conf.remindAheadMinutes * 60_000L
                val currentBest = best
                if (remindAtMs > nowMs &&
                    (currentBest == null || remindAtMs < currentBest.remindAtMs)
                ) {
                    best = ReminderSession(course, remindAtMs, classStartMs)
                }
            }
        }
        return best
    }

    /** 当前正处于「提醒时刻 ≤ 现在 < 上课时间」的课程（可能有多个，提前量大时） */
    fun findActiveSessions(courses: List<Course>, conf: SemesterConfig, nowMs: Long): List<ReminderSession> {
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val semesterStart = java.time.Instant.ofEpochMilli(conf.startDateMs).atZone(zone).toLocalDate()
        val result = mutableListOf<ReminderSession>()
        for (offset in 0..7) {
            val date = today.plusDays(offset.toLong())
            if (date.isBefore(semesterStart)) continue
            val dayStartMs = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val week = ScheduleRules.rawTeachingWeek(conf, dayStartMs)
            if (week < 1 || week > conf.totalWeeks) continue
            val dayOfWeek = date.dayOfWeek.value
            for (course in courses) {
                if (course.dayOfWeek != dayOfWeek) continue
                if (!ScheduleRules.isCourseActiveInWeek(course, week)) continue
                val slot = AppConstants.DEFAULT_PERIODS
                    .firstOrNull { it.periodIndex == course.startPeriod } ?: continue
                val classStartMs = dayStartMs + slot.startMinute * 60_000L
                val remindAtMs = classStartMs - conf.remindAheadMinutes * 60_000L
                if (nowMs >= remindAtMs && nowMs < classStartMs) {
                    result.add(ReminderSession(course, remindAtMs, classStartMs))
                }
            }
        }
        return result.sortedWith(compareBy({ it.classStartMs }, { it.course.courseName }))
    }

    private fun postOngoingNotification(session: ReminderSession, nowMs: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "缺少通知权限，跳过常驻通知")
            return
        }
        val course = session.course
        val startText = AppConstants.DEFAULT_PERIODS
            .firstOrNull { it.periodIndex == course.startPeriod }
            ?.let { formatMinuteOfDay(it.startMinute) }.orEmpty()
        val text = if (course.locationName.isNotBlank()) {
            "「${course.courseName}」将于 $startText 在 ${course.locationName} 开始"
        } else {
            "「${course.courseName}」将于 $startText 开始"
        }
        val bigText = "$text\n常驻通知：保留至 $startText 上课，上课后自动消失。"
        val remainMs = (session.classStartMs - nowMs).coerceAtLeast(1000L)

        val contentIntent = PendingIntent.getActivity(
            appContext, session.notifyId,
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val dismissIntent = PendingIntent.getBroadcast(
            appContext, session.notifyId,
            Intent(appContext, ReminderReceiver::class.java).apply {
                action = ACTION_DISMISS_REMIND
                putExtra(EXTRA_NOTIFY_ID, session.notifyId)
                putExtra(EXTRA_CLASS_START_MS, session.classStartMs)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val deleteIntent = PendingIntent.getBroadcast(
            appContext, session.notifyId,
            Intent(appContext, ReminderReceiver::class.java).apply {
                action = ACTION_NOTIFICATION_DISMISSED
                putExtra(EXTRA_NOTIFY_ID, session.notifyId)
                putExtra(EXTRA_CLASS_START_MS, session.classStartMs)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(appContext, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle("上课提醒")
            .setContentText(text)
            .setSubText("常驻至 $startText")
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(remainMs)
            .setContentIntent(contentIntent)
            .setDeleteIntent(deleteIntent)
            .addAction(0, "知道了", dismissIntent)
            .build()
        try {
            NotificationManagerCompat.from(appContext).notify(session.notifyId, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "发送通知失败: ${e.message}")
        }
    }
}

/** 闹钟到点 / 通知动作：统一交给调度器按数据库状态重排并同步常驻通知 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as CampusApp
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_DISMISS_REMIND -> {
                        val notifyId = intent.getIntExtra(EXTRA_NOTIFY_ID, 0)
                        val classStartMs = intent.getLongExtra(EXTRA_CLASS_START_MS, 0L)
                        app.reminderScheduler.dismiss(notifyId, classStartMs)
                    }
                    ACTION_NOTIFICATION_DISMISSED -> {
                        val notifyId = intent.getIntExtra(EXTRA_NOTIFY_ID, 0)
                        val classStartMs = intent.getLongExtra(EXTRA_CLASS_START_MS, 0L)
                        app.reminderScheduler.onNotificationDismissed(notifyId, classStartMs)
                    }
                    else -> app.reminderScheduler.reschedule()
                }
            } catch (e: Exception) {
                Log.w(TAG, "提醒处理失败 action=${intent.action}", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/** 开机、应用更新、系统时间/时区变化后重排下一次提醒（同时补发当前时段的常驻通知） */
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

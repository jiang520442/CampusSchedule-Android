package com.example.campusschedule

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.util.Log
import com.example.campusschedule.data.AppDatabase
import com.example.campusschedule.data.CourseRepository
import com.example.campusschedule.data.GradeRepository
import com.example.campusschedule.data.SettingsStore
import com.example.campusschedule.data.TaskRepository
import com.example.campusschedule.reminder.REMINDER_CHANNEL_ID
import com.example.campusschedule.reminder.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CampusApp : Application() {

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val courseRepo: CourseRepository by lazy { CourseRepository(database) }
    val taskRepo: TaskRepository by lazy { TaskRepository(database) }
    val gradeRepo: GradeRepository by lazy { GradeRepository(database) }
    val settingsStore: SettingsStore by lazy { SettingsStore(this) }
    val reminderScheduler: ReminderScheduler by lazy { ReminderScheduler(this) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            REMINDER_CHANNEL_ID,
            "上课提醒",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "课前常驻提醒：课前弹出并保留至上课，上课后自动消失"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setShowBadge(true)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** 异步重排下一次提醒；任何课表/设置变更后调用，失败只记日志不阻断主流程 */
    fun requestReschedule() {
        appScope.launch {
            try {
                reminderScheduler.reschedule()
            } catch (e: Exception) {
                Log.w("CampusApp", "重排提醒失败", e)
            }
        }
    }
}

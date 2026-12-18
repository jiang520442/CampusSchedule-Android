package com.example.campusschedule.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.example.campusschedule.CampusApp
import com.example.campusschedule.domain.AppConstants
import com.example.campusschedule.domain.ScheduleRules
import com.example.campusschedule.model.CampusTaskItem
import com.example.campusschedule.model.Course
import com.example.campusschedule.model.GradeRecord
import com.example.campusschedule.model.SemesterConfig
import com.example.campusschedule.reminder.ReminderScheduler
import com.example.campusschedule.util.BackupPayload
import com.example.campusschedule.util.buildBackupJson
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlin.random.Random

/**
 * 全局 ViewModel：承载仓储读写、校验与提醒重排。
 * 页面只做展示与表单状态，业务规则全部集中在这里。
 */
class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as CampusApp

    val courses: StateFlow<List<Course>> = app.courseRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<CampusTaskItem>> = app.taskRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val grades: StateFlow<List<GradeRecord>> = app.gradeRepo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val config: StateFlow<SemesterConfig> = app.settingsStore.config
        .stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000),
            SemesterConfig(startDateMs = ScheduleRules.mondayStartOfWeek(System.currentTimeMillis()))
        )

    val rememberZfAccount: StateFlow<Boolean> = app.settingsStore.rememberZfAccount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    suspend fun loadCourse(courseId: String): Course? = app.courseRepo.getById(courseId)
    suspend fun loadTask(taskId: String): CampusTaskItem? = app.taskRepo.getById(taskId)
    suspend fun loadRememberZfAccount(): Boolean = app.settingsStore.rememberZfAccount.first()

    /** 校验并保存课程；返回 null 表示成功，否则为错误提示 */
    suspend fun saveCourse(candidate: Course): String? {
        val name = candidate.courseName.trim()
        if (name.isEmpty()) return "请填写课程名称"
        if (candidate.dayOfWeek !in 1..7) return "星期不合法"
        if (candidate.startPeriod !in 1..AppConstants.PERIODS_PER_DAY ||
            candidate.endPeriod !in 1..AppConstants.PERIODS_PER_DAY
        ) return "节次范围应为 1-${AppConstants.PERIODS_PER_DAY}"
        if (candidate.endPeriod < candidate.startPeriod) return "结束节次不能早于起始节次"

        var normalized = candidate.copy(
            courseName = name,
            teacherName = candidate.teacherName.trim(),
            locationName = candidate.locationName.trim(),
            remarkText = candidate.remarkText.trim()
        )

        // 离散周次（支持 "1-5,7-18" 区间写法）优先，统一展开成集合后入库
        if (normalized.weekSetText.isNotBlank()) {
            val weeks = ScheduleRules.parseWeekSetText(normalized.weekSetText)
            if (weeks.isEmpty()) return "周次格式不正确，示例：1-5,7-18"
            normalized = normalized.copy(
                weekSetText = weeks.joinToString(","),
                startWeek = weeks.first(),
                endWeek = weeks.last()
            )
        } else {
            if (normalized.startWeek !in 1..30 || normalized.endWeek !in 1..30) return "周次范围应为 1-30"
            if (normalized.endWeek < normalized.startWeek) return "结束周不能早于起始周"
        }

        val existing = app.courseRepo.listAll()
        // 只比较当前教学周及以后：已结课的旧周次不再造成冲突误报
        val currentWeek = ScheduleRules.resolveTeachingWeek(
            app.settingsStore.config.first(),
            System.currentTimeMillis()
        )
        val conflict = ScheduleRules.findConflictCourse(normalized, existing, fromWeek = currentWeek)
        if (conflict != null) return "与「${conflict.courseName}」时间冲突，请调整后再保存"

        val toSave = if (normalized.courseId.isBlank()) {
            normalized.copy(courseId = "c_${System.currentTimeMillis()}_${Random.nextInt(10000, 99999)}")
        } else {
            normalized
        }
        app.courseRepo.save(toSave)
        app.requestReschedule()
        return null
    }

    suspend fun deleteCourse(courseId: String) {
        app.courseRepo.delete(courseId)
        app.requestReschedule()
    }

    suspend fun saveTask(candidate: CampusTaskItem): String? {
        val title = candidate.taskTitle.trim()
        if (title.isEmpty()) return "请填写事项标题"
        if (candidate.dueAtMs <= 0L) return "请选择截止时间"
        val related = app.courseRepo.listAll().firstOrNull { it.courseId == candidate.relatedCourseId }
        val toSave = candidate.copy(
            taskId = candidate.taskId.ifBlank { "t_${System.currentTimeMillis()}_${Random.nextInt(10000, 99999)}" },
            taskTitle = title,
            relatedCourseName = related?.courseName ?: "",
            remarkText = candidate.remarkText.trim()
        )
        app.taskRepo.save(toSave)
        return null
    }

    suspend fun toggleTaskDone(task: CampusTaskItem) {
        app.taskRepo.save(task.copy(isDone = !task.isDone))
    }

    suspend fun deleteTask(taskId: String) {
        app.taskRepo.delete(taskId)
    }

    suspend fun saveConfig(config: SemesterConfig) {
        app.settingsStore.update(config)
        app.reminderScheduler.reschedule()
    }

    suspend fun setRememberZfAccount(value: Boolean) {
        app.settingsStore.setRememberZfAccount(value)
    }

    /** 设置页展示「下一条提醒」用（与真正排程共用同一套计算） */
    fun findNextReminder(
        courses: List<Course>,
        conf: SemesterConfig,
        nowMs: Long
    ): ReminderScheduler.ReminderSession? = app.reminderScheduler.findNextSession(courses, conf, nowMs)

    /** 导出全部数据为一份 JSON：课表 + 事项 + 成绩 + 学期配置 */
    suspend fun exportBackupJson(): String {
        val coursesNow = app.courseRepo.listAll()
        val tasksNow = app.taskRepo.listAll()
        val gradesNow = app.gradeRepo.listAll()
        val conf = app.settingsStore.config.first()
        return buildBackupJson(coursesNow, tasksNow, gradesNow, conf)
    }

    /**
     * 导入备份（单事务）：按 JSON 中实际包含的字段分别整表替换。
     * - 仅 grades：只替换成绩，不动课程/事项/配置；
     * - 仅 courses（旧版课表备份）：替换课程、配置，含 tasks 时同时替换事项；
     * - courses + grades：课表、事项（如有）、成绩、配置一起替换；
     * - 缺省的字段对应本机数据保持不变。
     */
    suspend fun importBackup(payload: BackupPayload) {
        app.database.withTransaction {
            if (payload.courses != null) {
                val courseDao = app.database.courseDao()
                courseDao.deleteAll()
                courseDao.insertAll(payload.courses)
            }
            if (payload.tasks != null) {
                val taskDao = app.database.taskDao()
                taskDao.deleteAll()
                taskDao.insertAll(payload.tasks)
            }
            if (payload.grades != null) {
                val gradeDao = app.database.gradeDao()
                gradeDao.deleteAll()
                gradeDao.insertAll(payload.grades)
            }
        }
        // 只有包含课表部分时才更新学期配置并重排提醒；纯成绩 JSON 不影响学期设置与闹钟
        if (payload.courses != null) {
            val current = app.settingsStore.config.first()
            val updated = current.copy(
                semesterName = payload.semesterName ?: current.semesterName,
                startDateMs = payload.startDateMs ?: current.startDateMs,
                totalWeeks = payload.totalWeeks ?: current.totalWeeks
            )
            if (updated != current) app.settingsStore.update(updated)
            app.reminderScheduler.reschedule()
        }
    }

    /**
     * 教务导入：同时导入课表与（可选的）成绩，单事务完成。
     * coursesToImport 为 null 表示本次未解析到课表（不改课程）；
     * gradesToImport 为 null 表示本次未解析到成绩或无成绩（不改成绩列表）。
     * 作业/考试保留并按课程名重新关联课程 ID。
     */
    suspend fun importZfData(coursesToImport: List<Course>?, gradesToImport: List<GradeRecord>?) {
        app.database.withTransaction {
            if (coursesToImport != null) {
                val courseDao = app.database.courseDao()
                courseDao.deleteAll()
                courseDao.insertAll(coursesToImport)
            }
            if (gradesToImport != null) {
                val gradeDao = app.database.gradeDao()
                gradeDao.deleteAll()
                gradeDao.insertAll(gradesToImport)
            }
        }
        if (coursesToImport != null) {
            val existingTasks = app.taskRepo.listAll()
            for (task in existingTasks) {
                if (task.relatedCourseName.isBlank()) continue
                val match = coursesToImport.firstOrNull { it.courseName == task.relatedCourseName }
                val newId = match?.courseId ?: ""
                if (newId != task.relatedCourseId) {
                    app.taskRepo.save(task.copy(relatedCourseId = newId))
                }
            }
            app.reminderScheduler.reschedule()
        }
    }

    suspend fun clearAllData() {
        app.database.withTransaction {
            app.database.courseDao().deleteAll()
            app.database.taskDao().deleteAll()
            app.database.gradeDao().deleteAll()
        }
        app.reminderScheduler.cancel()
        app.reminderScheduler.reschedule()
    }
}

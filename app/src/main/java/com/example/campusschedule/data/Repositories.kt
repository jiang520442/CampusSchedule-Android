package com.example.campusschedule.data

import androidx.room.withTransaction
import com.example.campusschedule.model.CampusTaskItem
import com.example.campusschedule.model.Course
import com.example.campusschedule.model.GradeRecord
import kotlinx.coroutines.flow.Flow

class CourseRepository(private val db: AppDatabase) {
    private val dao = db.courseDao()

    fun observeAll(): Flow<List<Course>> = dao.observeAll()
    suspend fun listAll(): List<Course> = dao.listAll()
    suspend fun getById(courseId: String): Course? = dao.getById(courseId)
    suspend fun save(course: Course) = dao.upsert(course)
    suspend fun delete(courseId: String) = dao.deleteById(courseId)

    /** 整表替换，单事务：失败自动回滚，不会留下半张课表 */
    suspend fun replaceAll(courses: List<Course>) {
        db.withTransaction {
            dao.deleteAll()
            dao.insertAll(courses)
        }
    }
}

class TaskRepository(private val db: AppDatabase) {
    private val dao = db.taskDao()

    fun observeAll(): Flow<List<CampusTaskItem>> = dao.observeAll()
    suspend fun listAll(): List<CampusTaskItem> = dao.listAll()
    suspend fun getById(taskId: String): CampusTaskItem? = dao.getById(taskId)
    suspend fun save(task: CampusTaskItem) = dao.upsert(task)
    suspend fun delete(taskId: String) = dao.deleteById(taskId)
    suspend fun deleteAll() = dao.deleteAll()
}

class GradeRepository(private val db: AppDatabase) {
    private val dao = db.gradeDao()

    fun observeAll(): Flow<List<GradeRecord>> = dao.observeAll()
    suspend fun listAll(): List<GradeRecord> = dao.listAll()

    /** 整表替换，单事务：失败自动回滚 */
    suspend fun replaceAll(grades: List<GradeRecord>) {
        db.withTransaction {
            dao.deleteAll()
            dao.insertAll(grades)
        }
    }

    suspend fun deleteAll() = dao.deleteAll()
}

package com.example.campusschedule.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.campusschedule.model.CampusTaskItem
import com.example.campusschedule.model.Course
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
    @Query("SELECT * FROM course ORDER BY dayOfWeek ASC, startPeriod ASC")
    fun observeAll(): Flow<List<Course>>

    @Query("SELECT * FROM course ORDER BY dayOfWeek ASC, startPeriod ASC")
    suspend fun listAll(): List<Course>

    @Query("SELECT * FROM course WHERE courseId = :courseId LIMIT 1")
    suspend fun getById(courseId: String): Course?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(course: Course)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(courses: List<Course>)

    @Query("DELETE FROM course WHERE courseId = :courseId")
    suspend fun deleteById(courseId: String)

    @Query("DELETE FROM course")
    suspend fun deleteAll()
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM campus_task ORDER BY dueAtMs ASC")
    fun observeAll(): Flow<List<CampusTaskItem>>

    @Query("SELECT * FROM campus_task ORDER BY dueAtMs ASC")
    suspend fun listAll(): List<CampusTaskItem>

    @Query("SELECT * FROM campus_task WHERE taskId = :taskId LIMIT 1")
    suspend fun getById(taskId: String): CampusTaskItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: CampusTaskItem)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(tasks: List<CampusTaskItem>)

    @Query("DELETE FROM campus_task WHERE taskId = :taskId")
    suspend fun deleteById(taskId: String)

    @Query("DELETE FROM campus_task")
    suspend fun deleteAll()
}

@Database(
    entities = [Course::class, CampusTaskItem::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun courseDao(): CourseDao
    abstract fun taskDao(): TaskDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "campus_schedule.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

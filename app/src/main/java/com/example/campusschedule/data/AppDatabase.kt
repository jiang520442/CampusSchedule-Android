package com.example.campusschedule.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.campusschedule.model.CampusTaskItem
import com.example.campusschedule.model.Course
import com.example.campusschedule.model.GradeRecord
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

@Dao
interface GradeDao {
    @Query("SELECT * FROM grade ORDER BY gradeId ASC")
    fun observeAll(): Flow<List<GradeRecord>>

    @Query("SELECT * FROM grade ORDER BY gradeId ASC")
    suspend fun listAll(): List<GradeRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(grades: List<GradeRecord>)

    @Query("DELETE FROM grade")
    suspend fun deleteAll()
}

@Database(
    entities = [Course::class, CampusTaskItem::class, GradeRecord::class],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun courseDao(): CourseDao
    abstract fun taskDao(): TaskDao
    abstract fun gradeDao(): GradeDao

    companion object {
        private const val CREATE_GRADE_TABLE = """
            CREATE TABLE IF NOT EXISTS `grade` (
                `gradeId` TEXT NOT NULL,
                `courseName` TEXT NOT NULL,
                `courseCode` TEXT NOT NULL,
                `scoreText` TEXT NOT NULL,
                `numericScore` REAL,
                `credit` REAL,
                `gradePoint` REAL,
                `courseNature` TEXT NOT NULL,
                `teachingClass` TEXT NOT NULL,
                `termLabel` TEXT NOT NULL,
                `importedAt` INTEGER NOT NULL,
                PRIMARY KEY(`gradeId`)
            )
        """

        private const val CREATE_GRADE_TABLE_V4 = """
            CREATE TABLE IF NOT EXISTS `grade_new` (
                `gradeId` TEXT NOT NULL,
                `courseName` TEXT NOT NULL,
                `courseCode` TEXT NOT NULL,
                `scoreText` TEXT NOT NULL,
                `numericScore` REAL,
                `credit` REAL,
                `gradePoint` REAL,
                `courseNature` TEXT NOT NULL,
                `teachingClass` TEXT NOT NULL,
                `termLabel` TEXT NOT NULL,
                `xnm` TEXT NOT NULL,
                `xqm` TEXT NOT NULL,
                `makeupScoreText` TEXT NOT NULL,
                `makeupNumericScore` REAL,
                `retakeScoreText` TEXT NOT NULL,
                `retakeNumericScore` REAL,
                `importedAt` INTEGER NOT NULL,
                PRIMARY KEY(`gradeId`)
            )
        """

        /** v1（仅课程/事项）→ v2：新增成绩表；v2 旧成绩版结构可能不同，v3 统一重建 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_GRADE_TABLE)
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `grade`")
                db.execSQL(CREATE_GRADE_TABLE)
            }
        }

        /** v3 → v4：新增学年学期(xnm/xqm)、补考成绩、重修成绩字段，保留已导入成绩 */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(CREATE_GRADE_TABLE_V4)
                db.execSQL(
                    """
                    INSERT INTO `grade_new` (
                        `gradeId`, `courseName`, `courseCode`, `scoreText`, `numericScore`,
                        `credit`, `gradePoint`, `courseNature`, `teachingClass`, `termLabel`,
                        `xnm`, `xqm`, `makeupScoreText`, `makeupNumericScore`,
                        `retakeScoreText`, `retakeNumericScore`, `importedAt`
                    )
                    SELECT
                        `gradeId`, `courseName`, `courseCode`, `scoreText`, `numericScore`,
                        `credit`, `gradePoint`, `courseNature`, `teachingClass`, `termLabel`,
                        '', '', '', NULL, '', NULL, `importedAt`
                    FROM `grade`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `grade`")
                db.execSQL("ALTER TABLE `grade_new` RENAME TO `grade`")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "campus_schedule.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build().also { INSTANCE = it }
            }
        }
    }
}

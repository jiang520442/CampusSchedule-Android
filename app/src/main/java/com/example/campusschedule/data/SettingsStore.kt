package com.example.campusschedule.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.campusschedule.domain.ScheduleRules
import com.example.campusschedule.model.SemesterConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "campus_settings")

/** 学期与偏好配置存储（对应鸿蒙版 SettingsRepository / Preferences） */
class SettingsStore(private val context: Context) {

    private object Keys {
        val SEMESTER_NAME = stringPreferencesKey("semesterName")
        val START_DATE = longPreferencesKey("semesterStartDate")
        val TOTAL_WEEKS = intPreferencesKey("totalWeeks")
        val REMIND_ENABLED = booleanPreferencesKey("remindEnabled")
        val REMIND_AHEAD = intPreferencesKey("remindAheadMinutes")
        val SHOW_WEEKEND = booleanPreferencesKey("showWeekend")
        val REMEMBER_ZF = booleanPreferencesKey("rememberZfAccount")
    }

    private val safeData: Flow<Preferences> = context.dataStore.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    val config: Flow<SemesterConfig> = safeData.map { prefs ->
        SemesterConfig(
            semesterName = prefs[Keys.SEMESTER_NAME] ?: "本学期",
            startDateMs = prefs[Keys.START_DATE]
                ?: ScheduleRules.mondayStartOfWeek(System.currentTimeMillis()),
            totalWeeks = (prefs[Keys.TOTAL_WEEKS] ?: 20).coerceIn(1, 30),
            remindEnabled = prefs[Keys.REMIND_ENABLED] ?: true,
            remindAheadMinutes = (prefs[Keys.REMIND_AHEAD] ?: 15).coerceIn(5, 60),
            showWeekend = prefs[Keys.SHOW_WEEKEND] ?: true
        )
    }

    val rememberZfAccount: Flow<Boolean> = safeData.map { prefs ->
        prefs[Keys.REMEMBER_ZF] ?: false
    }

    suspend fun update(config: SemesterConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SEMESTER_NAME] = config.semesterName
            prefs[Keys.START_DATE] = config.startDateMs
            prefs[Keys.TOTAL_WEEKS] = config.totalWeeks.coerceIn(1, 30)
            prefs[Keys.REMIND_ENABLED] = config.remindEnabled
            prefs[Keys.REMIND_AHEAD] = config.remindAheadMinutes.coerceIn(5, 60)
            prefs[Keys.SHOW_WEEKEND] = config.showWeekend
        }
    }

    suspend fun setRememberZfAccount(value: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.REMEMBER_ZF] = value }
    }
}

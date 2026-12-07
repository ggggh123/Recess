package com.example.personal_studio.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 学期第一周（第一周的周一）和它的来历。
 * [manual] 为 true 表示用户自己设过：同一学期里同步课表不会改它，换了学期才换成学校给的日期。
 * [schoolDate] 是最近一次同步时学校教务给的第一周，用来“恢复为学校的日期”。
 */
data class SemesterStart(val date: LocalDate, val manual: Boolean, val schoolDate: LocalDate?)

@Singleton
class SemesterPreferences @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private val keyStartDate = stringPreferencesKey("semester_start_date")
    private val keyManual = booleanPreferencesKey("semester_start_manual")
    private val keySchoolDate = stringPreferencesKey("semester_school_start")
    private val keySchoolTerm = stringPreferencesKey("semester_school_term")

    /** Null when never set (triggers SemesterStartModal on first AddCourse). */
    val startDate: Flow<LocalDate?> = dataStore.data.map { prefs ->
        prefs[keyStartDate]?.let(LocalDate::parse)
    }

    /** 设置页用：日期、是否手动设的、学校给的日期。 */
    val start: Flow<SemesterStart?> = dataStore.data.map { prefs ->
        prefs[keyStartDate]?.let(LocalDate::parse)?.let { date ->
            SemesterStart(date, prefs[keyManual] == true, prefs[keySchoolDate]?.let(LocalDate::parse))
        }
    }

    /** 用户手动设定（设置页、第一次添加课程时）。之后同一学期的同步不会改它。 */
    suspend fun setStartDate(date: LocalDate) {
        dataStore.edit {
            it[keyStartDate] = date.toString()
            it[keyManual] = true
        }
    }

    /** 放弃手动设定，改回最近一次同步时学校给的日期；没同步过就什么也不做。 */
    suspend fun useSchoolDate() {
        dataStore.edit { prefs ->
            val school = prefs[keySchoolDate] ?: return@edit
            prefs[keyStartDate] = school
            prefs[keyManual] = false
        }
    }

    /**
     * 同步课表时调用：记下学校给的第一周 [schoolDate] 和学期 [term]，返回实际使用的第一周。
     * 手动设过、而且还是同一学期（见 [keepManual]）就保留手动的日期，否则用学校的。
     */
    suspend fun applySchoolStart(term: String, schoolDate: LocalDate): LocalDate {
        var effective = schoolDate
        dataStore.edit { prefs ->
            val current = prefs[keyStartDate]?.let(LocalDate::parse)
            val keep = prefs[keyManual] == true && current != null &&
                keepManual(current, prefs[keySchoolTerm], term, schoolDate)
            if (keep) {
                effective = current!!
            } else {
                prefs[keyStartDate] = schoolDate.toString()
                prefs[keyManual] = false
            }
            prefs[keySchoolDate] = schoolDate.toString()
            prefs[keySchoolTerm] = term
        }
        return effective
    }

    companion object {
        /** 手动日期和学校日期相差不超过这么多周，才算同一学期（只在不知道上次同步的是哪个学期时用）。 */
        private const val SAME_TERM_WEEKS = 6L

        /**
         * 同步时是否保留手动设的第一周 [manual]：上次同步的学期 [lastTerm] 和这次 [term] 相同就保留；
         * 换了学期就不保留。没同步过（[lastTerm] 为 null）时，和学校给的日期相差不超过 6 周才算同一学期。
         */
        fun keepManual(manual: LocalDate, lastTerm: String?, term: String, schoolDate: LocalDate): Boolean = when (lastTerm) {
            null -> kotlin.math.abs(ChronoUnit.WEEKS.between(schoolDate, manual)) <= SAME_TERM_WEEKS
            else -> lastTerm == term
        }
    }
}

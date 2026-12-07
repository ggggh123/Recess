package com.example.personal_studio.domain.bitimport

import com.example.personal_studio.data.local.datastore.SemesterPreferences
import com.example.personal_studio.data.network.bit.dto.WeekDateDto
import java.time.LocalDate
import javax.inject.Inject

/**
 * 学期第一周：[start] 是课表实际按它排的周一（用户手动设过就是手动的），[school] 是学校教务给的。
 * 两者可能不同，所以替换导入课程时要把两个日期起算的范围都覆盖到（[windowStart] 到 [windowEnd]）。
 */
data class SemesterAnchor(val start: LocalDate, val school: LocalDate) {
    val windowStart: LocalDate get() = minOf(start, school)
    /** 25 周足够覆盖一个学期（通常 16–20 周）再留几周余量。 */
    val windowEnd: LocalDate get() = maxOf(start, school).plusWeeks(25)
}

/**
 * Resolves & persists the semester anchor (week-1 Monday) from BIT's cxzkbrq.do
 * response. The caller requests `"ZC":"1"` for the picked term, so the response
 * lists week 1's seven days with dates; the `weekday == 1` (Monday) entry is the
 * semester's first day.
 *
 * 学校给的日期会记下来；如果用户手动设过第一周、而且同步的还是同一个学期，保留手动的日期，
 * 换了学期才换成学校的（见 [SemesterPreferences.applySchoolStart]）。
 */
class ResolveSemesterAnchorUseCase @Inject constructor(
    private val semesterPrefs: SemesterPreferences,
) {
    suspend operator fun invoke(week1Days: List<WeekDateDto>, termCode: String): SemesterAnchor {
        require(week1Days.isNotEmpty()) { "week-1 day list must be non-empty" }

        val monday = week1Days.firstOrNull { it.weekday == 1 }
            ?: throw IllegalStateException("cxzkbrq response had no Monday (XQ=1) entry")
        val school = LocalDate.parse(monday.date)
        return SemesterAnchor(semesterPrefs.applySchoolStart(termCode, school), school)
    }
}

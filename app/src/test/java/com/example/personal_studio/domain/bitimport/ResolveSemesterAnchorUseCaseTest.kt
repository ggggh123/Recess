package com.example.personal_studio.domain.bitimport

import com.example.personal_studio.data.local.datastore.SemesterPreferences
import com.example.personal_studio.data.network.bit.dto.WeekDateDto
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ResolveSemesterAnchorUseCaseTest {

    @Test fun `passes the school's week-1 Monday and term to the prefs and returns the date they keep`() = runBlocking {
        val prefs = mockk<SemesterPreferences> {
            coEvery { applySchoolStart(any(), any()) } answers { secondArg() }
        }
        val useCase = ResolveSemesterAnchorUseCase(prefs)

        // cxzkbrq.do with ZC=1 returns week-1's seven days WITH dates.
        // The XQ=1 (Monday) entry is the semester start, taken verbatim.
        val anchor = useCase.invoke(
            week1Days = listOf(
                WeekDateDto(weekday = 1, date = "2026-02-23"),
                WeekDateDto(weekday = 2, date = "2026-02-24"),
                WeekDateDto(weekday = 7, date = "2026-03-01"),
            ),
            termCode = "2025-2026-2",
        )

        assertEquals(SemesterAnchor(LocalDate.of(2026, 2, 23), LocalDate.of(2026, 2, 23)), anchor)
        coVerify(exactly = 1) { prefs.applySchoolStart("2025-2026-2", LocalDate.of(2026, 2, 23)) }
    }

    @Test fun `a kept manual start widens the replacement window to cover both dates`() = runBlocking {
        val prefs = mockk<SemesterPreferences> {
            coEvery { applySchoolStart(any(), any()) } returns LocalDate.of(2026, 3, 2)
        }
        val anchor = ResolveSemesterAnchorUseCase(prefs).invoke(
            listOf(WeekDateDto(weekday = 1, date = "2026-02-23")), "2025-2026-2",
        )

        assertEquals(LocalDate.of(2026, 3, 2), anchor.start)
        assertEquals(LocalDate.of(2026, 2, 23), anchor.school)
        assertEquals(LocalDate.of(2026, 2, 23), anchor.windowStart)
        assertEquals(LocalDate.of(2026, 3, 2).plusWeeks(25), anchor.windowEnd)
    }

    @Test fun `picks the Monday entry regardless of list order`() = runBlocking {
        val prefs = mockk<SemesterPreferences> {
            coEvery { applySchoolStart(any(), any()) } answers { secondArg() }
        }
        val useCase = ResolveSemesterAnchorUseCase(prefs)

        val anchor = useCase.invoke(
            week1Days = listOf(
                WeekDateDto(weekday = 3, date = "2026-02-25"),
                WeekDateDto(weekday = 1, date = "2026-02-23"),
                WeekDateDto(weekday = 5, date = "2026-02-27"),
            ),
            termCode = "2025-2026-2",
        )

        assertEquals(LocalDate.of(2026, 2, 23), anchor.start)
    }
}

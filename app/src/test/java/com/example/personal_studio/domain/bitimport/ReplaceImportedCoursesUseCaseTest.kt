package com.example.personal_studio.domain.bitimport

import com.example.personal_studio.data.local.db.dao.TimelineDao
import com.example.personal_studio.data.local.db.entity.TimelineItemEntity
import com.example.personal_studio.domain.model.TimelineSource
import com.example.personal_studio.domain.model.TimelineType
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ReplaceImportedCoursesUseCaseTest {

    @Test fun `replaces 25-week window only and reschedules reminders`() = runBlocking {
        val dao = mockk<TimelineDao>(relaxed = true) {
            coEvery { deleteImportedInRange(any(), any()) } returns 17
        }
        val resched = mockk<com.example.personal_studio.domain.timeline.RescheduleAllUpcomingUseCase>(relaxed = true)
        val useCase = ReplaceImportedCoursesUseCase(dao, resched)
        val anchor = LocalDate.of(2026, 2, 23)
        val zone = ZoneId.of("Asia/Shanghai")
        val newItems = listOf(stubItem(1L))

        val deleted = useCase.invoke(SemesterAnchor(anchor, anchor), zone, newItems)

        assertEquals(17, deleted)
        val expectedStart = anchor.atStartOfDay(zone).toInstant().toEpochMilli()
        val expectedEnd = anchor.plusWeeks(25).atStartOfDay(zone).toInstant().toEpochMilli()
        coVerify(exactly = 1) { dao.deleteImportedInRange(expectedStart, expectedEnd) }
        coVerify(exactly = 1) { dao.insertAll(newItems) }
        io.mockk.verify(exactly = 1) { resched.invoke() }
    }

    @Test fun `a manual week 1 later than the school's clears from the school's date`() = runBlocking {
        val dao = mockk<TimelineDao>(relaxed = true)
        val useCase = ReplaceImportedCoursesUseCase(dao, mockk(relaxed = true))
        val zone = ZoneId.of("Asia/Shanghai")
        val school = LocalDate.of(2026, 9, 7)
        val manual = LocalDate.of(2026, 9, 14)

        useCase.invoke(SemesterAnchor(manual, school), zone, emptyList())

        coVerify(exactly = 1) {
            dao.deleteImportedInRange(
                school.atStartOfDay(zone).toInstant().toEpochMilli(),
                manual.plusWeeks(25).atStartOfDay(zone).toInstant().toEpochMilli(),
            )
        }
    }

    private fun stubItem(id: Long) = TimelineItemEntity(
        id = id, type = TimelineType.COURSE, title = "t", description = null,
        startAt = 0, endAt = null, isDone = false, doneAt = null,
        location = null, instructor = null, notes = null, credits = null,
        seriesId = id, periodIndex = 1, periodEndIndex = 1, weekdayCode = 1,
        weekIndexInSemester = 1, colorOverride = null,
        sourceType = TimelineSource.IMPORTED_PORTAL, sourceExternalId = null,
        kbEntryIdsJson = "[]", createdAt = 0, updatedAt = 0,
    )
}

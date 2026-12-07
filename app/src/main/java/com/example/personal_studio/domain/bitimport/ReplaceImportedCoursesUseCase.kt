package com.example.personal_studio.domain.bitimport

import com.example.personal_studio.data.local.db.dao.TimelineDao
import com.example.personal_studio.data.local.db.entity.TimelineItemEntity
import com.example.personal_studio.domain.timeline.RescheduleAllUpcomingUseCase
import java.time.ZoneId
import javax.inject.Inject

/**
 * Replacement strategy (see docs/timeline.md): wipe all IMPORTED_PORTAL rows whose
 * startAt lies in the anchor's window — from the earlier of the used and the school's
 * week-1 Monday to 25 weeks after the later one — then insert the new rows. MANUAL rows
 * in the same range are untouched. Covering both dates matters when the user set week 1
 * by hand: earlier imports may have been placed by the school's date, or the other way round.
 *
 * Reminders for the coming days are rescheduled right away, so the first classes after
 * an import are not missed.
 */
class ReplaceImportedCoursesUseCase @Inject constructor(
    private val dao: TimelineDao,
    private val rescheduleAllUpcoming: RescheduleAllUpcomingUseCase,
) {
    suspend operator fun invoke(
        anchor: SemesterAnchor,
        zone: ZoneId,
        newItems: List<TimelineItemEntity>,
    ): Int {
        val startEpoch = anchor.windowStart.atStartOfDay(zone).toInstant().toEpochMilli()
        val endEpoch = anchor.windowEnd.atStartOfDay(zone).toInstant().toEpochMilli()
        val deleted = dao.deleteImportedInRange(startEpoch, endEpoch)
        dao.insertAll(newItems)
        rescheduleAllUpcoming()
        return deleted
    }
}

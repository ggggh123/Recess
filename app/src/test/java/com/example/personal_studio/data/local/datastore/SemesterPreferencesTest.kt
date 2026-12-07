package com.example.personal_studio.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate

class SemesterPreferencesTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun newStore(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { File(tmp.newFolder(), "semester.preferences_pb") }

    private val school = LocalDate.of(2026, 9, 7)
    private val mine = LocalDate.of(2026, 9, 14)

    @Test fun `without a manual date the school's date is used and refreshed every sync`() = runTest {
        val prefs = SemesterPreferences(newStore())
        assertEquals(school, prefs.applySchoolStart("2026-2027-1", school))
        val next = LocalDate.of(2027, 2, 22)
        assertEquals(next, prefs.applySchoolStart("2026-2027-2", next))
        assertEquals(SemesterStart(next, manual = false, schoolDate = next), prefs.start.first())
    }

    @Test fun `a manual date survives syncing the same term`() = runTest {
        val prefs = SemesterPreferences(newStore())
        prefs.applySchoolStart("2026-2027-1", school)
        prefs.setStartDate(mine)

        assertEquals(mine, prefs.applySchoolStart("2026-2027-1", school))
        assertEquals(mine, prefs.startDate.first())
        assertEquals(SemesterStart(mine, manual = true, schoolDate = school), prefs.start.first())
    }

    @Test fun `a new term replaces the manual date with the school's`() = runTest {
        val prefs = SemesterPreferences(newStore())
        prefs.applySchoolStart("2026-2027-1", school)
        prefs.setStartDate(mine)

        val spring = LocalDate.of(2027, 2, 22)
        assertEquals(spring, prefs.applySchoolStart("2026-2027-2", spring))
        assertFalse(prefs.start.first()!!.manual)
    }

    @Test fun `set before any sync, it is kept when the school's date is close and dropped when far`() = runTest {
        val close = SemesterPreferences(newStore())
        close.setStartDate(mine)
        assertEquals(mine, close.applySchoolStart("2026-2027-1", school))
        assertTrue(close.start.first()!!.manual)

        val far = SemesterPreferences(newStore())
        far.setStartDate(LocalDate.of(2026, 2, 23))
        assertEquals(school, far.applySchoolStart("2026-2027-1", school))
        assertFalse(far.start.first()!!.manual)
    }

    @Test fun `going back to the school's date clears the manual flag`() = runTest {
        val prefs = SemesterPreferences(newStore())
        prefs.useSchoolDate() // 没同步过：什么也不做
        assertEquals(null, prefs.startDate.first())

        prefs.applySchoolStart("2026-2027-1", school)
        prefs.setStartDate(mine)
        prefs.useSchoolDate()
        assertEquals(SemesterStart(school, manual = false, schoolDate = school), prefs.start.first())
    }
}

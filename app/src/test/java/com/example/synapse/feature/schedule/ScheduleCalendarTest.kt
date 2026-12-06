package com.example.synapse.feature.schedule

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScheduleCalendarTest {
    @Test
    fun monthEndCellUsesTheDisplayedMonthAndBlankCellsHaveNoDate() {
        val weeks = calendarWeeks(YearMonth.of(2026, 4))

        assertEquals(LocalDate.of(2026, 4, 1), weeks.first()[3])
        assertEquals(LocalDate.of(2026, 4, 30), weeks.last()[4])
        assertNull(weeks.first()[2])
        assertNull(weeks.last()[5])
        assertEquals(30, weeks.flatten().filterNotNull().size)
    }

    @Test
    fun leapDayCellKeepsItsExactDateThroughTheRegistrationArgument() {
        val day = checkNotNull(calendarWeeks(YearMonth.of(2024, 2)).last()[4])
        val registrationDate = LocalDate.ofEpochDay(day.toEpochDay())

        assertEquals(LocalDate.of(2024, 2, 29), registrationDate)
        assertNull(calendarWeeks(YearMonth.of(2025, 2)).last()[6])
    }
}

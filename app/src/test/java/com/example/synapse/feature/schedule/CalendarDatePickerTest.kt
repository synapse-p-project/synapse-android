package com.example.synapse.feature.schedule

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarDatePickerTest {
    @Test
    fun keepsTheInitialDateWithinTheSupportedRange() {
        assertEquals(LocalDate.of(1900, 1, 1), calendarPickerStart(LocalDate.of(1899, 12, 31)))
        assertEquals(LocalDate.of(2100, 12, 31), calendarPickerStart(LocalDate.of(2101, 1, 1)))
        val selected = LocalDate.of(2026, 11, 28)
        assertEquals(selected, calendarPickerStart(selected))
    }

    @Test
    fun clampsTheDayWhenChoosingAShorterMonth() {
        assertEquals(LocalDate.of(2026, 4, 30), calendarPickerDate(YearMonth.of(2026, 4), 31))
        assertEquals(LocalDate.of(2026, 12, 31), calendarPickerDate(YearMonth.of(2026, 12), 31))
        assertEquals(LocalDate.of(2026, 11, 28), calendarPickerDate(YearMonth.of(2026, 11), 28))
    }

    @Test
    fun appliesGregorianLeapYearRules() {
        assertEquals(LocalDate.of(2024, 2, 29), calendarPickerDate(YearMonth.of(2024, 2), 31))
        assertEquals(LocalDate.of(2000, 2, 29), calendarPickerDate(YearMonth.of(2000, 2), 30))
        assertEquals(LocalDate.of(1900, 2, 28), calendarPickerDate(YearMonth.of(1900, 2), 29))
        assertEquals(LocalDate.of(2100, 2, 28), calendarPickerDate(YearMonth.of(2100, 2), 29))
    }
}

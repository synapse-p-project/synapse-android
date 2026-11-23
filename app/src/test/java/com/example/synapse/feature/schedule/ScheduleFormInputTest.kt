package com.example.synapse.feature.schedule

import com.example.synapse.feature.discovery.DiscoveredEvent
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScheduleFormInputTest {
    private val leapDay = LocalDate.of(2028, 2, 29)
    private val valid = ScheduleFormInput(" 회의 ", leapDay.toEpochDay(), 14 * 60 + 30, "", "")

    @Test
    fun validDateAndTimeAreSavedWithOptionalFieldsBlank() {
        assertEquals(DiscoveredEvent("회의", leapDay, LocalTime.of(14, 30), ""), valid.toEvent())
        assertEquals(LocalTime.MIDNIGHT, valid.copy(minuteOfDay = 0).toEvent()?.time)
        assertEquals(LocalTime.of(23, 59), valid.copy(minuteOfDay = 1439).toEvent()?.time)
    }

    @Test
    fun missingOrInvalidRequiredValuesCannotProduceAnEvent() {
        assertNull(valid.copy(title = " \n ").toEvent())
        assertNull(valid.copy(epochDay = null).toEvent())
        assertNull(valid.copy(epochDay = LocalDate.MAX.toEpochDay() + 1).toEvent())
        assertNull(valid.copy(epochDay = LocalDate.MIN.toEpochDay() - 1).toEvent())
        assertNull(valid.copy(minuteOfDay = null).toEvent())
        assertNull(valid.copy(minuteOfDay = -1).toEvent())
        assertNull(valid.copy(minuteOfDay = 1440).toEvent())
    }
}

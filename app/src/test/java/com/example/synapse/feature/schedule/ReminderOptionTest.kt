package com.example.synapse.feature.schedule

import com.example.synapse.feature.discovery.DiscoveredEvent
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderOptionTest {
    @Test
    fun offsetsCrossMidnightAndUseTheSelectedDeviceZone() {
        val event = DiscoveredEvent("회의", LocalDate.of(2027, 1, 1), LocalTime.of(0, 5), "")
        val seoul = ZoneId.of("Asia/Seoul")
        val start = Instant.parse("2026-12-31T15:05:00Z")
        assertNull(ReminderOption.None.trigger(event, seoul))
        listOf(0L, 5L, 10L, 30L, 60L, 1440L).zip(ReminderOption.entries.drop(1)).forEach { (minutes, option) ->
            assertEquals(start.minus(Duration.ofMinutes(minutes)), option.trigger(event, seoul))
        }
        assertEquals(Instant.parse("2027-01-01T00:05:00Z"), ReminderOption.AtStart.trigger(event, ZoneId.of("UTC")))
    }

    @Test
    fun delayedDeliveryOmitsTheOriginalCountdown() {
        assertEquals("10분 후 일정이 시작돼요!", ReminderOption.TenMinutes.notificationTitle(0))
        assertEquals("1시간 후 일정이 시작돼요!", ReminderOption.OneHour.notificationTitle(1_000))
        assertEquals("일정이 시작될 시간이에요!", ReminderOption.AtStart.notificationTitle(0))
        assertEquals("일정 알림", ReminderOption.TenMinutes.notificationTitle(60_000))
    }
}

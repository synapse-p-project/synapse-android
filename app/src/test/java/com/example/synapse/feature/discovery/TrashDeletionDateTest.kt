package com.example.synapse.feature.discovery

import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class TrashDeletionDateTest {
    @Test
    fun omitsTheYearForCurrentLocalYear() {
        val deleted = ZonedDateTime.parse("2026-12-06T12:09:00+09:00[Asia/Seoul]")
        assertEquals("12월 6일 · 오후 12:09", formatTrashDeletionDate(deleted, 2026))
    }

    @Test
    fun includesTheYearForEarlierDatesAndKeepsMorningMarker() {
        val deleted = ZonedDateTime.parse("2025-12-31T09:03:00+09:00[Asia/Seoul]")
        assertEquals("2025년 12월 31일 · 오전 9:03", formatTrashDeletionDate(deleted, 2026))
    }
}

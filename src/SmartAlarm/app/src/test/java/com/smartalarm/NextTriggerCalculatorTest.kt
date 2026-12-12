package com.smartalarm

import com.smartalarm.domain.model.Alarm
import com.smartalarm.domain.state.NextTriggerCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class NextTriggerCalculatorTest {

    private val utc = ZoneId.of("UTC")

    @Test
    fun `one-time alarm later today triggers same day`() {
        val now = ZonedDateTime.of(2026, 12, 14, 7, 0, 0, 0, utc) // Monday 07:00
        val alarm = Alarm(hour = 8, minute = 30, daysOfWeek = emptySet(), zoneId = "UTC")

        val next = ZonedDateTime.ofInstant(
            Instant.ofEpochMilli(NextTriggerCalculator.calculateNextTriggerMillis(alarm, now)),
            utc
        )
        assertEquals(ZonedDateTime.of(2026, 12, 14, 8, 30, 0, 0, utc), next)
    }

    @Test
    fun `one-time alarm already passed today triggers tomorrow`() {
        val now = ZonedDateTime.of(2026, 12, 14, 9, 0, 0, 0, utc)
        val alarm = Alarm(hour = 8, minute = 30, daysOfWeek = emptySet(), zoneId = "UTC")

        val next = ZonedDateTime.ofInstant(
            Instant.ofEpochMilli(NextTriggerCalculator.calculateNextTriggerMillis(alarm, now)),
            utc
        )
        assertEquals(ZonedDateTime.of(2026, 12, 15, 8, 30, 0, 0, utc), next)
    }

    @Test
    fun `recurring alarm skips unselected days and wraps across week`() {
        // Friday 2026-12-18 at 10:00; Mon (1) & Wed (3) at 07:15 -> Mon 2026-12-21
        val now = ZonedDateTime.of(2026, 12, 18, 10, 0, 0, 0, utc)
        val alarm = Alarm(hour = 7, minute = 15, daysOfWeek = setOf(1, 3), zoneId = "UTC")

        val next = ZonedDateTime.ofInstant(
            Instant.ofEpochMilli(NextTriggerCalculator.calculateNextTriggerMillis(alarm, now)),
            utc
        )
        assertEquals(ZonedDateTime.of(2026, 12, 21, 7, 15, 0, 0, utc), next)
    }

    @Test
    fun `countdown formats earliest enabled alarm`() {
        val now = ZonedDateTime.of(2026, 12, 14, 7, 0, 0, 0, utc)
        val alarms = listOf(
            Alarm(hour = 9, minute = 30, isEnabled = true, zoneId = "UTC"),
            Alarm(hour = 7, minute = 15, isEnabled = false, zoneId = "UTC")
        )
        assertEquals("Next alarm in 2h 30m", NextTriggerCalculator.formatCountdownToNextAlarm(alarms, now))
    }
}

package com.smartalarm.domain.state

import com.smartalarm.domain.model.Alarm
import java.time.ZoneId
import java.time.ZonedDateTime

object NextTriggerCalculator {

    /**
     * Computes next trigger epoch millis using Alarm's hour, minute, daysOfWeek (1=Mon..7=Sun), and zoneId.
     */
    fun calculateNextTriggerMillis(
        alarm: Alarm,
        now: ZonedDateTime = ZonedDateTime.now(resolveZone(alarm.zoneId))
    ): Long {
        val zone = resolveZone(alarm.zoneId)
        val zonedNow = now.withZoneSameInstant(zone)
        val baseCandidate = zonedNow
            .withHour(alarm.hour)
            .withMinute(alarm.minute)
            .withSecond(0)
            .withNano(0)

        if (alarm.daysOfWeek.isEmpty()) {
            val trigger = if (baseCandidate.isAfter(zonedNow)) {
                baseCandidate
            } else {
                baseCandidate.plusDays(1)
            }
            return trigger.toInstant().toEpochMilli()
        }

        for (dayOffset in 0L..7L) {
            val candidate = baseCandidate.plusDays(dayOffset)
            val isoDay = candidate.dayOfWeek.value // 1 = Mon .. 7 = Sun
            if (alarm.daysOfWeek.contains(isoDay) && candidate.isAfter(zonedNow)) {
                return candidate.toInstant().toEpochMilli()
            }
        }

        return baseCandidate.plusDays(1).toInstant().toEpochMilli()
    }

    fun formatCountdownToNextAlarm(
        alarms: List<Alarm>,
        now: ZonedDateTime = ZonedDateTime.now()
    ): String {
        val armed = alarms.filter { it.isEnabled }
        if (armed.isEmpty()) return "No active alarms"

        val nowMillis = now.toInstant().toEpochMilli()
        val earliestMillis = armed.minOf { calculateNextTriggerMillis(it, now) }
        val diffMinutes = ((earliestMillis - nowMillis).coerceAtLeast(0L) + 59_999L) / 60_000L
        val days = diffMinutes / (24 * 60)
        val hours = (diffMinutes % (24 * 60)) / 60
        val minutes = diffMinutes % 60

        return when {
            days > 0 -> "Next alarm in ${days}d ${hours}h ${minutes}m"
            hours > 0 -> "Next alarm in ${hours}h ${minutes}m"
            minutes > 0 -> "Next alarm in ${minutes}m"
            else -> "Next alarm in < 1m"
        }
    }

    private fun resolveZone(zoneId: String): ZoneId =
        runCatching { ZoneId.of(zoneId) }.getOrDefault(ZoneId.systemDefault())
}

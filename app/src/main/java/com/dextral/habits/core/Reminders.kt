package com.dextral.habits.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Reminder timing: a set of fixed minutes-of-day plus an optional "every N minutes inside a waking window" series.
 * All times are wall-clock in the user's zone, so a 09:00 reminder stays at 09:00 local across DST changes.
 */
data class ReminderSpec(
    val enabled: Boolean,
    val fixedMinutes: List<Int> = emptyList(),
    val intervalMinutes: Int = 0,
    val windowStartMinute: Int = 8 * 60,
    val windowEndMinute: Int = 22 * 60,
) {
    /** Sorted distinct minutes of day (0..1439) at which a reminder fires on a reminder day. */
    fun minutesOfDay(): List<Int> {
        val set = sortedSetOf<Int>()
        fixedMinutes.filter { it in 0..1439 }.forEach { set += it }
        if (intervalMinutes >= 15 && windowEndMinute >= windowStartMinute) {
            var m = windowStartMinute
            while (m <= windowEndMinute && m <= 1439) {
                set += m
                m += intervalMinutes
            }
        }
        return set.toList()
    }
}

object ReminderCalc {
    const val SEARCH_DAYS = 8

    private fun at(date: LocalDate, minute: Int, zone: ZoneId): Instant =
        // atZone resolves a DST gap by moving forward and an overlap by taking the earlier offset.
        date.atTime(minute / 60, minute % 60).atZone(zone).toInstant()

    /** First reminder instant strictly after [after] on a day accepted by [isDay], or null. */
    fun nextTrigger(spec: ReminderSpec, after: Instant, zone: ZoneId, isDay: (LocalDate) -> Boolean): Instant? {
        if (!spec.enabled) return null
        val minutes = spec.minutesOfDay()
        if (minutes.isEmpty()) return null
        val startDate = after.atZone(zone).toLocalDate().minusDays(1) // zone offsets can shift the local date
        for (offset in 0..SEARCH_DAYS) {
            val date = startDate.plusDays(offset.toLong())
            if (!isDay(date)) continue
            for (m in minutes) {
                val t = at(date, m, zone)
                if (t.isAfter(after)) return t
            }
        }
        return null
    }

    /** All reminder instants in (fromExclusive, toInclusive]; used to catch up after the device slept or was killed. */
    fun triggersBetween(spec: ReminderSpec, fromExclusive: Instant, toInclusive: Instant, zone: ZoneId, isDay: (LocalDate) -> Boolean): List<Instant> {
        if (!spec.enabled || !toInclusive.isAfter(fromExclusive)) return emptyList()
        val minutes = spec.minutesOfDay()
        val out = mutableListOf<Instant>()
        var date = fromExclusive.atZone(zone).toLocalDate().minusDays(1)
        val last = toInclusive.atZone(zone).toLocalDate().plusDays(1)
        while (!date.isAfter(last)) {
            if (isDay(date)) for (m in minutes) {
                val t = at(date, m, zone)
                if (t.isAfter(fromExclusive) && !t.isAfter(toInclusive)) out += t
            }
            date = date.plusDays(1)
        }
        return out.distinct().sorted()
    }

    fun parseMinutes(csv: String): List<Int> = csv.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 0..1439 }.distinct().sorted()
    fun formatMinutes(list: List<Int>): String = list.sorted().joinToString(",")
    fun formatClock(minute: Int): String = "%02d:%02d".format(minute / 60, minute % 60)
}

/** The user's local calendar day for an instant. */
fun Instant.localDate(zone: ZoneId): LocalDate = atZone(zone).toLocalDate()

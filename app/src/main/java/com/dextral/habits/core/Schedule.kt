package com.dextral.habits.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class ScheduleType { DAILY, WEEKDAYS, TIMES_PER_WEEK }

/**
 * When a habit is expected. Pure logic on [LocalDate]s (the user's local calendar day), so it is independent of
 * DST: a 23- or 25-hour day is still exactly one day.
 *
 * [weekdayMask]: bit 0 = Monday ... bit 6 = Sunday. Weeks start on Monday everywhere in this app.
 */
data class Schedule(
    val type: ScheduleType,
    val weekdayMask: Int = ALL_DAYS,
    val timesPerWeek: Int = 3,
) {
    /** Days on which this habit is "scheduled". A times-per-week habit may be done on any day. */
    fun isScheduledOn(date: LocalDate): Boolean = when (type) {
        ScheduleType.DAILY, ScheduleType.TIMES_PER_WEEK -> true
        ScheduleType.WEEKDAYS -> weekdayMask and (1 shl (date.dayOfWeek.value - 1)) != 0
    }

    /** Whether a reminder on [date] still makes sense, given the completed dates. */
    fun isDue(date: LocalDate, completed: Set<LocalDate>): Boolean {
        if (date in completed) return false
        return when (type) {
            ScheduleType.TIMES_PER_WEEK -> completedInWeek(date, completed) < timesPerWeek.coerceAtLeast(1)
            else -> isScheduledOn(date)
        }
    }

    companion object {
        const val ALL_DAYS = 0b1111111
        fun weekdayBit(day: DayOfWeek) = 1 shl (day.value - 1)
    }
}

fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

fun completedInWeek(date: LocalDate, completed: Set<LocalDate>): Int {
    val start = weekStart(date)
    return (0..6).count { start.plusDays(it.toLong()) in completed }
}

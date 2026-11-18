package com.dextral.habits.core

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class StreakUnit { DAYS, WEEKS }

data class StreakResult(val current: Int, val best: Int, val unit: StreakUnit)

/**
 * Streak rules:
 * - Daily / weekday habits: consecutive *scheduled* days that were completed. Unscheduled days neither break nor
 *   extend the run (but a completion on one still adds to it). Today not yet done does not break the streak;
 *   it only breaks once the day is over.
 * - Times-per-week habits: consecutive Monday-based weeks with at least `timesPerWeek` completions. The current
 *   week is pending until it is met, and is then counted.
 * [completed] holds the days whose count reached the target.
 */
fun computeStreak(schedule: Schedule, completed: Set<LocalDate>, today: LocalDate): StreakResult {
    val weekly = schedule.type == ScheduleType.TIMES_PER_WEEK
    val first = completed.filter { !it.isAfter(today) }.minOrNull()
        ?: return StreakResult(0, 0, if (weekly) StreakUnit.WEEKS else StreakUnit.DAYS)
    return if (weekly) weeklyStreak(schedule, completed, first, today) else dailyStreak(schedule, completed, first, today)
}

private fun dailyStreak(schedule: Schedule, completed: Set<LocalDate>, first: LocalDate, today: LocalDate): StreakResult {
    var run = 0
    var best = 0
    var d = first
    while (!d.isAfter(today)) {
        when {
            d in completed -> run++
            !schedule.isScheduledOn(d) -> Unit
            d == today -> Unit // can still be done
            else -> run = 0
        }
        if (run > best) best = run
        d = d.plusDays(1)
    }
    return StreakResult(run, best, StreakUnit.DAYS)
}

private fun weeklyStreak(schedule: Schedule, completed: Set<LocalDate>, first: LocalDate, today: LocalDate): StreakResult {
    val need = schedule.timesPerWeek.coerceAtLeast(1)
    val thisWeek = weekStart(today)
    var w = weekStart(first)
    var run = 0
    var best = 0
    while (!w.isAfter(thisWeek)) {
        val met = completedInWeek(w, completed) >= need
        when {
            met -> run++
            w == thisWeek -> Unit
            else -> run = 0
        }
        if (run > best) best = run
        w = w.plusWeeks(1)
    }
    return StreakResult(run, best, StreakUnit.WEEKS)
}

/**
 * Completion rate in 0..1 over [from]..[to] (inclusive; clamped to start at [createdOn]). Null if nothing was expected.
 * Daily/weekday: completed scheduled days / scheduled days. Times-per-week: per week, min(done, quota prorated to the
 * days of that week inside the range) / prorated quota.
 */
fun completionRate(schedule: Schedule, completed: Set<LocalDate>, from: LocalDate, to: LocalDate, createdOn: LocalDate): Double? {
    val start = if (from.isBefore(createdOn)) createdOn else from
    if (start.isAfter(to)) return null
    if (schedule.type != ScheduleType.TIMES_PER_WEEK) {
        var expected = 0
        var done = 0
        var d = start
        while (!d.isAfter(to)) {
            if (schedule.isScheduledOn(d)) {
                expected++
                if (d in completed) done++
            }
            d = d.plusDays(1)
        }
        return if (expected == 0) null else done.toDouble() / expected
    }
    var expected = 0.0
    var achieved = 0.0
    var w = weekStart(start)
    while (!w.isAfter(to)) {
        val a = maxOf(w, start)
        val b = minOf(w.plusDays(6), to)
        val days = ChronoUnit.DAYS.between(a, b).toInt() + 1
        val done = generateSequence(a) { it.plusDays(1) }.takeWhile { !it.isAfter(b) }.count { it in completed }
        val quota = schedule.timesPerWeek.coerceAtLeast(1) * days / 7.0
        expected += quota
        achieved += minOf(done.toDouble(), quota)
        w = w.plusWeeks(1)
    }
    return if (expected == 0.0) null else (achieved / expected).coerceIn(0.0, 1.0)
}

enum class DayStatus { DONE, PARTIAL, MISSED, REST, FUTURE, BEFORE_START }

/** Heat-map cell state for one day. [count] is the logged amount, [target] the daily target. */
fun dayStatus(schedule: Schedule, date: LocalDate, today: LocalDate, createdOn: LocalDate, count: Int, target: Int): DayStatus = when {
    date.isAfter(today) -> DayStatus.FUTURE
    count >= target.coerceAtLeast(1) -> DayStatus.DONE
    count > 0 -> DayStatus.PARTIAL
    date.isBefore(createdOn) -> DayStatus.BEFORE_START
    schedule.type == ScheduleType.TIMES_PER_WEEK -> DayStatus.REST // off days are fine for "X per week"
    !schedule.isScheduledOn(date) -> DayStatus.REST
    date == today -> DayStatus.REST // still open
    else -> DayStatus.MISSED
}

/** Completion rate per weekday (index 0 = Monday) over [from]..[to]; null where the weekday was never scheduled. */
fun weekdayBreakdown(schedule: Schedule, completed: Set<LocalDate>, from: LocalDate, to: LocalDate, createdOn: LocalDate): List<Double?> {
    val exp = IntArray(7)
    val done = IntArray(7)
    var d = if (from.isBefore(createdOn)) createdOn else from
    while (!d.isAfter(to)) {
        if (schedule.isScheduledOn(d)) {
            val i = d.dayOfWeek.value - 1
            exp[i]++
            if (d in completed) done[i]++
        }
        d = d.plusDays(1)
    }
    return (0..6).map { if (exp[it] == 0) null else done[it].toDouble() / exp[it] }
}

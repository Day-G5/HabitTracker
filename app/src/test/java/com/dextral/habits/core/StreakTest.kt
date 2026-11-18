package com.dextral.habits.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class StreakTest {
    // 2026-11-16 is a Monday.
    private val mon = LocalDate.of(2026, 11, 16)
    private val daily = Schedule(ScheduleType.DAILY)
    private fun days(vararg offsets: Int) = offsets.map { mon.plusDays(it.toLong()) }.toSet()

    @Test fun emptyHistoryIsZero() {
        assertEquals(StreakResult(0, 0, StreakUnit.DAYS), computeStreak(daily, emptySet(), mon))
    }

    @Test fun dailyStreakCountsThroughToday() {
        val r = computeStreak(daily, days(0, 1, 2), mon.plusDays(2))
        assertEquals(3, r.current); assertEquals(3, r.best)
    }

    @Test fun todayNotDoneYetDoesNotBreakStreak() {
        val r = computeStreak(daily, days(0, 1, 2), mon.plusDays(3))
        assertEquals(3, r.current)
    }

    @Test fun missedDayBreaksStreakAndBestIsKept() {
        // done Mon,Tue,Wed, missed Thu, done Fri; today = Sat
        val r = computeStreak(daily, days(0, 1, 2, 4), mon.plusDays(5))
        assertEquals(1, r.current); assertEquals(3, r.best)
    }

    @Test fun missedYesterdayMeansZeroCurrent() {
        val r = computeStreak(daily, days(0, 1), mon.plusDays(3))
        assertEquals(0, r.current); assertEquals(2, r.best)
    }

    @Test fun weekdaySchedule_skipsUnscheduledDays() {
        // Mon/Wed/Fri habit, done all three, today is Saturday: unscheduled Tue/Thu must not break it.
        val s = Schedule(ScheduleType.WEEKDAYS, 0b0010101)
        val r = computeStreak(s, days(0, 2, 4), mon.plusDays(5))
        assertEquals(3, r.current)
        // and a missed scheduled Wednesday does break it
        val r2 = computeStreak(s, days(0, 4), mon.plusDays(5))
        assertEquals(1, r2.current); assertEquals(1, r2.best)
    }

    @Test fun weekdaySchedule_bonusDoneOnRestDayExtendsRun() {
        val s = Schedule(ScheduleType.WEEKDAYS, 0b0000001) // Mondays only
        val r = computeStreak(s, days(0, 1), mon.plusDays(2))
        assertEquals(2, r.current)
    }

    @Test fun timesPerWeek_countsWeeksMeetingQuota() {
        val s = Schedule(ScheduleType.TIMES_PER_WEEK, timesPerWeek = 3)
        val w1 = mon.minusWeeks(2)
        val w2 = mon.minusWeeks(1)
        val done = setOf(w1, w1.plusDays(2), w1.plusDays(4), w2, w2.plusDays(1), w2.plusDays(3), mon)
        val r = computeStreak(s, done, mon.plusDays(1)) // current week has only 1 of 3: pending, not broken
        assertEquals(2, r.current); assertEquals(2, r.best); assertEquals(StreakUnit.WEEKS, r.unit)
    }

    @Test fun timesPerWeek_missedWeekResets() {
        val s = Schedule(ScheduleType.TIMES_PER_WEEK, timesPerWeek = 2)
        val w1 = mon.minusWeeks(3)
        val w3 = mon.minusWeeks(1)
        val done = setOf(w1, w1.plusDays(1), w3, w3.plusDays(1)) // week -2 missing
        val r = computeStreak(s, done, mon.plusDays(2))
        assertEquals(1, r.current); assertEquals(1, r.best)
    }

    @Test fun timesPerWeek_currentWeekCountsOnceMet() {
        val s = Schedule(ScheduleType.TIMES_PER_WEEK, timesPerWeek = 2)
        val r = computeStreak(s, days(0, 1), mon.plusDays(1))
        assertEquals(1, r.current)
    }

    @Test fun weekStartIsMonday() {
        assertEquals(mon, weekStart(LocalDate.of(2026, 11, 22))) // Sunday
        assertEquals(mon, weekStart(mon))
    }

    @Test fun isDue_rules() {
        val s = Schedule(ScheduleType.WEEKDAYS, 0b0000001)
        assertTrue(s.isDue(mon, emptySet()))
        assertFalse(s.isDue(mon, setOf(mon)))
        assertFalse(s.isDue(mon.plusDays(1), emptySet()))
        val w = Schedule(ScheduleType.TIMES_PER_WEEK, timesPerWeek = 2)
        assertTrue(w.isDue(mon.plusDays(2), setOf(mon)))
        assertFalse(w.isDue(mon.plusDays(2), setOf(mon, mon.plusDays(1))))
    }

    @Test fun completionRate_daily() {
        // 7-day window, 5 done -> 5/7
        val r = completionRate(daily, days(0, 1, 2, 3, 4), mon, mon.plusDays(6), mon.minusDays(30))!!
        assertEquals(5.0 / 7, r, 1e-9)
    }

    @Test fun completionRate_ignoresDaysBeforeCreation() {
        val r = completionRate(daily, days(5, 6), mon, mon.plusDays(6), mon.plusDays(5))!!
        assertEquals(1.0, r, 1e-9)
        assertNull(completionRate(daily, emptySet(), mon, mon.plusDays(2), mon.plusDays(10)))
    }

    @Test fun completionRate_weekdaysOnlyCountsScheduled() {
        val s = Schedule(ScheduleType.WEEKDAYS, 0b0000011) // Mon, Tue
        val r = completionRate(s, days(0), mon, mon.plusDays(6), mon.minusDays(9))!!
        assertEquals(0.5, r, 1e-9)
    }

    @Test fun completionRate_timesPerWeek_fullWeek() {
        val s = Schedule(ScheduleType.TIMES_PER_WEEK, timesPerWeek = 4)
        val r = completionRate(s, days(0, 2), mon, mon.plusDays(6), mon.minusDays(9))!!
        assertEquals(0.5, r, 1e-9)
        val capped = completionRate(s, days(0, 1, 2, 3, 4, 5), mon, mon.plusDays(6), mon.minusDays(9))!!
        assertEquals(1.0, capped, 1e-9)
    }

    @Test fun dayStatus_cases() {
        val today = mon.plusDays(3)
        assertEquals(DayStatus.FUTURE, dayStatus(daily, today.plusDays(1), today, mon, 0, 1))
        assertEquals(DayStatus.DONE, dayStatus(daily, mon, today, mon, 8, 8))
        assertEquals(DayStatus.PARTIAL, dayStatus(daily, mon, today, mon, 3, 8))
        assertEquals(DayStatus.MISSED, dayStatus(daily, mon.plusDays(1), today, mon, 0, 1))
        assertEquals(DayStatus.REST, dayStatus(daily, today, today, mon, 0, 1))
        assertEquals(DayStatus.BEFORE_START, dayStatus(daily, mon.minusDays(1), today, mon, 0, 1))
    }

    @Test fun weekdayBreakdown_nullForUnscheduled() {
        val s = Schedule(ScheduleType.WEEKDAYS, 0b0000001)
        val b = weekdayBreakdown(s, days(0), mon, mon.plusDays(13), mon.minusDays(1))
        assertEquals(0.5, b[0]!!, 1e-9)
        assertNull(b[1])
    }

    // ---- time zone / DST ----

    @Test fun localDateUsesTheUsersZone() {
        val instant = Instant.parse("2026-11-17T23:30:00Z")
        assertEquals(LocalDate.of(2026, 11, 17), instant.localDate(ZoneId.of("UTC")))
        assertEquals(LocalDate.of(2026, 11, 18), instant.localDate(ZoneId.of("Asia/Tokyo")))
        assertEquals(LocalDate.of(2026, 11, 17), instant.localDate(ZoneId.of("America/Los_Angeles")))
    }

    @Test fun streakSurvivesDstShortAndLongDays() {
        // US spring forward 2026-03-08 (23h day) and fall back 2026-11-01 (25h day): still one calendar day each.
        val spring = LocalDate.of(2026, 3, 7)
        val springRun = (0..3).map { spring.plusDays(it.toLong()) }.toSet()
        assertEquals(4, computeStreak(daily, springRun, spring.plusDays(3)).current)
        val fall = LocalDate.of(2026, 10, 31)
        val fallRun = (0..3).map { fall.plusDays(it.toLong()) }.toSet()
        assertEquals(4, computeStreak(daily, fallRun, fall.plusDays(3)).current)
    }

    @Test fun lateNightCompletionBelongsToLocalDay() {
        val ny = ZoneId.of("America/New_York")
        // 23:30 local on the spring-forward day is 03:30Z next day, but is still 2026-03-08 locally.
        val t = LocalDate.of(2026, 3, 8).atTime(23, 30).atZone(ny).toInstant()
        assertEquals(LocalDate.of(2026, 3, 8), t.localDate(ny))
    }
}

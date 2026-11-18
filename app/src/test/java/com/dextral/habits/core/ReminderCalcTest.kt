package com.dextral.habits.core

import com.dextral.habits.data.EntryEntity
import com.dextral.habits.data.HabitEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ReminderCalcTest {
    private val utc = ZoneId.of("UTC")
    private val ny = ZoneId.of("America/New_York")
    private fun at(zone: ZoneId, y: Int, m: Int, d: Int, hh: Int, mm: Int) = LocalDate.of(y, m, d).atTime(hh, mm).atZone(zone).toInstant()
    private val always: (LocalDate) -> Boolean = { true }

    @Test fun intervalSlotsWithinWindow() {
        val spec = ReminderSpec(true, intervalMinutes = 120, windowStartMinute = 8 * 60, windowEndMinute = 20 * 60)
        assertEquals(listOf(480, 600, 720, 840, 960, 1080, 1200), spec.minutesOfDay())
    }

    @Test fun windowEndIsInclusiveAndPartialIntervalDropped() {
        val spec = ReminderSpec(true, intervalMinutes = 180, windowStartMinute = 480, windowEndMinute = 1000)
        assertEquals(listOf(480, 660, 840), spec.minutesOfDay())
    }

    @Test fun fixedAndIntervalMergeSortedDistinct() {
        val spec = ReminderSpec(true, fixedMinutes = listOf(600, 1300, 600), intervalMinutes = 120, windowStartMinute = 480, windowEndMinute = 720)
        assertEquals(listOf(480, 600, 720, 1300), spec.minutesOfDay())
    }

    @Test fun invalidIntervalAndEmptyWindow() {
        assertTrue(ReminderSpec(true, intervalMinutes = 5).minutesOfDay().isEmpty())
        assertTrue(ReminderSpec(true, intervalMinutes = 60, windowStartMinute = 900, windowEndMinute = 800).minutesOfDay().isEmpty())
    }

    @Test fun nextTriggerSameDayThenNextDay() {
        val spec = ReminderSpec(true, fixedMinutes = listOf(9 * 60, 20 * 60))
        assertEquals(at(utc, 2026, 11, 17, 20, 0), ReminderCalc.nextTrigger(spec, at(utc, 2026, 11, 17, 9, 0), utc, always))
        assertEquals(at(utc, 2026, 11, 18, 9, 0), ReminderCalc.nextTrigger(spec, at(utc, 2026, 11, 17, 20, 0), utc, always))
    }

    @Test fun nextTriggerIsStrictlyAfter() {
        val spec = ReminderSpec(true, fixedMinutes = listOf(540))
        val t = ReminderCalc.nextTrigger(spec, at(utc, 2026, 11, 17, 8, 59), utc, always)
        assertEquals(at(utc, 2026, 11, 17, 9, 0), t)
        assertEquals(at(utc, 2026, 11, 18, 9, 0), ReminderCalc.nextTrigger(spec, t!!, utc, always))
    }

    @Test fun disabledOrEmptyHasNoTrigger() {
        assertNull(ReminderCalc.nextTrigger(ReminderSpec(false, listOf(540)), Instant.now(), utc, always))
        assertNull(ReminderCalc.nextTrigger(ReminderSpec(true), Instant.now(), utc, always))
    }

    @Test fun nextTriggerSkipsUnscheduledWeekdays() {
        // Mondays only. 2026-11-17 is Tuesday -> next is Monday 2026-11-23.
        val s = Schedule(ScheduleType.WEEKDAYS, 0b0000001)
        val spec = ReminderSpec(true, listOf(540))
        val t = ReminderCalc.nextTrigger(spec, at(utc, 2026, 11, 17, 12, 0), utc) { s.isScheduledOn(it) }
        assertEquals(at(utc, 2026, 11, 23, 9, 0), t)
        assertEquals(DayOfWeek.MONDAY, t!!.atZone(utc).dayOfWeek)
    }

    @Test fun noScheduledDayWithinSearchWindowReturnsNull() {
        assertNull(ReminderCalc.nextTrigger(ReminderSpec(true, listOf(540)), Instant.now(), utc) { false })
    }

    @Test fun wallClockStaysAcrossDstChange() {
        // NY spring forward 2026-03-08: 09:00 local is 14:00Z before and 13:00Z after.
        val spec = ReminderSpec(true, listOf(540))
        val before = ReminderCalc.nextTrigger(spec, at(ny, 2026, 3, 7, 10, 0), ny, always)!!
        val after = ReminderCalc.nextTrigger(spec, before, ny, always)!!
        assertEquals(Instant.parse("2026-03-08T13:00:00Z"), before)
        assertEquals(Instant.parse("2026-03-09T13:00:00Z"), after)
        assertEquals(Instant.parse("2026-03-07T14:00:00Z"), ReminderCalc.nextTrigger(spec, at(ny, 2026, 3, 7, 8, 0), ny, always))
    }

    @Test fun reminderInsideDstGapMovesForward() {
        // 02:30 does not exist on 2026-03-08 in New York; it fires at 03:30 local (07:30Z).
        val spec = ReminderSpec(true, listOf(150))
        val t = ReminderCalc.nextTrigger(spec, at(ny, 2026, 3, 8, 0, 0), ny, always)!!
        assertEquals(Instant.parse("2026-03-08T07:30:00Z"), t)
    }

    @Test fun reminderInsideDstOverlapFiresOnce() {
        // 01:30 happens twice on 2026-11-01; we want exactly one reminder that day.
        val spec = ReminderSpec(true, listOf(90))
        val list = ReminderCalc.triggersBetween(spec, at(ny, 2026, 11, 1, 0, 0), at(ny, 2026, 11, 1, 23, 59), ny, always)
        assertEquals(1, list.size)
    }

    @Test fun timeZoneChangeShiftsInstant() {
        val spec = ReminderSpec(true, listOf(540))
        val now = Instant.parse("2026-11-17T00:00:00Z")
        assertEquals(Instant.parse("2026-11-17T09:00:00Z"), ReminderCalc.nextTrigger(spec, now, utc, always))
        // Same wall-clock in Tokyo (UTC+9) is 00:00Z on the 17th, strictly after "now" is the next day's.
        val tokyo = ZoneId.of("Asia/Tokyo")
        assertEquals(Instant.parse("2026-11-18T00:00:00Z"), ReminderCalc.nextTrigger(spec, now, tokyo, always))
    }

    @Test fun triggersBetweenCatchUpWindow() {
        val spec = ReminderSpec(true, intervalMinutes = 120, windowStartMinute = 480, windowEndMinute = 1200)
        val list = ReminderCalc.triggersBetween(spec, at(utc, 2026, 11, 17, 9, 30), at(utc, 2026, 11, 17, 14, 0), utc, always)
        assertEquals(listOf(at(utc, 2026, 11, 17, 10, 0), at(utc, 2026, 11, 17, 12, 0), at(utc, 2026, 11, 17, 14, 0)), list)
        assertTrue(ReminderCalc.triggersBetween(spec, at(utc, 2026, 11, 17, 14, 0), at(utc, 2026, 11, 17, 14, 0), utc, always).isEmpty())
    }

    @Test fun triggersBetweenAcrossMidnight() {
        val spec = ReminderSpec(true, listOf(23 * 60 + 30, 30))
        val list = ReminderCalc.triggersBetween(spec, at(utc, 2026, 11, 17, 23, 0), at(utc, 2026, 11, 18, 1, 0), utc, always)
        assertEquals(listOf(at(utc, 2026, 11, 17, 23, 30), at(utc, 2026, 11, 18, 0, 30)), list)
    }

    @Test fun parseAndFormatMinutes() {
        assertEquals(listOf(60, 480), ReminderCalc.parseMinutes("480, 60,abc,480,5000"))
        assertEquals("060,480".replace("060", "60"), ReminderCalc.formatMinutes(listOf(480, 60)))
        assertEquals("08:05", ReminderCalc.formatClock(485))
    }

    @Test fun backupRoundTrip() {
        val h = HabitEntity(id = 7, name = "Read", iconKey = "book", colorIdx = 3, scheduleType = 2, timesPerWeek = 4, targetCount = 20, unitLabel = "pages",
            createdEpochDay = 20000, reminderEnabled = true, reminderTimes = "540,1200")
        val water = HabitEntity(id = 1, name = "Water", isWater = true, targetCount = 2000, unitLabel = "ml", createdEpochDay = 20000, reminderIntervalMin = 120)
        val data = BackupData(listOf(water, h), listOf(EntryEntity(7, 20001, 20), EntryEntity(1, 20001, 750)), 330)
        val back = BackupCodec.decode(BackupCodec.encode(data, 123L))
        assertEquals(data.habits, back.habits)
        assertEquals(data.entries, back.entries)
        assertEquals(330, back.glassMl)
    }

    @Test fun backupRejectsBadFiles() {
        for (bad in listOf("not json", "{}", """{"format":"habit-tracker-backup","version":99,"habits":[],"entries":[]}""", """{"format":"x","version":1}""")) {
            try { BackupCodec.decode(bad); fail("should reject: $bad") } catch (_: BackupException) { }
        }
    }

    @Test fun backupDropsOrphanEntriesAndClampsValues() {
        val json = """{"format":"habit-tracker-backup","version":1,"glassMl":99999,
            "habits":[{"id":1,"name":"A","created":1,"target":-5,"interval":3,"times":"9999,60"}],
            "entries":[[1,5,2],[2,5,2]]}"""
        val d = BackupCodec.decode(json)
        assertEquals(1, d.entries.size)
        assertEquals(1, d.habits[0].targetCount)
        assertEquals(0, d.habits[0].reminderIntervalMin)
        assertEquals("60", d.habits[0].reminderTimes)
        assertEquals(2000, d.glassMl)
    }
}

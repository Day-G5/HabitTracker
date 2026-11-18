package com.dextral.habits.data

import androidx.room.withTransaction
import com.dextral.habits.core.BackupData
import com.dextral.habits.core.BackupCodec
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class HabitRepository(private val db: HabitDatabase, private val prefs: Prefs) {
    private val dao = db.dao()

    val habits: Flow<List<HabitEntity>> = dao.observeHabits()
    val entries: Flow<List<EntryEntity>> = dao.observeEntries()

    suspend fun getHabits() = dao.getHabits()
    suspend fun getHabit(id: Long) = dao.getHabit(id)
    suspend fun customHabitCount() = dao.customHabitCount()

    /** Creates the built-in Water habit once. */
    suspend fun ensureWater(today: LocalDate) {
        if (dao.getHabits().any { it.isWater }) return
        dao.insert(
            HabitEntity(
                name = "Water", iconKey = "water", colorIdx = 1, targetCount = 2000, unitLabel = "ml", isWater = true,
                createdEpochDay = today.toEpochDay(), reminderIntervalMin = 120,
            )
        )
    }

    suspend fun save(habit: HabitEntity): Long = if (habit.id == 0L) dao.insert(habit) else { dao.update(habit); habit.id }
    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun getCount(habitId: Long, day: LocalDate): Int = dao.getEntry(habitId, day.toEpochDay())?.count ?: 0

    /** Sets the logged amount for a day (0 removes the entry). Returns the new count. */
    suspend fun setCount(habitId: Long, day: LocalDate, count: Int): Int {
        val c = count.coerceIn(0, 1_000_000)
        if (c == 0) dao.deleteEntry(habitId, day.toEpochDay()) else dao.upsertEntry(EntryEntity(habitId, day.toEpochDay(), c))
        return c
    }

    suspend fun add(habitId: Long, day: LocalDate, delta: Int): Int = db.withTransaction { setCount(habitId, day, getCount(habitId, day) + delta) }

    suspend fun completedDays(habit: HabitEntity): Set<LocalDate> =
        dao.getEntriesFor(habit.id).filter { it.count >= habit.target }.map { LocalDate.ofEpochDay(it.epochDay) }.toSet()

    suspend fun export(nowMillis: Long): String =
        BackupCodec.encode(BackupData(dao.getHabits(), dao.getEntries(), prefs.glassMl.value), nowMillis)

    /** Replaces ALL data with the backup. [text] is validated first, so a bad file changes nothing. */
    suspend fun import(text: String) {
        val data = BackupCodec.decode(text)
        db.withTransaction {
            dao.clearHabits()
            dao.insertAll(data.habits)
            dao.insertEntries(data.entries)
        }
        prefs.setGlassMl(data.glassMl)
    }
}

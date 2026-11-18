package com.dextral.habits.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.Upsert
import com.dextral.habits.core.ReminderCalc
import com.dextral.habits.core.ReminderSpec
import com.dextral.habits.core.Schedule
import com.dextral.habits.core.ScheduleType
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String = "check",
    val colorIdx: Int = 0,
    val scheduleType: Int = 0, // ScheduleType ordinal
    val weekdayMask: Int = Schedule.ALL_DAYS,
    val timesPerWeek: Int = 3,
    /** 1 = plain yes/no. For the water habit this is the daily goal in ml. */
    val targetCount: Int = 1,
    val unitLabel: String = "",
    val isWater: Boolean = false,
    val sortOrder: Int = 0,
    val createdEpochDay: Long,
    val reminderEnabled: Boolean = false,
    /** Comma separated minutes of day, e.g. "480,1200". */
    val reminderTimes: String = "",
    val reminderIntervalMin: Int = 0,
    val windowStartMin: Int = 8 * 60,
    val windowEndMin: Int = 22 * 60,
) {
    val schedule: Schedule
        get() = Schedule(ScheduleType.entries.getOrElse(scheduleType) { ScheduleType.DAILY }, weekdayMask, timesPerWeek)
    val reminderSpec: ReminderSpec
        get() = ReminderSpec(reminderEnabled, ReminderCalc.parseMinutes(reminderTimes), reminderIntervalMin, windowStartMin, windowEndMin)
    val isYesNo: Boolean get() = !isWater && targetCount <= 1
    val target: Int get() = targetCount.coerceAtLeast(1)
}

@Entity(
    tableName = "entries",
    primaryKeys = ["habitId", "epochDay"],
    foreignKeys = [ForeignKey(entity = HabitEntity::class, parentColumns = ["id"], childColumns = ["habitId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("habitId")],
)
data class EntryEntity(val habitId: Long, val epochDay: Long, val count: Int)

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY isWater DESC, sortOrder, id")
    fun observeHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits ORDER BY isWater DESC, sortOrder, id")
    suspend fun getHabits(): List<HabitEntity>

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun getHabit(id: Long): HabitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(habit: HabitEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(habits: List<HabitEntity>)

    @Update
    suspend fun update(habit: HabitEntity)

    @Query("DELETE FROM habits WHERE id = :id AND isWater = 0")
    suspend fun delete(id: Long)

    @Query("DELETE FROM habits")
    suspend fun clearHabits()

    @Query("SELECT COUNT(*) FROM habits WHERE isWater = 0")
    suspend fun customHabitCount(): Int

    @Query("SELECT * FROM entries")
    fun observeEntries(): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries")
    suspend fun getEntries(): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE habitId = :habitId")
    suspend fun getEntriesFor(habitId: Long): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE habitId = :habitId AND epochDay = :day")
    suspend fun getEntry(habitId: Long, day: Long): EntryEntity?

    @Upsert
    suspend fun upsertEntry(entry: EntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntries(entries: List<EntryEntity>)

    @Query("DELETE FROM entries WHERE habitId = :habitId AND epochDay = :day")
    suspend fun deleteEntry(habitId: Long, day: Long)
}

@Database(entities = [HabitEntity::class, EntryEntity::class], version = 1, exportSchema = false)
abstract class HabitDatabase : RoomDatabase() {
    abstract fun dao(): HabitDao

    companion object {
        fun create(context: Context): HabitDatabase =
            Room.databaseBuilder(context.applicationContext, HabitDatabase::class.java, "habits.db").build()
    }
}

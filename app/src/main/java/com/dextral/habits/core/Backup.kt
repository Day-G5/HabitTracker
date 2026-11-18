package com.dextral.habits.core

import com.dextral.habits.data.EntryEntity
import com.dextral.habits.data.HabitEntity
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class BackupData(val habits: List<HabitEntity>, val entries: List<EntryEntity>, val glassMl: Int = 250)

class BackupException(message: String) : Exception(message)

/** JSON export/import format (version 1). Import validates everything before anything is written. */
object BackupCodec {
    const val FORMAT = "habit-tracker-backup"
    const val VERSION = 1
    private const val MAX_HABITS = 500
    private const val MAX_ENTRIES = 500_000

    fun encode(data: BackupData, exportedAtMillis: Long): String {
        val root = JSONObject()
        root.put("format", FORMAT).put("version", VERSION).put("exportedAt", exportedAtMillis).put("glassMl", data.glassMl)
        val habits = JSONArray()
        for (h in data.habits) habits.put(
            JSONObject().put("id", h.id).put("name", h.name).put("icon", h.iconKey).put("color", h.colorIdx)
                .put("scheduleType", h.scheduleType).put("weekdayMask", h.weekdayMask).put("timesPerWeek", h.timesPerWeek)
                .put("target", h.targetCount).put("unit", h.unitLabel).put("water", h.isWater).put("order", h.sortOrder)
                .put("created", h.createdEpochDay).put("remind", h.reminderEnabled).put("times", h.reminderTimes)
                .put("interval", h.reminderIntervalMin).put("winStart", h.windowStartMin).put("winEnd", h.windowEndMin)
        )
        root.put("habits", habits)
        val entries = JSONArray()
        for (e in data.entries) entries.put(JSONArray().put(e.habitId).put(e.epochDay).put(e.count))
        root.put("entries", entries)
        return root.toString()
    }

    fun decode(text: String): BackupData {
        try {
            val root = JSONObject(text)
            if (root.optString("format") != FORMAT) throw BackupException("Not a Habit Tracker backup file")
            if (root.optInt("version", 0) !in 1..VERSION) throw BackupException("Backup was made by a newer app version")
            val ha = root.getJSONArray("habits")
            val ea = root.getJSONArray("entries")
            if (ha.length() > MAX_HABITS || ea.length() > MAX_ENTRIES) throw BackupException("Backup is too large")
            val habits = (0 until ha.length()).map { i ->
                val o = ha.getJSONObject(i)
                HabitEntity(
                    id = o.getLong("id"),
                    name = o.getString("name").take(60),
                    iconKey = o.optString("icon", "check"),
                    colorIdx = o.optInt("color", 0).coerceAtLeast(0),
                    scheduleType = o.optInt("scheduleType", 0).coerceIn(0, ScheduleType.entries.size - 1),
                    weekdayMask = o.optInt("weekdayMask", Schedule.ALL_DAYS).and(Schedule.ALL_DAYS),
                    timesPerWeek = o.optInt("timesPerWeek", 3).coerceIn(1, 7),
                    targetCount = o.optInt("target", 1).coerceIn(1, 100_000),
                    unitLabel = o.optString("unit", "").take(20),
                    isWater = o.optBoolean("water", false),
                    sortOrder = o.optInt("order", 0),
                    createdEpochDay = o.getLong("created"),
                    reminderEnabled = o.optBoolean("remind", false),
                    reminderTimes = ReminderCalc.formatMinutes(ReminderCalc.parseMinutes(o.optString("times", ""))),
                    reminderIntervalMin = o.optInt("interval", 0).let { if (it == 0 || it >= 15) it else 0 },
                    windowStartMin = o.optInt("winStart", 480).coerceIn(0, 1439),
                    windowEndMin = o.optInt("winEnd", 1320).coerceIn(0, 1439),
                )
            }
            val ids = habits.map { it.id }.toSet()
            if (ids.size != habits.size) throw BackupException("Duplicate habit ids")
            val entries = (0 until ea.length()).mapNotNull { i ->
                val a = ea.getJSONArray(i)
                val id = a.getLong(0)
                if (id !in ids) null else EntryEntity(id, a.getLong(1), a.getInt(2).coerceAtLeast(0))
            }
            return BackupData(habits, entries, root.optInt("glassMl", 250).coerceIn(50, 2000))
        } catch (e: JSONException) {
            throw BackupException("Backup file is damaged")
        }
    }
}

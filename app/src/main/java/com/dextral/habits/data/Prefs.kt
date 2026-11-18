package com.dextral.habits.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small settings store (file "settings.xml", included in Auto Backup). */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(sp.getInt("theme_mode", 0)) // 0 system, 1 light, 2 dark
    val themeMode: StateFlow<Int> = _themeMode.asStateFlow()
    fun setThemeMode(v: Int) { sp.edit().putInt("theme_mode", v).apply(); _themeMode.value = v }

    private val _accent = MutableStateFlow(sp.getInt("accent", 0))
    val accent: StateFlow<Int> = _accent.asStateFlow()
    fun setAccent(v: Int) { sp.edit().putInt("accent", v).apply(); _accent.value = v }

    private val _glassMl = MutableStateFlow(sp.getInt("glass_ml", 250))
    val glassMl: StateFlow<Int> = _glassMl.asStateFlow()
    fun setGlassMl(v: Int) { val c = v.coerceIn(50, 2000); sp.edit().putInt("glass_ml", c).apply(); _glassMl.value = c }

    private val _lastReminderMs = MutableStateFlow(sp.getLong("last_reminder_ms", 0L))
    /** Diagnostics for the "reminders not arriving?" screen: when a reminder was last posted. */
    val lastReminderMs: StateFlow<Long> = _lastReminderMs.asStateFlow()
    fun setLastReminder(ms: Long) { sp.edit().putLong("last_reminder_ms", ms).apply(); _lastReminderMs.value = ms }
}

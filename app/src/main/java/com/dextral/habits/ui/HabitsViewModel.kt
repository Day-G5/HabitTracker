package com.dextral.habits.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dextral.habits.HabitsApp
import com.dextral.habits.core.StreakResult
import com.dextral.habits.core.computeStreak
import com.dextral.habits.data.EntryEntity
import com.dextral.habits.data.HabitEntity
import com.dextral.habits.reminders.ReminderEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

const val FREE_HABIT_LIMIT = 5

data class HabitUi(
    val habit: HabitEntity,
    val todayCount: Int,
    val counts: Map<LocalDate, Int>,
    val completed: Set<LocalDate>,
    val streak: StreakResult,
) {
    val done: Boolean get() = todayCount >= habit.target
    val progress: Float get() = (todayCount.toFloat() / habit.target).coerceIn(0f, 1f)
}

enum class SaveResult { OK, LIMIT_REACHED }

class HabitsViewModel(app: Application) : AndroidViewModel(app) {
    private val container = (app as HabitsApp).container
    val repo = container.repo
    val prefs = container.prefs
    val billing = container.billing
    val ads = container.ads
    private val ctx = app

    private val _today = MutableStateFlow(LocalDate.now())
    val today: StateFlow<LocalDate> = _today

    /** Call on resume: the calendar day may have rolled over (or the time zone changed) while we were away. */
    fun refreshDate() { _today.value = LocalDate.now() }

    val items: StateFlow<List<HabitUi>> = combine(repo.habits, repo.entries, _today) { habits, entries, today ->
        val byHabit = entries.groupBy(EntryEntity::habitId)
        habits.map { h ->
            val counts = byHabit[h.id].orEmpty().associate { LocalDate.ofEpochDay(it.epochDay) to it.count }
            val completed = counts.filterValues { it >= h.target }.keys
            HabitUi(h, counts[today] ?: 0, counts, completed, computeStreak(h.schedule, completed, today))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setCount(habitId: Long, count: Int) = viewModelScope.launch { repo.setCount(habitId, _today.value, count) }
    fun add(habitId: Long, delta: Int) = viewModelScope.launch { repo.add(habitId, _today.value, delta) }
    fun setCountOn(habitId: Long, day: LocalDate, count: Int) = viewModelScope.launch { repo.setCount(habitId, day, count) }

    suspend fun save(habit: HabitEntity): SaveResult {
        if (habit.id == 0L && !billing.premium.value && repo.customHabitCount() >= FREE_HABIT_LIMIT) return SaveResult.LIMIT_REACHED
        val id = repo.save(habit)
        withContext(Dispatchers.IO) { ReminderEngine.onHabitChanged(ctx, habit.copy(id = id)) }
        return SaveResult.OK
    }

    fun delete(habit: HabitEntity) = viewModelScope.launch {
        repo.delete(habit.id)
        ReminderEngine.onHabitDeleted(ctx, habit.id)
    }

    suspend fun export(): String = repo.export(System.currentTimeMillis())

    /** Replaces everything; throws BackupException for a bad file (nothing is changed then). */
    suspend fun import(text: String) {
        val old = repo.getHabits()
        repo.import(text, if (billing.premium.value) Int.MAX_VALUE else FREE_HABIT_LIMIT)
        withContext(Dispatchers.IO) { old.forEach { ReminderEngine.onHabitDeleted(ctx, it.id) } }
        withContext(Dispatchers.IO) {
            repo.ensureWater(LocalDate.now())
            ReminderEngine.rescheduleAll(ctx)
        }
    }
}

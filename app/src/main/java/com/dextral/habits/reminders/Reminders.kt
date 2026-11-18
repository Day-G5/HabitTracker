package com.dextral.habits.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dextral.habits.HabitsApp
import com.dextral.habits.MainActivity
import com.dextral.habits.R
import com.dextral.habits.core.ReminderCalc
import com.dextral.habits.data.HabitEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Reminder pipeline.
 *  1. [schedule] sets ONE inexact, Doze-friendly alarm per habit for its next reminder time
 *     (`setAndAllowWhileIdle`: needs no exact-alarm permission; the system may delay it a few minutes).
 *  2. [ReminderReceiver] fires -> [fire] posts the due notification and schedules the next alarm.
 *  3. A periodic WorkManager job ([ReminderWorker]) is the safety net: it re-arms alarms and posts any reminder that
 *     became due while the alarm was lost (OEM task-killers, missed boot broadcast).
 *  4. [BootReceiver] re-arms everything after reboot, app update, time or time-zone changes.
 */
object ReminderEngine {
    const val CHANNEL_ID = "habit_reminders"
    const val ACTION_REMINDER = "com.dextral.habits.REMINDER"
    const val ACTION_DONE = "com.dextral.habits.ACTION_DONE"
    const val ACTION_ADD = "com.dextral.habits.ACTION_ADD"
    const val EXTRA_HABIT = "habit_id"
    private const val WORK_NAME = "reminder_safety_net"
    private val CATCH_UP_LOOKBACK: Duration = Duration.ofMinutes(90)

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }

    fun canNotify(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    private fun statePrefs(context: Context) = context.getSharedPreferences("reminder_state", Context.MODE_PRIVATE)

    private fun alarmIntent(context: Context, habitId: Long): PendingIntent = PendingIntent.getBroadcast(
        context, habitId.toInt(),
        Intent(context, ReminderReceiver::class.java).setAction(ACTION_REMINDER).putExtra(EXTRA_HABIT, habitId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Arms (or cancels) the alarm for one habit. */
    fun schedule(context: Context, habit: HabitEntity, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(context, habit.id)
        val spec = habit.reminderSpec
        val next = ReminderCalc.nextTrigger(spec, now, zone) { habit.schedule.isScheduledOn(it) }
        if (next == null) {
            am.cancel(pi)
            return
        }
        val prefs = statePrefs(context)
        if (!prefs.contains("last_${habit.id}")) prefs.edit().putLong("last_${habit.id}", now.toEpochMilli()).apply()
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toEpochMilli(), pi)
    }

    suspend fun rescheduleAll(context: Context) {
        val habits = (context.applicationContext as HabitsApp).container.repo.getHabits()
        habits.forEach { schedule(context, it) }
    }

    /** Call after the user edits a habit's reminders: forget the catch-up marker so old times do not fire. */
    fun onHabitChanged(context: Context, habit: HabitEntity) {
        statePrefs(context).edit().putLong("last_${habit.id}", System.currentTimeMillis()).apply()
        schedule(context, habit)
    }

    fun onHabitDeleted(context: Context, habitId: Long) {
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent(context, habitId))
        NotificationManagerCompat.from(context).cancel(habitId.toInt())
        statePrefs(context).edit().remove("last_$habitId").apply()
    }

    /** Posts a due reminder (if any since the last one) and arms the next alarm. Safe to call at any time. */
    private val fireLock = kotlinx.coroutines.sync.Mutex()

    suspend fun fire(context: Context, habitId: Long, now: Instant = Instant.now(), zone: ZoneId = ZoneId.systemDefault()) = fireLock.withLock {
        val container = (context.applicationContext as HabitsApp).container
        val habit = container.repo.getHabit(habitId) ?: return@withLock
        val prefs = statePrefs(context)
        val last = Instant.ofEpochMilli(prefs.getLong("last_$habitId", now.minus(CATCH_UP_LOOKBACK).toEpochMilli()))
        val from = maxOf(last, now.minus(CATCH_UP_LOOKBACK))
        val due = ReminderCalc.triggersBetween(habit.reminderSpec, from, now, zone) { true }
        if (due.isNotEmpty()) {
            prefs.edit().putLong("last_$habitId", now.toEpochMilli()).apply()
            val today: LocalDate = now.atZone(zone).toLocalDate()
            val completed = container.repo.completedDays(habit)
            if (habit.schedule.isDue(today, completed)) {
                notify(context, habit, container.repo.getCount(habitId, today), container.prefs.glassMl.value)
                container.prefs.setLastReminder(now.toEpochMilli())
            }
        }
        schedule(context, habit, now, zone)
    }

    suspend fun catchUpAll(context: Context) {
        val habits = (context.applicationContext as HabitsApp).container.repo.getHabits()
        habits.filter { it.reminderEnabled }.forEach { fire(context, it.id) }
    }

    fun notify(context: Context, habit: HabitEntity, count: Int, glassMl: Int, silent: Boolean = false) {
        if (!canNotify(context)) return
        createChannel(context)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = when {
            habit.isWater -> context.getString(R.string.notif_water_text, count, habit.target)
            habit.isYesNo -> context.getString(R.string.notif_habit_text)
            else -> context.getString(R.string.notif_count_text, count, habit.target, habit.unitLabel).trim()
        }
        val b = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(habit.name)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(silent)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
        if (habit.isWater) b.addAction(0, context.getString(R.string.action_add_glass, glassMl), actionIntent(context, habit.id, ACTION_ADD, glassMl))
        else if (habit.isYesNo) b.addAction(0, context.getString(R.string.action_done), actionIntent(context, habit.id, ACTION_DONE, 0))
        else {
            b.addAction(0, context.getString(R.string.action_plus_one), actionIntent(context, habit.id, ACTION_ADD, 1))
            b.addAction(0, context.getString(R.string.action_done), actionIntent(context, habit.id, ACTION_DONE, 0))
        }
        try {
            NotificationManagerCompat.from(context).notify(habit.id.toInt(), b.build())
        } catch (_: SecurityException) {
        }
    }

    private fun actionIntent(context: Context, habitId: Long, action: String, amount: Int): PendingIntent = PendingIntent.getBroadcast(
        context, (habitId * 10 + (if (action == ACTION_DONE) 1 else 2)).toInt(),
        Intent(context, ActionReceiver::class.java).setAction(action).putExtra(EXTRA_HABIT, habitId).putExtra("amount", amount),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** WorkManager safety net; enqueued on every app start (KEEP makes that cheap). */
    fun ensureSafetyNet(context: Context) {
        val req = PeriodicWorkRequestBuilder<ReminderWorker>(30, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** Test notification for the help screen. */
    fun sendTest(context: Context): Boolean {
        if (!canNotify(context)) return false
        createChannel(context)
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.test_notification_title))
            .setContentText(context.getString(R.string.test_notification_text))
            .setAutoCancel(true).build()
        return try { NotificationManagerCompat.from(context).notify(9999, n); true } catch (_: SecurityException) { false }
    }
}

private fun async(receiver: BroadcastReceiver, block: suspend () -> Unit) {
    val pending = receiver.goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try { block() } catch (_: Exception) { } finally { pending.finish() }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(ReminderEngine.EXTRA_HABIT, -1)
        if (id < 0) return
        async(this) { ReminderEngine.fire(context, id) }
    }
}

/** Handles the notification buttons ("Done", "+1 glass") without opening the app. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(ReminderEngine.EXTRA_HABIT, -1)
        if (id < 0) return
        val amount = intent.getIntExtra("amount", 0)
        val isDone = intent.action == ReminderEngine.ACTION_DONE
        async(this) {
            val c = (context.applicationContext as HabitsApp).container
            val habit = c.repo.getHabit(id) ?: return@async
            val today = LocalDate.now()
            val count = if (isDone) c.repo.setCount(id, today, habit.target) else c.repo.add(id, today, amount)
            if (count >= habit.target) {
                NotificationManagerCompat.from(context).cancel(id.toInt())
            } else {
                ReminderEngine.notify(context, habit, count, c.prefs.glassMl.value, silent = true) // refresh progress text
            }
        }
    }
}

/** Re-arms alarms after boot, app update, clock change or time-zone change. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        async(this) {
            ReminderEngine.ensureSafetyNet(context)
            ReminderEngine.rescheduleAll(context)
            ReminderEngine.catchUpAll(context)
        }
    }
}

class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        ReminderEngine.rescheduleAll(applicationContext)
        ReminderEngine.catchUpAll(applicationContext)
        return Result.success()
    }
}

package com.dextral.habits.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dextral.habits.core.StreakResult
import com.dextral.habits.core.StreakUnit
import com.dextral.habits.reminders.ReminderEngine
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

fun streakText(s: StreakResult): String = when {
    s.current <= 0 -> "No streak yet"
    s.unit == StreakUnit.WEEKS -> "${s.current}-week streak"
    else -> "${s.current}-day streak"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(vm: HabitsViewModel, onOpen: (Long) -> Unit, onAdd: () -> Unit, onSettings: () -> Unit) {
    val items by vm.items.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val glassMl by vm.prefs.glassMl.collectAsStateWithLifecycle()
    val ctx = LocalContext.current

    val water = items.firstOrNull { it.habit.isWater }
    val others = items.filter { !it.habit.isWater }
    val dueToday = others.filter { it.habit.schedule.isScheduledOn(today) }
    val later = others - dueToday.toSet()
    // The ring covers everything scheduled today, water included.
    val ringItems = listOfNotNull(water) + dueToday
    val doneCount = ringItems.count { it.done }
    val needsNotifPermission = items.any { it.habit.reminderEnabled } && !ReminderEngine.canNotify(ctx)
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    Scaffold(floatingActionButton = {
        FloatingActionButton(onClick = onAdd) { Icon(Icons.Filled.Add, "Add habit") }
    }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Today", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(today.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)), style = MaterialTheme.typography.bodyMedium)
                        Text("$doneCount of ${ringItems.size} done", style = MaterialTheme.typography.bodyLarge)
                    }
                    CompletionRing(
                        if (ringItems.isEmpty()) 0f else doneCount.toFloat() / ringItems.size, MaterialTheme.colorScheme.primary,
                        size = 80.dp, stroke = 9.dp,
                        label = if (ringItems.isEmpty()) "-" else "${doneCount * 100 / ringItems.size}%",
                    )
                }
            }
            if (needsNotifPermission) item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Reminders are on, but notifications are blocked.", fontWeight = FontWeight.Medium)
                        Row {
                            if (Build.VERSION.SDK_INT >= 33) TextButton({ permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Allow") }
                            TextButton(onSettings) { Text("Reminders not arriving?") }
                        }
                    }
                }
            }
            if (water != null) item { WaterCard(water, glassMl, vm, onOpen) }
            if (others.isEmpty()) item {
                Text("Add your first habit with the + button.", Modifier.padding(vertical = 24.dp), style = MaterialTheme.typography.bodyLarge)
            }
            items(dueToday, key = { it.habit.id }) { HabitRow(it, vm, onOpen) }
            if (later.isNotEmpty()) {
                item { Text("Not scheduled today", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp)) }
                items(later, key = { it.habit.id }) { HabitRow(it, vm, onOpen, dim = true) }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun HabitRow(ui: HabitUi, vm: HabitsViewModel, onOpen: (Long) -> Unit, dim: Boolean = false) {
    val h = ui.habit
    val color = habitColor(h.colorIdx)
    Card(Modifier.fillMaxWidth().clickable { onOpen(h.id) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (dim) 0.4f else 0.7f))) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(color.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                Icon(habitIcon(h.iconKey), null, tint = color)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(h.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                val sub = buildString {
                    if (!h.isYesNo) append("${ui.todayCount} / ${h.target} ${h.unitLabel}".trim()).append("  ·  ")
                    append(streakText(ui.streak))
                }
                Text(sub, style = MaterialTheme.typography.bodySmall)
            }
            if (h.isYesNo) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(if (ui.done) color else Color.Transparent)
                        .clickable { vm.setCount(h.id, if (ui.done) 0 else 1) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (ui.done) Icon(Icons.Filled.Check, "Done", tint = Color.White)
                    else Box(Modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = 0.12f)))
                }
            } else {
                IconButton({ vm.add(h.id, -1) }, enabled = ui.todayCount > 0) { Icon(Icons.Filled.Remove, "Minus one") }
                CompletionRing(ui.progress, color, 40.dp, 5.dp)
                IconButton({ vm.add(h.id, 1) }) { Icon(Icons.Filled.Add, "Plus one") }
            }
        }
    }
}

@Composable
private fun WaterCard(ui: HabitUi, glassMl: Int, vm: HabitsViewModel, onOpen: (Long) -> Unit) {
    val h = ui.habit
    val glasses = ui.todayCount / glassMl.toFloat()
    val goalGlasses = h.target / glassMl.toFloat()
    Card(Modifier.fillMaxWidth().clickable { onOpen(h.id) }) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            WaterCup(ui.progress, Modifier.size(width = 84.dp, height = 110.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Water", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${ui.todayCount} / ${h.target} ml", style = MaterialTheme.typography.titleMedium)
                Text("%.1f of %.1f glasses · %s".format(glasses, goalGlasses, streakText(ui.streak)), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button({ vm.add(h.id, glassMl) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) { Text("+1 glass") }
                    FilledTonalButton({ vm.add(h.id, 500) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) { Text("+500") }
                    OutlinedButton({ vm.add(h.id, -glassMl) }, enabled = ui.todayCount > 0, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) { Text("−") }
                }
            }
        }
    }
}

package com.dextral.habits.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dextral.habits.core.DayStatus
import com.dextral.habits.core.completionRate
import com.dextral.habits.core.dayStatus
import com.dextral.habits.core.weekStart
import com.dextral.habits.core.weekdayBreakdown
import java.time.LocalDate
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

private fun pct(v: Double?): String = if (v == null) "-" else "${(v * 100).toInt()}%"

@Composable
fun StatsListScreen(vm: HabitsViewModel, onOpen: (Long) -> Unit, onPremium: () -> Unit) {
    val items by vm.items.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("Stats", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        if (items.isEmpty()) item { Text("Nothing to show yet.") }
        items(items, key = { it.habit.id }) { ui ->
            val h = ui.habit
            val week = completionRate(h.schedule, ui.completed, today.minusDays(6), today, LocalDate.ofEpochDay(h.createdEpochDay))
            Card(Modifier.fillMaxWidth().clickable { onOpen(h.id) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(habitIcon(h.iconKey), null, tint = habitColor(h.colorIdx))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(h.name, style = MaterialTheme.typography.titleMedium)
                        Text("Best streak ${ui.streak.best} ${if (ui.streak.unit.name == "WEEKS") "wk" else "d"}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("7d: ${pct(week)}", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(vm: HabitsViewModel, id: Long, onBack: () -> Unit, onEdit: () -> Unit, onPremium: () -> Unit) {
    val items by vm.items.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val premium by vm.billing.premium.collectAsStateWithLifecycle()
    val ui = items.firstOrNull { it.habit.id == id }
    var confirmDelete by remember { mutableStateOf(false) }
    if (ui == null) { onBack(); return }
    val h = ui.habit
    val created = LocalDate.ofEpochDay(h.createdEpochDay)
    val color = habitColor(h.colorIdx)

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(h.name) },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = {
                IconButton(onEdit) { Icon(Icons.Filled.Edit, "Edit") }
                if (!h.isWater) IconButton({ confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete") }
            },
        )
    }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Current streak", "${ui.streak.current}", if (ui.streak.unit.name == "WEEKS") "weeks" else "days", Modifier.weight(1f))
                StatTile("Best streak", "${ui.streak.best}", if (ui.streak.unit.name == "WEEKS") "weeks" else "days", Modifier.weight(1f))
            }
            val w = completionRate(h.schedule, ui.completed, today.minusDays(6), today, created)
            val m = completionRate(h.schedule, ui.completed, today.minusDays(29), today, created)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Last 7 days", pct(w), "completion", Modifier.weight(1f))
                if (premium) StatTile("Last 30 days", pct(m), "completion", Modifier.weight(1f))
                else LockedTile("Last 30 days", onPremium, Modifier.weight(1f))
            }
            val weeks = if (premium) 53 else 12
            Text(if (premium) "Past year" else "Last 12 weeks", style = MaterialTheme.typography.titleMedium)
            Heatmap(ui, today, created, weeks, color)
            if (!premium) OutlinedButton(onPremium) { Text("Unlock full-year heatmap & weekday stats") }
            if (premium) {
                Text("By weekday (last 90 days)", style = MaterialTheme.typography.titleMedium)
                val br = weekdayBreakdown(h.schedule, ui.completed, today.minusDays(89), today, created)
                WeekdayBars(br, color)
            }
            Text("Tap a day to mark it done or not done:", style = MaterialTheme.typography.bodySmall)
            RecentDays(ui, vm, today, created)
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete \"${h.name}\"?") },
        text = { Text("This removes the habit and its history. It cannot be undone.") },
        confirmButton = { TextButton({ confirmDelete = false; vm.delete(h); onBack() }) { Text("Delete") } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel") } },
    )
}

@Composable
private fun StatTile(title: String, value: String, unit: String, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(unit, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun LockedTile(title: String, onPremium: () -> Unit, modifier: Modifier) {
    Card(modifier.clickable(onClick = onPremium)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text("Premium", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text("Tap to unlock", style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** GitHub-style grid: columns are weeks (Monday first), rows are weekdays. */
@Composable
private fun Heatmap(ui: HabitUi, today: LocalDate, created: LocalDate, weeks: Int, color: Color) {
    val h = ui.habit
    val cell = 16f
    val gap = 4f
    val first = weekStart(today).minusWeeks((weeks - 1).toLong())
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val missed = MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
    Row(Modifier.horizontalScroll(rememberScrollState(Int.MAX_VALUE))) {
        Canvas(Modifier.size(((cell + gap) * weeks / 1f).dp.let { it }, ((cell + gap) * 7).dp)) {
            val c = cell.dp.toPx()
            val g = gap.dp.toPx()
            for (w in 0 until weeks) for (d in 0 until 7) {
                val date = first.plusDays((w * 7 + d).toLong())
                val st = dayStatus(h.schedule, date, today, created, ui.counts[date] ?: 0, h.target)
                val col = when (st) {
                    DayStatus.DONE -> color
                    DayStatus.PARTIAL -> color.copy(alpha = 0.45f)
                    DayStatus.MISSED -> missed
                    DayStatus.REST -> empty
                    DayStatus.FUTURE, DayStatus.BEFORE_START -> empty.copy(alpha = 0.35f)
                }
                drawRoundRect(col, Offset(w * (c + g), d * (c + g)), Size(c, c), CornerRadius(3.dp.toPx()))
            }
        }
    }
}

@Composable
private fun WeekdayBars(values: List<Double?>, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEachIndexed { i, v ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(DayOfWeek.of(i + 1).getDisplayName(TextStyle.SHORT, Locale.getDefault()), Modifier.width(44.dp))
                Canvas(Modifier.weight(1f).height(12.dp)) {
                    drawRoundRect(Color.Gray.copy(alpha = 0.2f), Offset.Zero, size, CornerRadius(6.dp.toPx()))
                    if (v != null) drawRoundRect(color, Offset.Zero, Size(size.width * v.toFloat(), size.height), CornerRadius(6.dp.toPx()))
                }
                Text(pct(v), Modifier.width(48.dp).padding(start = 8.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Last 7 days as tappable chips so a forgotten day can be corrected. */
@Composable
private fun RecentDays(ui: HabitUi, vm: HabitsViewModel, today: LocalDate, created: LocalDate) {
    val h = ui.habit
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 6 downTo 0) {
            val d = today.minusDays(i.toLong())
            val count = ui.counts[d] ?: 0
            val done = count >= h.target
            OutlinedButton(
                onClick = { vm.setCountOn(h.id, d, if (done) 0 else h.target) },
                modifier = Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                enabled = !d.isBefore(created.minusDays(7)),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = MaterialTheme.typography.labelSmall)
                    Text(if (done) "✓" else d.dayOfMonth.toString(), style = MaterialTheme.typography.labelLarge, color = if (done) habitColor(h.colorIdx) else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

package com.dextral.habits.ui

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.dextral.habits.core.ReminderCalc
import com.dextral.habits.core.ScheduleType
import com.dextral.habits.data.HabitEntity
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun EditScreen(vm: HabitsViewModel, id: Long, onDone: () -> Unit, onPremium: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var loaded by remember { mutableStateOf(false) }
    var base by remember { mutableStateOf<HabitEntity?>(null) }
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("check") }
    var color by remember { mutableStateOf(0) }
    var type by remember { mutableStateOf(ScheduleType.DAILY) }
    var mask by remember { mutableStateOf(0b0011111) }
    var perWeek by remember { mutableStateOf(3) }
    var isCount by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("") }
    var remind by remember { mutableStateOf(false) }
    var times by remember { mutableStateOf(listOf(9 * 60)) }
    var intervalH by remember { mutableStateOf(2) }
    var winStart by remember { mutableStateOf(8 * 60) }
    var winEnd by remember { mutableStateOf(22 * 60) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(id) {
        val h = if (id == 0L) null else vm.repo.getHabit(id)
        base = h
        if (h != null) {
            name = h.name; icon = h.iconKey; color = h.colorIdx; type = h.schedule.type; mask = h.weekdayMask
            perWeek = h.timesPerWeek; isCount = h.targetCount > 1 || h.isWater; target = h.targetCount.toString(); unit = h.unitLabel
            remind = h.reminderEnabled; if (h.reminderTimes.isNotEmpty()) times = ReminderCalc.parseMinutes(h.reminderTimes)
            if (h.reminderIntervalMin >= 60) intervalH = h.reminderIntervalMin / 60
            winStart = h.windowStartMin; winEnd = h.windowEndMin
        }
        loaded = true
    }
    val isWater = base?.isWater == true
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun pickTime(initial: Int, onPick: (Int) -> Unit) {
        TimePickerDialog(ctx, { _, hh, mm -> onPick(hh * 60 + mm) }, initial / 60, initial % 60, true).show()
    }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(if (id == 0L) "New habit" else if (isWater) "Water settings" else "Edit habit") },
            navigationIcon = { IconButton(onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
        )
    }) { pad ->
        if (!loaded) return@Scaffold
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!isWater) {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Icon", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HabitIcons.forEach { (k, v) ->
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .background(if (k == icon) habitColor(color).copy(alpha = 0.3f) else Color.Transparent)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), CircleShape)
                                .clickable { icon = k },
                            contentAlignment = Alignment.Center,
                        ) { Icon(v, k, tint = habitColor(color)) }
                    }
                }
                Text("Colour", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HabitColors.forEachIndexed { i, c ->
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(c)
                                .border(if (i == color) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                .clickable { color = i },
                        )
                    }
                }

                Text("Schedule", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(type == ScheduleType.DAILY, { type = ScheduleType.DAILY }, { Text("Every day") })
                    FilterChip(type == ScheduleType.WEEKDAYS, { type = ScheduleType.WEEKDAYS }, { Text("Chosen days") })
                    FilterChip(type == ScheduleType.TIMES_PER_WEEK, { type = ScheduleType.TIMES_PER_WEEK }, { Text("X per week") })
                }
                if (type == ScheduleType.WEEKDAYS) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEach { d ->
                        val bit = 1 shl (d.value - 1)
                        FilterChip(mask and bit != 0, { mask = mask xor bit }, { Text(d.getDisplayName(TextStyle.SHORT, Locale.getDefault())) })
                    }
                }
                if (type == ScheduleType.TIMES_PER_WEEK) Stepper("Times per week", perWeek, 1, 7) { perWeek = it }

                Text("Target", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!isCount, { isCount = false }, { Text("Yes / no") })
                    FilterChip(isCount, { isCount = true; if (target.toIntOrNull() ?: 1 < 2) target = "8" }, { Text("Count") })
                }
                if (isCount) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(target, { target = it.filter(Char::isDigit).take(5) }, label = { Text("Per day") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(unit, { unit = it.take(20) }, label = { Text("Unit (glasses, pages…)") }, singleLine = true, modifier = Modifier.weight(1.4f))
                }
            } else {
                OutlinedTextField(target, { target = it.filter(Char::isDigit).take(5) }, label = { Text("Daily goal (ml)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                Text("Glass size is set in Settings.", style = MaterialTheme.typography.bodySmall)
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Reminders", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Switch(remind, {
                    remind = it
                    if (it && Build.VERSION.SDK_INT >= 33) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                })
            }
            if (remind) {
                if (isWater) {
                    Stepper("Every N hours", intervalH, 1, 6) { intervalH = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Between")
                        OutlinedButton({ pickTime(winStart) { winStart = it } }) { Text(ReminderCalc.formatClock(winStart)) }
                        Text("and")
                        OutlinedButton({ pickTime(winEnd) { winEnd = it } }) { Text(ReminderCalc.formatClock(winEnd)) }
                    }
                } else {
                    times.forEachIndexed { i, t ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton({ pickTime(t) { new -> times = (times.filterIndexed { j, _ -> j != i } + new).distinct().sorted() } }) {
                                Text(ReminderCalc.formatClock(t))
                            }
                            if (times.size > 1) TextButton({ times = times.filterIndexed { j, _ -> j != i } }) { Text("Remove") }
                        }
                    }
                    if (times.size < 6) TextButton({ pickTime(12 * 60) { times = (times + it).distinct().sorted() } }) { Text("+ Add a time") }
                }
                Text("If reminders don't show up on your phone, see Settings → Reminders not arriving?", style = MaterialTheme.typography.bodySmall)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val t = target.toIntOrNull() ?: 0
                    val finalName = name.trim()
                    when {
                        isWater && remind && winEnd <= winStart -> error = "The reminder window must end after it starts."
                        !isWater && finalName.isEmpty() -> error = "Give the habit a name."
                        (isCount || isWater) && t < 1 -> error = "Enter a target of at least 1."
                        type == ScheduleType.WEEKDAYS && mask == 0 && !isWater -> error = "Pick at least one day."
                        else -> scope.launch {
                            val b = base
                            val entity = (b ?: HabitEntity(name = finalName, createdEpochDay = LocalDate.now().toEpochDay())).copy(
                                name = if (isWater) b!!.name else finalName,
                                iconKey = if (isWater) b!!.iconKey else icon,
                                colorIdx = color,
                                scheduleType = if (isWater) b!!.scheduleType else type.ordinal,
                                weekdayMask = mask, timesPerWeek = perWeek,
                                targetCount = if (isWater || isCount) t else 1,
                                unitLabel = if (isWater) "ml" else if (isCount) unit.trim() else "",
                                reminderEnabled = remind,
                                reminderTimes = if (isWater) "" else ReminderCalc.formatMinutes(times),
                                reminderIntervalMin = if (isWater) intervalH * 60 else 0,
                                windowStartMin = winStart, windowEndMin = winEnd,
                            )
                            when (vm.save(entity)) {
                                SaveResult.OK -> onDone()
                                SaveResult.LIMIT_REACHED -> onPremium()
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save") }
        }
    }
}

@Composable
private fun Stepper(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        OutlinedButton({ onChange((value - 1).coerceAtLeast(min)) }) { Text("−") }
        Text("$value", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
        OutlinedButton({ onChange((value + 1).coerceAtMost(max)) }) { Text("+") }
    }
}

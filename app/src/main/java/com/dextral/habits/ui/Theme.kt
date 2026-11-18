package com.dextral.habits.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** Habit icon keys (stored in the DB / backups, so never rename). */
val HabitIcons: Map<String, ImageVector> = linkedMapOf(
    "check" to Icons.Filled.Check, "water" to Icons.Filled.WaterDrop, "fitness" to Icons.Filled.FitnessCenter,
    "book" to Icons.Filled.MenuBook, "calm" to Icons.Filled.SelfImprovement, "sleep" to Icons.Filled.Bedtime,
    "food" to Icons.Filled.Restaurant, "run" to Icons.Filled.DirectionsRun, "music" to Icons.Filled.MusicNote,
    "save" to Icons.Filled.Savings, "meds" to Icons.Filled.Medication, "art" to Icons.Filled.Brush,
    "nature" to Icons.Filled.Eco, "pet" to Icons.Filled.Pets, "star" to Icons.Filled.Star, "heart" to Icons.Filled.Favorite,
)

fun habitIcon(key: String): ImageVector = HabitIcons[key] ?: Icons.Filled.Check

val HabitColors = listOf(
    Color(0xFF43A047), Color(0xFF1E88E5), Color(0xFFE53935), Color(0xFFFB8C00), Color(0xFF8E24AA),
    Color(0xFF00ACC1), Color(0xFFD81B60), Color(0xFF6D4C41), Color(0xFF3949AB), Color(0xFF7CB342),
)

fun habitColor(idx: Int): Color = HabitColors[idx.mod(HabitColors.size)]

/** App accent themes. Index 0 is free; the rest need Premium. */
class AccentTheme(val name: String, val light: Color, val dark: Color)

val AccentThemes = listOf(
    AccentTheme("Teal", Color(0xFF00796B), Color(0xFF4DB6AC)),
    AccentTheme("Ocean", Color(0xFF1565C0), Color(0xFF64B5F6)),
    AccentTheme("Sunset", Color(0xFFE65100), Color(0xFFFFB74D)),
    AccentTheme("Berry", Color(0xFFAD1457), Color(0xFFF48FB1)),
    AccentTheme("Forest", Color(0xFF2E7D32), Color(0xFF81C784)),
    AccentTheme("Violet", Color(0xFF5E35B1), Color(0xFFB39DDB)),
)

@Composable
fun HabitsTheme(accentIdx: Int, themeMode: Int, content: @Composable () -> Unit) {
    val dark = when (themeMode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val a = AccentThemes[accentIdx.coerceIn(0, AccentThemes.lastIndex)]
    val scheme = if (dark) darkColorScheme(primary = a.dark, onPrimary = Color(0xFF101010), secondary = a.dark, tertiary = a.dark)
    else lightColorScheme(primary = a.light, secondary = a.light, tertiary = a.light)
    MaterialTheme(colorScheme = scheme, content = content)
}

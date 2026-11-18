package com.dextral.habits.ui

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dextral.habits.BuildConfig
import com.dextral.habits.billing.Plan
import com.dextral.habits.core.BackupException
import com.dextral.habits.reminders.ReminderEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: HabitsViewModel, activity: Activity, onPremium: () -> Unit, onHelp: () -> Unit, onEditWater: (Long) -> Unit) {
    val premium by vm.billing.premium.collectAsStateWithLifecycle()
    val mode by vm.prefs.themeMode.collectAsStateWithLifecycle()
    val accent by vm.prefs.accent.collectAsStateWithLifecycle()
    val glass by vm.prefs.glassMl.collectAsStateWithLifecycle()
    val privacyOptions by vm.ads.privacyOptionsRequired.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var confirmImport by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            message = try {
                val text = vm.export()
                withContext(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }
                "Backup saved."
            } catch (e: Exception) { "Could not save the backup." }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            message = try {
                val text = withContext(Dispatchers.IO) {
                    ctx.contentResolver.openInputStream(uri)!!.use { s ->
                        val out = java.io.ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        while (true) {
                            val n = s.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            if (out.size() > MAX_IMPORT_BYTES) throw BackupException("Backup is too large")
                        }
                        String(out.toByteArray(), Charsets.UTF_8)
                    }
                }
                vm.import(text)
                "Backup restored."
            } catch (e: BackupException) { e.message ?: "Invalid backup file." } catch (e: Exception) { "Could not read that file." }
        }
    }

    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        Card(Modifier.fillMaxWidth().clickable(onClick = onPremium)) {
            Column(Modifier.padding(16.dp)) {
                Text(if (premium) "Premium active" else "Go Premium", style = MaterialTheme.typography.titleMedium)
                Text(if (premium) "Unlimited habits, themes, advanced stats, no ads. Tap to manage." else "Unlimited habits, themes, advanced stats and no ads.", style = MaterialTheme.typography.bodySmall)
            }
        }

        Section("Appearance")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("System", "Light", "Dark").forEachIndexed { i, l -> FilterChip(mode == i, { vm.prefs.setThemeMode(i) }, { Text(l) }) }
        }
        Text("Accent colour" + if (premium) "" else " (Premium)", style = MaterialTheme.typography.titleSmall)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentThemes.forEachIndexed { i, t ->
                FilterChip(
                    (if (premium) accent else 0) == i,
                    { if (i == 0 || premium) vm.prefs.setAccent(i) else onPremium() },
                    { Text(t.name + if (i > 0 && !premium) " 🔒" else "") },
                )
            }
        }

        Section("Water")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(150, 200, 250, 330, 500).forEach { ml -> FilterChip(glass == ml, { vm.prefs.setGlassMl(ml) }, { Text("$ml ml") }) }
        }
        items.firstOrNull { it.habit.isWater }?.let { w -> OutlinedButton({ onEditWater(w.habit.id) }) { Text("Daily goal & water reminders") } }

        Section("Reminders")
        OutlinedButton(onHelp, Modifier.fillMaxWidth()) { Text("Reminders not arriving?") }

        Section("Backup")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ exportLauncher.launch("habit-tracker-backup.json") }) { Text("Export") }
            OutlinedButton({ confirmImport = true }) { Text("Import") }
        }
        Text("Backups are JSON files you save wherever you like. Importing replaces everything currently in the app.", style = MaterialTheme.typography.bodySmall)
        message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        Section("About")
        if (privacyOptions && !premium) OutlinedButton({ vm.ads.showPrivacyOptions(activity) }) { Text("Ad privacy choices") }
        TextButton({ ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.PRIVACY_POLICY_URL))) }) { Text("Privacy policy") }
        Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(16.dp))
    }
    if (confirmImport) AlertDialog(
        onDismissRequest = { confirmImport = false },
        title = { Text("Replace all data?") },
        text = { Text("Importing a backup replaces all habits and history in the app. Export first if you want to keep the current data.") },
        confirmButton = { TextButton({ confirmImport = false; importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text("Choose file") } },
        dismissButton = { TextButton({ confirmImport = false }) { Text("Cancel") } },
    )
}

private const val MAX_IMPORT_BYTES = 20 * 1024 * 1024

@Composable
private fun Section(title: String) {
    HorizontalDivider(Modifier.padding(top = 8.dp))
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumScreen(vm: HabitsViewModel, activity: Activity, onBack: () -> Unit) {
    val premium by vm.billing.premium.collectAsStateWithLifecycle()
    val prices by vm.billing.prices.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    Scaffold(topBar = {
        TopAppBar(title = { Text("Premium") }, navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } })
    }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Habit Tracker Premium", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("• Unlimited habits (free: ${FREE_HABIT_LIMIT} plus Water)\n• Accent colour themes\n• Advanced stats: 30-day rate, full-year heatmap, weekday breakdown\n• No ads")
            if (premium) {
                Text("You have Premium. Thank you!", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                OutlinedButton({
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/account/subscriptions")))
                }) { Text("Manage subscription in Google Play") }
            } else {
                PlanButton("Monthly", prices[Plan.MONTHLY], "billed monthly, cancel anytime") { vm.billing.purchase(activity, Plan.MONTHLY) }
                PlanButton("Yearly", prices[Plan.YEARLY], "billed yearly, cancel anytime") { vm.billing.purchase(activity, Plan.YEARLY) }
                PlanButton("Lifetime", prices[Plan.LIFETIME], "one-time payment, yours forever") { vm.billing.purchase(activity, Plan.LIFETIME) }
            }
            TextButton({ vm.billing.restore() }) { Text("Restore purchases") }
            Text(
                "Subscriptions renew automatically until cancelled. Manage or cancel any time in Google Play > Payments & subscriptions. " +
                    "Payment is charged to your Google Play account.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun PlanButton(title: String, price: String?, note: String, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth(), enabled = price != null) {
        Column(Modifier.padding(vertical = 4.dp)) {
            Text(if (price != null) "$title  ·  $price" else "$title  ·  unavailable", style = MaterialTheme.typography.titleMedium)
            Text(note, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** "Reminders not arriving?" - the most important support screen on Oppo/ColorOS, Xiaomi/MIUI and similar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(vm: HabitsViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val last by vm.prefs.lastReminderMs.collectAsStateWithLifecycle()
    val notifOk = ReminderEngine.canNotify(ctx)
    var testResult by remember { mutableStateOf<String?>(null) }
    val maker = Build.MANUFACTURER.lowercase()

    fun tryStart(vararg intents: Intent): Boolean {
        for (i in intents) {
            try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true } catch (_: Exception) { }
        }
        return false
    }

    val oem = when {
        maker.contains("oppo") || maker.contains("realme") || maker.contains("oneplus") ->
            "Oppo / Realme / OnePlus (ColorOS): Settings > Battery > (App battery management or Power saving) > Habit Tracker > allow background activity and auto-launch. " +
                "Also: Settings > Apps > Auto-launch (or App Management > Auto-start) > turn Habit Tracker on. Open the recent-apps screen, pull the app card down or tap its lock icon so it is not swiped away by \"clean up\"."
        maker.contains("xiaomi") || maker.contains("redmi") || maker.contains("poco") ->
            "Xiaomi / Redmi / POCO (MIUI / HyperOS): Settings > Apps > Manage apps > Habit Tracker > Autostart ON; Battery saver > No restrictions; lock the app in the recent-apps screen."
        maker.contains("huawei") || maker.contains("honor") ->
            "Huawei / Honor: Settings > Battery > App launch > Habit Tracker > Manage manually: enable Auto-launch, Secondary launch and Run in background."
        maker.contains("vivo") || maker.contains("iqoo") ->
            "Vivo (Funtouch / OriginOS): Settings > Battery > Background power consumption > Habit Tracker > Allow; also i Manager > App manager > Autostart ON."
        maker.contains("samsung") ->
            "Samsung: Settings > Battery > Background usage limits > make sure Habit Tracker is not in Sleeping or Deep sleeping apps; set the app's battery use to Unrestricted."
        else -> "Some phone brands add extra battery savers on top of Android. Look for \"Autostart\", \"App launch\" or \"Background activity\" in Settings > Battery and allow Habit Tracker."
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Reminders not arriving?") }, navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } })
    }) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Some phones stop apps in the background to save battery, which can block reminders. Work through these steps, then press the test button.",
            )
            Text("1. Notifications", style = MaterialTheme.typography.titleMedium)
            Text(if (notifOk) "Notifications are allowed for this app." else "Notifications are OFF for this app. Turn them on.")
            OutlinedButton({
                tryStart(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
            }) { Text("Open notification settings") }

            Text("2. Battery optimisation", style = MaterialTheme.typography.titleMedium)
            Text("Find Habit Tracker in the list and choose \"Don't optimise\" / \"Unrestricted\".")
            OutlinedButton({
                tryStart(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
            }) { Text("Open battery optimisation list") }

            Text("3. Autostart / background activity (your phone: ${Build.MANUFACTURER})", style = MaterialTheme.typography.titleMedium)
            Text(oem)
            OutlinedButton({
                val ok = tryStart(
                    Intent().setComponent(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")),
                    Intent().setComponent(ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity")),
                    Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
                    Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
                    Intent().setComponent(ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")),
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)),
                )
                if (!ok) testResult = "Could not open settings. Open Settings > Apps > Habit Tracker manually."
            }) { Text("Open autostart / app settings") }

            Text("4. Keep the app in recent apps", style = MaterialTheme.typography.titleMedium)
            Text("Do not swipe Habit Tracker away from the recent-apps screen and avoid \"Clean up\" / \"Boost\" buttons. Lock the app there if your phone allows it.")

            Text("5. Test it", style = MaterialTheme.typography.titleMedium)
            Button({
                testResult = if (ReminderEngine.sendTest(ctx)) "Test notification sent. Did you see it?" else "Notifications are blocked. Fix step 1 first."
            }) { Text("Send a test notification") }
            testResult?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            Text(
                if (last == 0L) "No reminder has been delivered yet." else "Last reminder delivered: ${DateFormat.getDateTimeInstance().format(Date(last))}",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Reminders may arrive a few minutes late: the app uses battery-friendly timing instead of exact alarms, and also checks every 30 minutes as a backup.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

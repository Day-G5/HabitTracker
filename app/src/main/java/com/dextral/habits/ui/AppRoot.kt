package com.dextral.habits.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dextral.habits.ads.BannerAd

/**
 * Tiny back-stack navigation: routes are strings like "today", "edit:5", "detail:3".
 * The bottom bar shows on the three tab routes only.
 */
@Composable
fun HabitsRoot(vm: HabitsViewModel, activity: Activity) {
    var stack by rememberSaveable { mutableStateOf(arrayListOf("today")) }
    val route = stack.last()
    fun push(r: String) { stack = ArrayList(stack + r) }
    fun pop() { if (stack.size > 1) stack = ArrayList(stack.dropLast(1)) }
    fun tab(r: String) { stack = arrayListOf(r) }
    BackHandler(enabled = stack.size > 1) { pop() }

    val premium by vm.billing.premium.collectAsStateWithLifecycle()
    val adsReady by vm.ads.ready.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { vm.billing.messages.collect { snack.showSnackbar(activity.getString(it)) } }

    val isTab = route in listOf("today", "stats", "settings")
    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            Column {
                // Banner only: never an interstitial, and none at all for Premium.
                if (!premium && adsReady) BannerAd()
                if (isTab) NavigationBar {
                    NavigationBarItem(route == "today", { tab("today") }, { Icon(Icons.Filled.CalendarToday, null) }, label = { Text("Today") })
                    NavigationBarItem(route == "stats", { tab("stats") }, { Icon(Icons.Filled.BarChart, null) }, label = { Text("Stats") })
                    NavigationBarItem(route == "settings", { tab("settings") }, { Icon(Icons.Filled.Settings, null) }, label = { Text("Settings") })
                }
            }
        },
    ) { pad: PaddingValues ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            val name = route.substringBefore(':')
            val arg = route.substringAfter(':', "0").toLongOrNull() ?: 0L
            when (name) {
                "today" -> TodayScreen(vm, onOpen = { push("detail:$it") }, onAdd = { push("edit:0") }, onSettings = { push("help") })
                "stats" -> StatsListScreen(vm, onOpen = { push("detail:$it") }, onPremium = { push("premium") })
                "detail" -> DetailScreen(vm, arg, onBack = ::pop, onEdit = { push("edit:$arg") }, onPremium = { push("premium") })
                "edit" -> EditScreen(vm, arg, onDone = ::pop, onPremium = { pop(); push("premium") })
                "settings" -> SettingsScreen(vm, activity, onPremium = { push("premium") }, onHelp = { push("help") }, onEditWater = { push("edit:$it") })
                "premium" -> PremiumScreen(vm, activity, onBack = ::pop)
                "help" -> HelpScreen(vm, onBack = ::pop)
                else -> tab("today")
            }
        }
    }
}

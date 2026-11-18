package com.dextral.habits

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dextral.habits.ui.HabitsRoot
import com.dextral.habits.ui.HabitsTheme
import com.dextral.habits.ui.HabitsViewModel

class MainActivity : ComponentActivity() {
    private val vm: HabitsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        vm.billing.start()
        vm.ads.start(this)
        setContent {
            val accent by vm.prefs.accent.collectAsStateWithLifecycle()
            val mode by vm.prefs.themeMode.collectAsStateWithLifecycle()
            val premium by vm.billing.premium.collectAsStateWithLifecycle()
            // A lapsed subscription falls back to the free accent.
            HabitsTheme(if (premium) accent else 0, mode) { HabitsRoot(vm, this) }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshDate()
    }
}

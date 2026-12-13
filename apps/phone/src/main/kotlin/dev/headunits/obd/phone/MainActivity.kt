package dev.headunits.obd.phone

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.data.ble.BlePermissions
import dev.headunits.obd.ui.screens.CarScreen
import dev.headunits.obd.ui.screens.ConnectScreen
import dev.headunits.obd.ui.screens.DriverTodayScreen
import dev.headunits.obd.ui.screens.LiveScreen
import dev.headunits.obd.ui.screens.RiderTodayScreen
import dev.headunits.obd.ui.screens.SettingsScreen
import dev.headunits.obd.ui.screens.TripsScreen
import dev.headunits.obd.ui.state.VehicleAction
import dev.headunits.obd.ui.state.VehicleViewModel
import dev.headunits.obd.ui.theme.VKitchenTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as VKitchenApplication
        setContent {
            VKitchenTheme(app.graph.config.line) {
                val vm: VehicleViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { VehicleViewModel(app.graph.connection, app.graph.settings, app.graph.tripStore) }
                    },
                )
                val state by vm.state.collectAsStateWithLifecycle()
                PhoneApp(state, vm::onAction)
            }
        }
    }
}

private enum class Tab(val label: String) { Today("Today"), Live("Live"), Trips("Trips"), Car("Car") }

@Composable
private fun PhoneApp(state: dev.headunits.obd.ui.state.VehicleUiState, onAction: (VehicleAction) -> Unit) {
    val context = LocalContext.current
    var tab by remember { mutableStateOf(Tab.Today) }
    var pending by remember { mutableStateOf<VehicleAction?>(null) }
    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        if (granted.values.all { it }) pending?.let(onAction)
        pending = null
    }

    LaunchedEffect(Unit) {
        if (state.demoMode && !state.connection.isConnected) onAction(VehicleAction.StartDemo)
    }

    val guardedAction: (VehicleAction) -> Unit = { action ->
        if (action is VehicleAction.Connect && action.target !is ConnectionTarget.Tcp && action.target != ConnectionTarget.Demo) {
            val missing = BlePermissions.requiredForSdk().filter {
                ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isNotEmpty()) {
                pending = action
                permissionLauncher.launch(missing.toTypedArray())
            } else {
                onAction(action)
            }
        } else {
            onAction(action)
        }
    }

    if (state.connection.state == dev.headunits.obd.core.model.ConnectionState.Disconnected && !state.demoMode) {
        ConnectScreen(state, guardedAction)
        return
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { entry ->
                    NavigationBarItem(
                        selected = tab == entry,
                        onClick = { tab = entry },
                        icon = { Text("•") },
                        label = { Text(entry.label) },
                    )
                }
            }
        },
    ) { padding ->
        when (tab) {
            Tab.Today -> if (state.profile.line == dev.headunits.obd.core.model.ProductLine.Rider) {
                RiderTodayScreen(state, guardedAction, Modifier.padding(padding))
            } else {
                DriverTodayScreen(state, guardedAction, Modifier.padding(padding))
            }
            Tab.Live -> LiveScreen(state, guardedAction, Modifier.padding(padding))
            Tab.Trips -> TripsScreen(state, guardedAction, Modifier.padding(padding))
            Tab.Car -> CarScreen(state, guardedAction, Modifier.padding(padding))
        }
    }
}

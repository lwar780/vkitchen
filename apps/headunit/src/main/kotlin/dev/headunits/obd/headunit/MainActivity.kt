package dev.headunits.obd.headunit

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.headunits.obd.core.model.ConnectionState
import dev.headunits.obd.ui.screens.ConnectScreen
import dev.headunits.obd.ui.screens.HeadunitDashboard
import dev.headunits.obd.ui.state.VehicleAction
import dev.headunits.obd.ui.state.VehicleUiState
import dev.headunits.obd.ui.state.VehicleViewModel
import dev.headunits.obd.ui.theme.VKitchenTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val app = application as VKitchenApplication
        setContent {
            VKitchenTheme(app.graph.config.line) {
                val vm: VehicleViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { VehicleViewModel(app.graph.connection, app.graph.settings, app.graph.tripStore) }
                    },
                )
                val state by vm.state.collectAsStateWithLifecycle()
                HeadunitApp(state, vm::onAction)
            }
        }
    }
}

@Composable
private fun HeadunitApp(state: VehicleUiState, onAction: (VehicleAction) -> Unit) {
    LaunchedEffect(Unit) {
        if (state.demoMode && !state.connection.isConnected) onAction(VehicleAction.StartDemo)
    }
    if (state.connection.state == ConnectionState.Disconnected && !state.demoMode) {
        ConnectScreen(state, onAction)
    } else {
        HeadunitDashboard(state, onAction)
    }
}

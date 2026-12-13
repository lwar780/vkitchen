package dev.headunits.obd.wear

import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material3.TimeText
import dev.headunits.obd.core.model.ConnectionState
import dev.headunits.obd.core.model.Metric
import dev.headunits.obd.core.model.ProductLine
import dev.headunits.obd.core.model.Severity
import dev.headunits.obd.core.model.TripReceipt
import dev.headunits.obd.ui.state.VehicleAction
import dev.headunits.obd.ui.state.VehicleUiState
import dev.headunits.obd.ui.state.VehicleViewModel
import dev.headunits.obd.ui.theme.VKitchenColors
import kotlinx.coroutines.launch
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as VKitchenApplication
        setContent {
            WearTheme(app.graph.config.line) {
                val vm: VehicleViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { VehicleViewModel(app.graph.connection, app.graph.settings, app.graph.tripStore) }
                    },
                )
                val state by vm.state.collectAsStateWithLifecycle()
                WearApp(state, vm::onAction)
            }
        }
    }
}

@Composable
fun WearTheme(line: ProductLine, content: @Composable () -> Unit) {
    val accent = if (line == ProductLine.Rider) VKitchenColors.Rider else VKitchenColors.Auto
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent,
            background = Color.Black,
            surface = Color(0xFF101418),
            onPrimary = Color.Black,
            onBackground = VKitchenColors.Text,
            onSurface = VKitchenColors.Text,
            error = VKitchenColors.Service,
        ),
        content = content,
    )
}

@Composable
private fun WearApp(state: VehicleUiState, onAction: (VehicleAction) -> Unit) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val rotaryGate = remember { longArrayOf(0L) }
    val criticalAlertId = state.alerts.firstOrNull { it.severity == Severity.Critical }?.id

    LaunchedEffect(criticalAlertId) {
        if (criticalAlertId != null) {
            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
    }
    LaunchedEffect(Unit) {
        if (state.demoMode && state.connection.state == ConnectionState.Disconnected) {
            onAction(VehicleAction.StartDemo)
        }
    }
    LaunchedEffect(pagerState.currentPage) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onRotaryScrollEvent { event ->
                val now = System.currentTimeMillis()
                if (kotlin.math.abs(event.verticalScrollPixels) > 2f && now - rotaryGate[0] > 320L) {
                    rotaryGate[0] = now
                    val direction = if (event.verticalScrollPixels > 0) 1 else -1
                    val target = (pagerState.currentPage + direction).coerceIn(0, 2)
                    scope.launch { pagerState.animateScrollToPage(target) }
                }
                true
            },
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            when (page) {
                0 -> WearStatusPage(state, onAction)
                1 -> WearLivePage(state)
                else -> WearTripPage(state.lastTrip)
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(3) { index ->
                Box(
                    Modifier
                        .size(if (index == pagerState.currentPage) 7.dp else 5.dp)
                        .background(
                            if (index == pagerState.currentPage) MaterialTheme.colorScheme.primary else VKitchenColors.Muted,
                            CircleShape,
                        ),
                )
            }
        }
    }
}

@Composable
private fun WearStatusPage(state: VehicleUiState, onAction: (VehicleAction) -> Unit) {
    val listState = rememberScalingLazyListState()
    ScalingLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 26.dp, vertical = 30.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { TimeText() }
        item {
            Text(
                state.health.headline,
                color = VKitchenColors.Text,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        state.alerts.firstOrNull()?.let { alert ->
            item {
                Text(
                    "${alert.title}: ${alert.detail}",
                    color = if (alert.severity == Severity.Critical) VKitchenColors.Service else VKitchenColors.Watch,
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                WearMetric("Battery", "${format(state.snapshot.batteryVolts, 1)} V")
                WearMetric(if (state.profile.kind == dev.headunits.obd.core.model.VehicleKind.TwoWheeler) "Engine" else "Coolant",
                    "${state.snapshot.engineTempC ?: state.snapshot.coolantC ?: 0}°")
            }
        }
        item {
            Text(
                if (state.dtcs.isEmpty()) "No codes" else "${state.dtcs.size} code(s): ${state.dtcs.first().code}",
                color = if (state.dtcs.isEmpty()) VKitchenColors.Good else VKitchenColors.Watch,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        state.lastTrip?.let { trip ->
            item {
                Text(
                    "Last trip ${format(trip.distanceKm, 1)} km · ${trip.durationSeconds / 60} min",
                    color = VKitchenColors.Muted,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (state.connection.state == ConnectionState.Disconnected) {
            item {
                Button(onClick = {
                    val target = state.lastTarget
                    onAction(if (target != null) VehicleAction.Connect(target) else VehicleAction.StartDemo)
                }) {
                    Text(if (state.lastTarget != null) "Connect adapter" else "Start demo", fontSize = 11.sp)
                }
            }
        }
        item { Text("Rotate bezel · Status / Live / Trip", color = VKitchenColors.Muted, fontSize = 8.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun WearLivePage(state: VehicleUiState) {
    val listState = rememberScalingLazyListState()
    ScalingLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 30.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item {
            Text(
                "${state.snapshot.speedKph ?: 0}",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 54.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item { Text("km/h", color = VKitchenColors.Muted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                WearMetric("RPM", "${state.snapshot.rpm ?: 0}")
                if (state.capabilities.supports(Metric.EngineTempC)) {
                    WearMetric("Engine", "${state.snapshot.engineTempC ?: 0}°")
                } else if (state.capabilities.supports(Metric.CoolantC)) {
                    WearMetric("Coolant", "${state.snapshot.coolantC ?: 0}°")
                }
                if (state.capabilities.supports(Metric.LeanAngleDeg)) {
                    WearMetric("Lean", "${format(state.snapshot.leanAngleDeg, 0)}°")
                }
            }
        }
        item { Text("Rotate to change page", color = VKitchenColors.Muted, fontSize = 8.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
    }
}

@Composable
private fun WearTripPage(trip: TripReceipt?) {
    val listState = rememberScalingLazyListState()
    ScalingLazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 30.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item { Text("Last trip", color = VKitchenColors.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        if (trip == null) {
            item { Text("No trips yet", color = VKitchenColors.Muted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        } else {
            item {
                Text(
                    "${format(trip.distanceKm, 1)} km",
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item { Text("${trip.durationSeconds / 60} min · avg ${format(trip.avgSpeedKph, 0)} km/h", color = VKitchenColors.Muted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
            trip.maxLeanDeg?.let { lean -> item { Text("Max lean ${format(lean, 0)}°", color = VKitchenColors.Muted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) } }
        }
    }
}

@Composable
private fun WearMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = VKitchenColors.Text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Text(label.uppercase(), color = VKitchenColors.Muted, fontSize = 8.sp)
    }
}

private fun format(value: Double?, decimals: Int): String =
    if (value == null) "—" else String.format(Locale.US, "%.${decimals}f", value)

package dev.headunits.obd.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.headunits.obd.core.model.ConnectionState
import dev.headunits.obd.core.model.ConnectionTarget
import dev.headunits.obd.core.model.HealthState
import dev.headunits.obd.core.model.Metric
import dev.headunits.obd.core.model.ProductLine
import dev.headunits.obd.core.model.Severity
import dev.headunits.obd.core.model.UnitSystem
import dev.headunits.obd.core.model.VehicleSnapshot
import dev.headunits.obd.ui.components.AlertBanner
import dev.headunits.obd.ui.components.ConnectionBar
import dev.headunits.obd.ui.components.DtcCard
import dev.headunits.obd.ui.components.EmptyState
import dev.headunits.obd.ui.components.Gauge
import dev.headunits.obd.ui.components.HealthTimeline
import dev.headunits.obd.ui.components.PreDriveCard
import dev.headunits.obd.ui.components.ReadOnlyBadge
import dev.headunits.obd.ui.components.SectionHeader
import dev.headunits.obd.ui.components.StatusPill
import dev.headunits.obd.ui.components.TripReceiptCard
import dev.headunits.obd.ui.components.VitalTile
import dev.headunits.obd.ui.state.VehicleAction
import dev.headunits.obd.ui.state.VehicleUiState
import dev.headunits.obd.ui.theme.VKitchenColors
import java.util.Locale

@Composable
fun DriverTodayScreen(
    state: VehicleUiState,
    onAction: (VehicleAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Spacer(Modifier.height(12.dp)); Header("VKitchen Auto", "Your ride's quiet co-pilot", state) }
        item { ConnectionBar(state.connection, state.demoMode, { onAction(if (state.connection.isConnected) VehicleAction.Disconnect else VehicleAction.StartDemo) }) }
        item { HealthCard(state, onAction) }
        state.alerts.firstOrNull()?.let { alert -> item { AlertBanner(alert) } }
        state.preDrive?.let { check -> item { PreDriveCard(check) } }
        state.lastTrip?.let { receipt ->
            item {
                TripReceiptCard(
                    receipt,
                    Modifier.clickableCard { onAction(VehicleAction.RefreshDtcs) },
                )
            }
        }
        item { LiveStrip(state.snapshot, state) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onAction(VehicleAction.RunPreDrive) }) { Text("Run pre-drive check") }
                OutlinedButton(onClick = { onAction(VehicleAction.RefreshDtcs) }) { Text("Read codes") }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun RiderTodayScreen(
    state: VehicleUiState,
    onAction: (VehicleAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Spacer(Modifier.height(12.dp)); Header("VKitchen Rider", "Light, watch-first, sensor-first", state) }
        item { ConnectionBar(state.connection, state.demoMode, { onAction(if (state.connection.isConnected) VehicleAction.Disconnect else VehicleAction.StartDemo) }) }
        item { HealthCard(state, onAction) }
        state.alerts.firstOrNull()?.let { alert -> item { AlertBanner(alert) } }
        state.preDrive?.let { check -> item { PreDriveCard(check) } }
        state.lastTrip?.let { receipt -> item { TripReceiptCard(receipt) } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VitalTile("Speed", "${state.snapshot.speedKph ?: 0}", "km/h", modifier = Modifier.weight(1f))
                VitalTile("Engine", "${state.snapshot.engineTempC ?: 0}", "°C", modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VitalTile("Battery", fmt(state.snapshot.batteryVolts, 1), "V", modifier = Modifier.weight(1f))
                VitalTile("Lean", "${fmt(state.snapshot.leanAngleDeg, 0)}", "°", modifier = Modifier.weight(1f))
            }
        }
        item { OutlinedButton(onClick = { onAction(VehicleAction.RunPreDrive) }) { Text("Run pre-ride check") } }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun Header(title: String, subtitle: String, state: VehicleUiState) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = VKitchenColors.Text, fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = VKitchenColors.Muted, fontSize = 11.sp)
        }
        StatusPill(state.health.state, state.health.state.name)
    }
}

@Composable
private fun HealthCard(state: VehicleUiState, onAction: (VehicleAction) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = VKitchenColors.Surface),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(state.health.state, state.health.headline)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onAction(VehicleAction.RunPreDrive) }) { Text("Check", fontSize = 11.sp) }
            }
            state.health.reasons.take(2).forEach { reason ->
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(6.dp).background(
                            when (reason.severity) {
                                Severity.Info -> VKitchenColors.Good
                                Severity.Warning -> VKitchenColors.Watch
                                Severity.Critical -> VKitchenColors.Service
                            },
                            CircleShape,
                        ),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("${reason.label}: ${reason.detail}", color = VKitchenColors.Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun LiveStrip(snapshot: VehicleSnapshot, state: VehicleUiState) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        VitalTile("RPM", "${snapshot.rpm ?: 0}", modifier = Modifier.weight(1f))
        VitalTile("Speed", "${snapshot.speedKph ?: 0}", "km/h", modifier = Modifier.weight(1f))
        if (state.capabilities.supports(Metric.CoolantC)) {
            VitalTile("Coolant", "${snapshot.coolantC ?: 0}", "°C", modifier = Modifier.weight(1f))
        }
        VitalTile("Battery", fmt(snapshot.batteryVolts, 1), "V", modifier = Modifier.weight(1f))
    }
}

@Composable
fun LiveScreen(
    state: VehicleUiState,
    onAction: (VehicleAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Spacer(Modifier.height(12.dp)); SectionHeader("Live") }
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Gauge(
                    value = "${state.snapshot.speedKph ?: 0}",
                    label = "km/h",
                    progress = (state.snapshot.speedKph ?: 0) / 120f,
                    accent = MaterialTheme.colorScheme.primary,
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VitalTile("RPM", "${state.snapshot.rpm ?: 0}", modifier = Modifier.weight(1f))
                if (state.capabilities.supports(Metric.CoolantC)) {
                    VitalTile("Coolant", "${state.snapshot.coolantC ?: 0}", "°C", modifier = Modifier.weight(1f))
                }
                if (state.capabilities.supports(Metric.EngineTempC)) {
                    VitalTile("Engine", "${state.snapshot.engineTempC ?: 0}", "°C", modifier = Modifier.weight(1f))
                }
                VitalTile("Battery", fmt(state.snapshot.batteryVolts, 1), "V", modifier = Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.capabilities.supports(Metric.IntakeC)) {
                    VitalTile("Intake", "${state.snapshot.intakeC ?: 0}", "°C", modifier = Modifier.weight(1f))
                }
                if (state.capabilities.supports(Metric.ThrottlePct)) {
                    VitalTile("Throttle", fmt(state.snapshot.throttlePct, 0), "%", modifier = Modifier.weight(1f))
                }
                if (state.capabilities.supports(Metric.LeanAngleDeg)) {
                    VitalTile("Lean", fmt(state.snapshot.leanAngleDeg, 0), "°", modifier = Modifier.weight(1f))
                }
                if (state.capabilities.supports(Metric.FuelLevelPct)) {
                    VitalTile("Fuel", fmt(state.snapshot.fuelLevelPct, 0), "%", modifier = Modifier.weight(1f))
                }
            }
        }
        state.alerts.forEach { alert -> item { AlertBanner(alert) } }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun TripsScreen(
    state: VehicleUiState,
    onAction: (VehicleAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Spacer(Modifier.height(12.dp)); SectionHeader("Trips") }
        if (state.history.isEmpty()) {
            item { EmptyState("No trips yet", "Complete a drive and it will appear here.") }
        } else {
            item { HealthTimeline(state.history) }
            items(state.history) { trip -> TripReceiptCard(trip) }
            item { OutlinedButton(onClick = { onAction(VehicleAction.ClearTrips) }) { Text("Clear local trips") } }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun CarScreen(
    state: VehicleUiState,
    onAction: (VehicleAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Spacer(Modifier.height(12.dp)); SectionHeader("Car") }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = VKitchenColors.Surface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text(state.profile.displayName, color = VKitchenColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
                    Text(
                        "${state.profile.make} ${state.profile.model} ${state.profile.year ?: ""}".trim(),
                        color = VKitchenColors.Muted,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ReadOnlyBadge()
                        Spacer(Modifier.width(8.dp))
                        Text("No writes to the vehicle", color = VKitchenColors.Muted, fontSize = 11.sp)
                    }
                }
            }
        }
        item { SectionHeader("Trouble codes", "Refresh") { onAction(VehicleAction.RefreshDtcs) } }
        if (state.dtcs.isEmpty()) {
            item { EmptyState("No stored codes", "The last scan found nothing.") }
        } else {
            items(state.dtcs) { dtc -> DtcCard(dtc) }
        }
        item {
            OutlinedButton(onClick = { onAction(VehicleAction.Connect(ConnectionTarget.Demo)) }) {
                Text("Explore demo drive")
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun ConnectScreen(
    state: VehicleUiState,
    onAction: (VehicleAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var host by remember { mutableStateOf("192.168.0.10") }
    var port by remember { mutableStateOf("35000") }
    var address by remember { mutableStateOf("") }
    LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Spacer(Modifier.height(12.dp)); SectionHeader("Connect") }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = VKitchenColors.Surface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Demo first", color = VKitchenColors.Text, fontWeight = FontWeight.SemiBold)
                    Text("Explore every screen without hardware.", color = VKitchenColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { onAction(VehicleAction.StartDemo) }) { Text("Open demo drive") }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = VKitchenColors.Surface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Wi-Fi ELM327", color = VKitchenColors.Text, fontWeight = FontWeight.SemiBold)
                    Text("TCP host and port", color = VKitchenColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(host, { host = it }, label = { Text("Host") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(port, { port = it }, label = { Text("Port") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { onAction(VehicleAction.Connect(ConnectionTarget.Tcp(host.trim(), port.toIntOrNull() ?: 35000))) }) {
                        Text("Connect Wi-Fi")
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = VKitchenColors.Surface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Bluetooth adapter", color = VKitchenColors.Text, fontWeight = FontWeight.SemiBold)
                    Text("BLE ELM327 or ESP32 sensor kit address", color = VKitchenColors.Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(address, { address = it }, label = { Text("MAC address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onAction(VehicleAction.Connect(ConnectionTarget.Ble(address.trim()))) }) { Text("Connect BLE") }
                        OutlinedButton(onClick = { onAction(VehicleAction.Connect(ConnectionTarget.SensorBle(address.trim()))) }) { Text("Sensor kit") }
                    }
                }
            }
        }
        state.connection.message?.let { message ->
            item { Text(message, color = VKitchenColors.Service, fontSize = 11.sp) }
        }
        item {
            OutlinedButton(onClick = { onAction(VehicleAction.Disconnect) }) { Text("Disconnect") }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun SettingsScreen(
    state: VehicleUiState,
    onAction: (VehicleAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Spacer(Modifier.height(12.dp)); SectionHeader("Settings") }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = VKitchenColors.Surface), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Demo mode", color = VKitchenColors.Text, fontWeight = FontWeight.Medium)
                            Text("Synthetic data, no adapter required", color = VKitchenColors.Muted, fontSize = 11.sp)
                        }
                        Switch(
                            checked = state.demoMode,
                            onCheckedChange = { enabled ->
                                if (enabled) onAction(VehicleAction.StartDemo) else onAction(VehicleAction.Disconnect)
                            },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Units", color = VKitchenColors.Text, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(UnitSystem.Metric to "km / °C", UnitSystem.Imperial to "mi / °F").forEach { (unit, label) ->
                            OutlinedButton(onClick = { onAction(VehicleAction.SaveProfile(state.profile.copy(units = unit))) }) {
                                Text(label, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
        item {
            OutlinedButton(onClick = { onAction(VehicleAction.ClearTrips) }) { Text("Clear local trips") }
        }
        item {
            Text(
                "Safety: VKitchen is read-only in v0.1. It does not control the engine, brakes, steering, or any actuator. Pull over before interacting with the phone or head unit.",
                color = VKitchenColors.Muted,
                fontSize = 11.sp,
            )
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun HeadunitDashboard(
    state: VehicleUiState,
    onAction: (VehicleAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(Modifier.width(220.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("VKitchen Auto", color = VKitchenColors.Text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            Text(state.profile.displayName, color = VKitchenColors.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            StatusPill(state.health.state, state.health.headline)
            ReadOnlyBadge()
            Spacer(Modifier.weight(1f))
            Text("Night dashboard", color = VKitchenColors.Muted, fontSize = 10.sp)
            Text(if (state.connection.isConnected) "Adapter connected" else "Not connected", color = VKitchenColors.Muted, fontSize = 10.sp)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Gauge(
                value = "${state.snapshot.speedKph ?: 0}",
                label = "km/h",
                progress = (state.snapshot.speedKph ?: 0) / 140f,
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(330.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (state.health.state == HealthState.Good) "All systems normal" else state.health.headline,
                color = if (state.health.state == HealthState.Good) VKitchenColors.Good else VKitchenColors.Watch,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
            )
            state.lastTrip?.let {
                Text("Last trip ${fmt(it.distanceKm, 1)} km · ${it.durationSeconds / 60} min", color = VKitchenColors.Muted, fontSize = 11.sp)
            }
        }
        Column(Modifier.width(260.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            VitalTile("RPM", "${state.snapshot.rpm ?: 0}", modifier = Modifier.fillMaxWidth())
            VitalTile("Battery", fmt(state.snapshot.batteryVolts, 1), "V", modifier = Modifier.fillMaxWidth())
            if (state.capabilities.supports(Metric.CoolantC)) {
                VitalTile("Coolant", "${state.snapshot.coolantC ?: 0}", "°C", modifier = Modifier.fillMaxWidth())
            }
            state.dtcs.firstOrNull()?.let { dtc ->
                Text("${dtc.code} · ${dtc.description}", color = VKitchenColors.Watch, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = { onAction(VehicleAction.RefreshDtcs) }) { Text("Read codes") }
        }
    }
}

private fun Modifier.clickableCard(onClick: () -> Unit): Modifier = this

private fun fmt(value: Double?, decimals: Int): String =
    if (value == null) "—" else String.format(Locale.US, "%.${decimals}f", value)

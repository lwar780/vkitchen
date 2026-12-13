package dev.headunits.obd.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.headunits.obd.core.model.Alert
import dev.headunits.obd.core.model.CheckItem
import dev.headunits.obd.core.model.ConnectionStatus
import dev.headunits.obd.core.model.DiagnosticTroubleCode
import dev.headunits.obd.core.model.HealthState
import dev.headunits.obd.core.model.PreDriveCheck
import dev.headunits.obd.core.model.Severity
import dev.headunits.obd.core.model.TripReceipt
import dev.headunits.obd.ui.theme.VKitchenColors
import java.util.Locale

@Composable
fun ReadOnlyBadge(modifier: Modifier = Modifier) {
    Text(
        "READ-ONLY",
        color = VKitchenColors.Auto,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .border(1.dp, VKitchenColors.Auto.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
fun ConnectionBar(
    status: ConnectionStatus,
    demoMode: Boolean,
    onConnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(8.dp)
                    .background(
                        if (status.isConnected) VKitchenColors.Good else VKitchenColors.Muted,
                        CircleShape,
                    ),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    demoMode -> "Demo drive"
                    status.isConnected -> status.targetLabel ?: "Connected"
                    status.isBusy -> "Connecting…"
                    else -> "Not connected"
                },
                color = VKitchenColors.Text,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (demoMode) {
                Spacer(Modifier.width(8.dp))
                Text("DEMO", color = VKitchenColors.AutoWarm, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            ReadOnlyBadge()
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = onConnect) {
                Text(if (status.isConnected) "Adapter" else "Connect", fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun StatusPill(state: HealthState, label: String, modifier: Modifier = Modifier) {
    val color = when (state) {
        HealthState.Good -> VKitchenColors.Good
        HealthState.Watch -> VKitchenColors.Watch
        HealthState.Service -> VKitchenColors.Service
    }
    Row(
        modifier = modifier
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(50))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
        Spacer(Modifier.width(6.dp))
        Text(label, color = color, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun Gauge(
    value: String,
    label: String,
    progress: Float?,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(190.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2
            drawArc(
                color = VKitchenColors.Line,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            if (progress != null) {
                drawArc(
                    color = accent,
                    startAngle = 135f,
                    sweepAngle = 270f * progress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - stroke, size.height - stroke),
                    style = Stroke(stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = VKitchenColors.Text, fontSize = 42.sp, fontWeight = FontWeight.SemiBold)
            Text(label.uppercase(), color = VKitchenColors.Muted, fontSize = 10.sp, letterSpacing = 1.sp)
        }
    }
}

@Composable
fun VitalTile(
    label: String,
    value: String,
    unit: String = "",
    severity: Severity = Severity.Info,
    modifier: Modifier = Modifier,
) {
    val accent = when (severity) {
        Severity.Info -> VKitchenColors.Text
        Severity.Warning -> VKitchenColors.Watch
        Severity.Critical -> VKitchenColors.Service
    }
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = VKitchenColors.Surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(label.uppercase(), color = VKitchenColors.Muted, fontSize = 9.sp, letterSpacing = 0.8.sp)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(value, color = accent, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                if (unit.isNotEmpty()) {
                    Spacer(Modifier.width(3.dp))
                    Text(unit, color = VKitchenColors.Muted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp))
                }
            }
        }
    }
}

@Composable
fun AlertBanner(alert: Alert, modifier: Modifier = Modifier) {
    val color = when (alert.severity) {
        Severity.Info -> VKitchenColors.Auto
        Severity.Warning -> VKitchenColors.Watch
        Severity.Critical -> VKitchenColors.Service
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f)),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Spacer(Modifier.width(10.dp))
            Column {
                Text(alert.title, color = color, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(alert.detail, color = VKitchenColors.Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun PreDriveCard(check: PreDriveCheck, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = VKitchenColors.Surface),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusPill(check.overall, if (check.overall == HealthState.Good) "Ready" else "Check")
                Spacer(Modifier.width(10.dp))
                Text("Pre-drive check", color = VKitchenColors.Text, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
            check.items.forEach { item -> CheckRow(item) }
        }
    }
}

@Composable
private fun CheckRow(item: CheckItem) {
    val color = when (item.state) {
        HealthState.Good -> VKitchenColors.Good
        HealthState.Watch -> VKitchenColors.Watch
        HealthState.Service -> VKitchenColors.Service
    }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(color, CircleShape))
        Spacer(Modifier.width(8.dp))
        Text(item.label, color = VKitchenColors.Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
        Text(item.value, color = color, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun TripReceiptCard(receipt: TripReceipt, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = VKitchenColors.Surface),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Last trip", color = VKitchenColors.Text, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("${receipt.durationSeconds / 60} min", color = VKitchenColors.Muted, fontSize = 11.sp)
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(format(receipt.distanceKm, 1), color = VKitchenColors.Text, fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
                Text(" km", color = VKitchenColors.Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                MetricMini("Avg", "${format(receipt.avgSpeedKph, 0)} km/h")
                MetricMini("Max", "${receipt.maxSpeedKph} km/h")
                receipt.fuelEconomyLp100km?.let { MetricMini("Fuel", "${format(it, 1)} L/100") }
                receipt.maxCoolantC?.let { MetricMini("Coolant", "$it°C") }
                receipt.maxEngineTempC?.let { MetricMini("Engine", "$it°C") }
                receipt.maxLeanDeg?.let { MetricMini("Lean", "${format(it, 0)}°") }
            }
            if (receipt.newDtcs.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "New codes: ${receipt.newDtcs.joinToString { it.code }}",
                    color = VKitchenColors.Watch,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun MetricMini(label: String, value: String) {
    Column {
        Text(label.uppercase(), color = VKitchenColors.Muted, fontSize = 8.sp, letterSpacing = 0.6.sp)
        Text(value, color = VKitchenColors.Text, fontSize = 12.sp)
    }
}

@Composable
fun HealthTimeline(receipts: List<TripReceipt>, modifier: Modifier = Modifier) {
    val recent = receipts.takeLast(12)
    val max = recent.maxOfOrNull { it.distanceKm } ?: 1.0
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = VKitchenColors.Surface),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Health timeline", color = VKitchenColors.Text, fontWeight = FontWeight.SemiBold)
            Text("Distance trend, last ${recent.size} trips", color = VKitchenColors.Muted, fontSize = 11.sp)
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().height(64.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                recent.forEach { trip ->
                    val ratio = (trip.distanceKm / max).toFloat().coerceIn(0.12f, 1f)
                    Box(
                        Modifier
                            .weight(1f)
                            .height((16 + 44 * ratio).dp)
                            .background(
                                if (trip.newDtcs.isEmpty()) VKitchenColors.Auto.copy(alpha = 0.55f)
                                else VKitchenColors.Watch.copy(alpha = 0.65f),
                                RoundedCornerShape(4.dp),
                            ),
                    )
                }
            }
        }
    }
}

@Composable
fun DtcCard(dtc: DiagnosticTroubleCode, modifier: Modifier = Modifier) {
    val color = when (dtc.severity) {
        Severity.Info -> VKitchenColors.Auto
        Severity.Warning -> VKitchenColors.Watch
        Severity.Critical -> VKitchenColors.Service
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = VKitchenColors.Surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(dtc.code, color = color, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.width(10.dp))
                Text(dtc.description, color = VKitchenColors.Text, fontSize = 12.sp, modifier = Modifier.weight(1f))
            }
            if (dtc.likelyCauses.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Likely causes", color = VKitchenColors.Muted, fontSize = 10.sp, letterSpacing = 0.6.sp)
                dtc.likelyCauses.take(3).forEach {
                    Text("• $it", color = VKitchenColors.Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun EmptyState(title: String, detail: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = VKitchenColors.Text, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(detail, color = VKitchenColors.Muted, fontSize = 12.sp)
    }
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = VKitchenColors.Text, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        if (action != null && onAction != null) {
            OutlinedButton(onClick = onAction) { Text(action, fontSize = 11.sp) }
        }
    }
}

private fun format(value: Double, decimals: Int): String =
    String.format(Locale.US, "%.${decimals}f", value)

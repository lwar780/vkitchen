package dev.headunits.obd.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.headunits.obd.core.model.ProductLine

object VKitchenColors {
    val Ink = Color(0xFF0B0F14)
    val Surface = Color(0xFF121821)
    val SurfaceHigh = Color(0xFF1A2230)
    val Line = Color(0xFF273244)
    val Text = Color(0xFFF2F6FA)
    val Muted = Color(0xFF9AA8BA)
    val Auto = Color(0xFF44D7C4)
    val AutoWarm = Color(0xFFFFB454)
    val Rider = Color(0xFFFF8A5B)
    val Good = Color(0xFF5BD6A2)
    val Watch = Color(0xFFFFC857)
    val Service = Color(0xFFFF6B6B)
}

private val AutoScheme = darkColorScheme(
    primary = VKitchenColors.Auto,
    secondary = VKitchenColors.AutoWarm,
    background = VKitchenColors.Ink,
    surface = VKitchenColors.Surface,
    surfaceVariant = VKitchenColors.SurfaceHigh,
    onPrimary = VKitchenColors.Ink,
    onBackground = VKitchenColors.Text,
    onSurface = VKitchenColors.Text,
    onSurfaceVariant = VKitchenColors.Muted,
    error = VKitchenColors.Service,
)

private val RiderScheme = AutoScheme.copy(
    primary = VKitchenColors.Rider,
    secondary = VKitchenColors.AutoWarm,
)

@Composable
fun VKitchenTheme(
    line: ProductLine = ProductLine.Auto,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (line == ProductLine.Rider) RiderScheme else AutoScheme,
        typography = MaterialTheme.typography.copy(
            displayLarge = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 56.sp,
                letterSpacing = (-1).sp,
            ),
            headlineMedium = TextStyle(
                fontWeight = FontWeight.SemiBold,
                fontSize = 24.sp,
            ),
            titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 15.sp),
            labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.4.sp),
        ),
        content = content,
    )
}

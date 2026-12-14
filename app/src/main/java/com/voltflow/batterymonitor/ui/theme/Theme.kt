package com.voltflow.batterymonitor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AmoledBackground = Color(0xFF080C12)
val AmoledSurface = Color(0xFF101722)
val AmoledSurfaceVariant = Color(0xFF182232)
val ElectricEmerald = Color(0xFF00E676)
val ElectricCyan = Color(0xFF00E5FF)
val ThermalAmber = Color(0xFFFFAB00)
val DischargeCoral = Color(0xFFFF5252)
val TextPrimary = Color(0xFFF4F7FB)
val TextSecondary = Color(0xFF8FA3BF)
val SubtleBorder = Color(0xFF223044)

private val VoltFlowDarkColors = darkColorScheme(
    primary = ElectricEmerald,
    secondary = ElectricCyan,
    tertiary = ThermalAmber,
    background = AmoledBackground,
    surface = AmoledSurface,
    surfaceVariant = AmoledSurfaceVariant,
    onPrimary = Color(0xFF00210E),
    onSecondary = Color(0xFF002026),
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    error = DischargeCoral
)

@Composable
fun VoltFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VoltFlowDarkColors,
        content = content
    )
}

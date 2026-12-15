package com.voltflow.batterymonitor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.voltflow.batterymonitor.data.model.AppSettings
import java.util.Locale
import kotlin.math.abs

@Immutable
data class VfColors(
    val bgApp: Color,
    val bgCard: Color,
    val bgCardInner: Color,
    val bgNav: Color,
    val pillActive: Color,
    val green: Color = Color(0xFF95D59B),
    val greenBright: Color = Color(0xFF8CE094),
    val coral: Color = Color(0xFFF4A29E),
    val coralBg: Color = Color(0x24F4A29E),
    val amber: Color = Color(0xFFD7B98E),
    val textPrimary: Color = Color(0xFFECEFEC),
    val textSecondary: Color = Color(0xFF9BA39B),
    val textMuted: Color = Color(0xFF6E766E),
    val track: Color = Color(0xFF252A25),
    val barIdle: Color = Color(0xFF364537),
    val peakBar: Color = Color(0xFF3A4F3B),
    val border: Color = Color(0x0FFFFFFF)
)

val DarkOlive = VfColors(
    bgApp = Color(0xFF111411),
    bgCard = Color(0xFF1B1F1B),
    bgCardInner = Color(0xFF242924),
    bgNav = Color(0xFF161A16),
    pillActive = Color(0xFF334334)
)

val AmoledBlack = VfColors(
    bgApp = Color(0xFF000000),
    bgCard = Color(0xFF121412),
    bgCardInner = Color(0xFF1B1E1B),
    bgNav = Color(0xFF0A0C0A),
    pillActive = Color(0xFF2A372B)
)

val LocalVf = staticCompositionLocalOf { DarkOlive }
val LocalSettings = staticCompositionLocalOf { AppSettings() }

object Vf {
    val c: VfColors
        @Composable @ReadOnlyComposable get() = LocalVf.current
    val s: AppSettings
        @Composable @ReadOnlyComposable get() = LocalSettings.current
}

/** Picks the Romanian or English text depending on the app language. */
@Composable
@ReadOnlyComposable
fun t(en: String, ro: String): String = if (LocalSettings.current.isRomanian) ro else en

fun tr(settings: AppSettings, en: String, ro: String): String = if (settings.isRomanian) ro else en

@Composable
fun VoltFlowTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val colors = if (settings.themeIdx == 1) AmoledBlack else DarkOlive
    val scheme = darkColorScheme(
        primary = colors.green,
        onPrimary = Color(0xFF111411),
        secondary = colors.greenBright,
        background = colors.bgApp,
        surface = colors.bgCard,
        surfaceVariant = colors.bgCardInner,
        surfaceContainer = colors.bgCard,
        surfaceContainerHigh = colors.bgCard,
        surfaceContainerLow = colors.bgCard,
        onBackground = colors.textPrimary,
        onSurface = colors.textPrimary,
        onSurfaceVariant = colors.textSecondary,
        outline = colors.textMuted,
        error = colors.coral
    )
    CompositionLocalProvider(LocalVf provides colors, LocalSettings provides settings) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

// ---------- Formatting helpers ----------

fun formatTemp(celsius: Float, fahrenheit: Boolean): String =
    if (fahrenheit) String.format(Locale.US, "%.1f°F", celsius * 9f / 5f + 32f)
    else String.format(Locale.US, "%.1f°C", celsius)

fun formatDuration(minutes: Long, ro: Boolean): String {
    val m = abs(minutes)
    val d = m / (60 * 24)
    val h = (m / 60) % 24
    val min = m % 60
    val dayU = if (ro) "z" else "d"
    return when {
        d > 0 -> "${d}$dayU ${h}h"
        h > 0 -> "${h}h ${min}m"
        else -> "${min}m"
    }
}

fun formatMs(ms: Long, ro: Boolean): String = formatDuration(ms / 60_000L, ro)

fun formatThousands(v: Int): String = String.format(Locale.US, "%,d", v)

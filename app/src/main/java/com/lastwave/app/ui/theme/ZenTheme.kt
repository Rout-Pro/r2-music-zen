package com.lastwave.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.lastwave.app.data.local.ZenStyle

/** R2 Music Zen (Sumi-e) palettes from Gyan's Gemini spec. */
data class ZenPalette(
    val background: Color,
    val ink: Color,
    val accent: Color,
    val isDark: Boolean,
    val label: String,
)

fun zenPalette(style: ZenStyle): ZenPalette = when (style) {
    ZenStyle.SUMI_PAPER -> ZenPalette(
        background = Color(0xFFF7F3EA), ink = Color(0xFF1A1A1C),
        accent = Color(0xFFC73E2A), isDark = false, label = "Sumi-e Paper",
    )
    ZenStyle.SUMI_NIGHT -> ZenPalette(
        background = Color(0xFF101013), ink = Color(0xFFECE9E2),
        accent = Color(0xFFE8573E), isDark = true, label = "Sumi-e Night",
    )
    ZenStyle.MATCHA_BAMBOO -> ZenPalette(
        background = Color(0xFFF1F4E9), ink = Color(0xFF16211A),
        accent = Color(0xFF5B7F3C), isDark = false, label = "Matcha Bamboo",
    )
}

val LocalZenStyle = staticCompositionLocalOf { ZenStyle.SUMI_PAPER }

/** Header action cycles Paper -> Night -> Matcha; persisted in ThemePreferences. */
val LocalCycleZenStyle = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * Opaque Zen colour scheme: content cards stay solid paper/ink; liquid glass
 * is reserved for floating chrome (dock, mini-player, pills, island).
 */
fun buildZenColorScheme(style: ZenStyle): ColorScheme {
    val p = zenPalette(style)
    val bg = p.background
    val ink = p.ink
    val accent = p.accent
    fun wash(fraction: Float) = lerp(bg, ink, fraction)
    val base = if (p.isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = if (p.isDark) Color(0xFF1A1A1C) else Color(0xFFF7F3EA),
        primaryContainer = lerp(bg, accent, 0.18f),
        onPrimaryContainer = ink,
        inversePrimary = lerp(accent, bg, 0.35f),
        secondary = wash(0.72f),
        onSecondary = bg,
        secondaryContainer = wash(0.10f),
        onSecondaryContainer = ink,
        tertiary = accent,
        onTertiary = if (p.isDark) Color(0xFF1A1A1C) else Color(0xFFF7F3EA),
        tertiaryContainer = lerp(bg, accent, 0.12f),
        onTertiaryContainer = ink,
        background = bg,
        onBackground = ink,
        surface = bg,
        onSurface = ink,
        surfaceVariant = wash(0.07f),
        onSurfaceVariant = wash(0.68f),
        surfaceTint = accent,
        inverseSurface = ink,
        inverseOnSurface = bg,
        error = Color(0xFFC73E2A),
        onError = Color(0xFFF7F3EA),
        errorContainer = lerp(bg, Color(0xFFC73E2A), 0.16f),
        onErrorContainer = ink,
        outline = wash(0.38f),
        outlineVariant = wash(0.16f),
        scrim = Color.Black,
        surfaceBright = wash(0.04f),
        surfaceContainerLowest = if (p.isDark) wash(0.02f) else lerp(bg, Color.White, 0.55f),
        surfaceContainerLow = wash(0.03f),
        surfaceContainer = wash(0.055f),
        surfaceContainerHigh = wash(0.085f),
        surfaceContainerHighest = wash(0.12f),
        surfaceDim = wash(0.05f),
    )
}

/**
 * Static ink-wash canvas: three soft radial ink blooms and one faint enso
 * ring. Drawn once per size/style — no infinite animation, no battery drain.
 */
@Composable
fun ZenInkBackground(style: ZenStyle, modifier: Modifier = Modifier) {
    val p = zenPalette(style)
    Box(modifier.fillMaxSize().background(p.background)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun bloom(center: Offset, radius: Float, color: Color) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color, color.copy(alpha = 0f)),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
            }
            bloom(Offset(w * 0.88f, h * 0.06f), w * 0.72f, p.ink.copy(alpha = if (p.isDark) 0.16f else 0.10f))
            bloom(Offset(w * 0.02f, h * 0.42f), w * 0.62f, p.accent.copy(alpha = 0.08f))
            bloom(Offset(w * 0.78f, h * 0.92f), w * 0.78f, p.ink.copy(alpha = if (p.isDark) 0.12f else 0.07f))
            // Enso ring, top-right, open gap like a brush stroke ending.
            val ringRadius = w * 0.30f
            val ringTopLeft = Offset(w * 0.62f, -ringRadius * 0.55f)
            drawArc(
                color = p.ink.copy(alpha = 0.13f),
                startAngle = -38f,
                sweepAngle = 292f,
                useCenter = false,
                topLeft = ringTopLeft,
                size = Size(ringRadius * 2f, ringRadius * 2f),
                style = Stroke(width = 15.dp.toPx(), cap = StrokeCap.Round),
            )
            drawArc(
                color = p.accent.copy(alpha = 0.20f),
                startAngle = 254f,
                sweepAngle = 34f,
                useCenter = false,
                topLeft = ringTopLeft,
                size = Size(ringRadius * 2f, ringRadius * 2f),
                style = Stroke(width = 15.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.lastwave.app.data.local.ZenStyle

/**
 * R2 Music Zen palettes — exact tokens from Gyan's HTML preview
 * (Flagship Zen / LastWave Liquid Glass). Content cards are opaque;
 * liquid glass is reserved for floating chrome (dock, mini-player,
 * pills, island, toast).
 */
data class ZenPalette(
    val background: Color,
    val card: Color,
    val cardSubtle: Color,
    val sheet: Color,
    val ink: Color,
    val secondary: Color,
    val kanji: Color,
    val divider: Color,
    /** Preview accent is the ink itself; burgundy is only a glow/like accent. */
    val accent: Color,
    val burgundy: Color,
    val cloud1: Color,
    val cloud2: Color,
    val cloud3: Color,
    val isDark: Boolean,
    val label: String,
    val glyph: String,
)

fun zenPalette(style: ZenStyle): ZenPalette = when (style) {
    ZenStyle.SUMI_PAPER -> ZenPalette(
        background = Color(0xFFF4F3EF), card = Color(0xFFFFFFFF),
        cardSubtle = Color(0xFFEAE9E4), sheet = Color(0xFFF8F7F4),
        ink = Color(0xFF151618), secondary = Color(0xFF686C73),
        kanji = Color(0xFF4A4E57), divider = Color(0x14151618),
        accent = Color(0xFF151618), burgundy = Color(0xFF8E2434),
        cloud1 = Color(0x243A404C), cloud2 = Color(0x1F282E3A), cloud3 = Color(0x211C202A),
        isDark = false, label = "Sumi-e Paper", glyph = "☀",
    )
    ZenStyle.OBSIDIAN_DARK -> ZenPalette(
        background = Color(0xFF0B0D12), card = Color(0xFF161922),
        cardSubtle = Color(0xFF202431), sheet = Color(0xFF13161E),
        ink = Color(0xFFF5F7FA), secondary = Color(0xFF8E96A6),
        kanji = Color(0xFFA6B0C2), divider = Color(0x14FFFFFF),
        accent = Color(0xFFF5F7FA), burgundy = Color(0xFFC73E54),
        cloud1 = Color(0x29627AB6), cloud2 = Color(0x217E5EA8), cloud3 = Color(0x2144889C),
        isDark = true, label = "Obsidian Dark", glyph = "☾",
    )
    ZenStyle.KYOTO_MIST -> ZenPalette(
        background = Color(0xFFE9EFEE), card = Color(0xFFFFFFFF),
        cardSubtle = Color(0xFFDCE6E4), sheet = Color(0xFFF1F6F5),
        ink = Color(0xFF152322), secondary = Color(0xFF596D6B),
        kanji = Color(0xFF395552), divider = Color(0x14152322),
        accent = Color(0xFF152322), burgundy = Color(0xFF8E2434),
        cloud1 = Color(0x2938646C), cloud2 = Color(0x21344A72), cloud3 = Color(0x24447668),
        isDark = false, label = "Kyoto Mist", glyph = "❖",
    )
    ZenStyle.SAKURA_PORCELAIN -> ZenPalette(
        background = Color(0xFFF7F2F2), card = Color(0xFFFFFFFF),
        cardSubtle = Color(0xFFEFE4E4), sheet = Color(0xFFFAF5F5),
        ink = Color(0xFF261B1D), secondary = Color(0xFF7A676A),
        kanji = Color(0xFF6B4D53), divider = Color(0x14261B1D),
        accent = Color(0xFF261B1D), burgundy = Color(0xFF9E2A44),
        cloud1 = Color(0x29B27480), cloud2 = Color(0x1F765660), cloud3 = Color(0x26C08E86),
        isDark = false, label = "Sakura Porcelain", glyph = "✿",
    )
}

val LocalZenStyle = staticCompositionLocalOf { ZenStyle.SUMI_PAPER }

/** Header glyph cycles Paper -> Obsidian -> Kyoto -> Sakura; persisted. */
val LocalCycleZenStyle = staticCompositionLocalOf<() -> Unit> { {} }

/** Settings sheet palette grid picks a theme directly; persisted. */
val LocalSetZenStyle = staticCompositionLocalOf<(ZenStyle) -> Unit> { {} }

/** Current palette for Zen screens. */
@Composable
fun zenColors(): ZenPalette = zenPalette(LocalZenStyle.current)

/**
 * Opaque Zen colour scheme mapped onto Material tokens so every existing
 * (retokened) sub-screen follows the preview: page bg, white cards,
 * ink primary, hairline dividers.
 */
fun buildZenColorScheme(style: ZenStyle): ColorScheme {
    val p = zenPalette(style)
    val bg = p.background
    val ink = p.ink
    val base = if (p.isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = ink,
        onPrimary = bg,
        primaryContainer = p.cardSubtle,
        onPrimaryContainer = ink,
        inversePrimary = p.secondary,
        secondary = p.secondary,
        onSecondary = bg,
        secondaryContainer = p.cardSubtle,
        onSecondaryContainer = ink,
        tertiary = p.burgundy,
        onTertiary = Color.White,
        tertiaryContainer = lerp(bg, p.burgundy, 0.14f),
        onTertiaryContainer = ink,
        background = bg,
        onBackground = ink,
        surface = p.card,
        onSurface = ink,
        surfaceVariant = p.cardSubtle,
        onSurfaceVariant = p.secondary,
        surfaceTint = ink,
        inverseSurface = ink,
        inverseOnSurface = bg,
        error = Color(0xFFC73E2A),
        onError = Color.White,
        errorContainer = lerp(bg, Color(0xFFC73E2A), 0.16f),
        onErrorContainer = ink,
        outline = p.secondary.copy(alpha = 0.55f),
        outlineVariant = p.divider,
        scrim = Color.Black,
        surfaceBright = p.card,
        surfaceContainerLowest = p.card,
        surfaceContainerLow = p.sheet,
        surfaceContainer = p.card,
        surfaceContainerHigh = p.cardSubtle,
        surfaceContainerHighest = p.cardSubtle,
        surfaceDim = p.cardSubtle,
    )
}

/**
 * Preview "ink clouds": three very soft radial blooms over the page
 * background. Static canvas — no animation, no battery drain, and never
 * a backdrop-capture layer (glass chrome samples it as content).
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
            // Preview cloud geometry scaled from the 393-wide design width.
            val s = w / 393f
            bloom(Offset(80f * s, 220f * s), 300f * s, p.cloud1)
            bloom(Offset(w - 70f * s, 450f * s), 270f * s, p.cloud2)
            bloom(Offset(110f * s, h - 90f * s), 310f * s, p.cloud3)
        }
    }
}

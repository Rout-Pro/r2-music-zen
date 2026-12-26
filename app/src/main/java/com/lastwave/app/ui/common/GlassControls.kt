package com.lastwave.app.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lastwave.app.ui.theme.LocalIsDarkTheme
import com.lastwave.app.ui.theme.headerLiquidGlass
import com.lastwave.app.ui.theme.isDeviceGlassCapable
import com.lastwave.app.ui.theme.liquidGlass
import kotlin.math.roundToInt

/**
 * Liquid-glass tab switch + card material for the Mixer / Equalizer / AutoEQ
 * surfaces. Same recipe family as the rest of the app (see LiquidGlass.kt,
 * untouched): when the player's artwork backdrop is available the track, the
 * sliding pill and cards sample it through the Kyant backdrop (blur +
 * saturation + lens + specular Highlight rim). Inside a glass sheet / over
 * window blur there is no sibling layer to sample, so the material degrades
 * to a translucent tint with a specular rim and top sheen over the blurred
 * window. Low-end / API < 31 devices keep the exact solid look.
 */

data class GlassTabItem(
    val label: String,
    val icon: ImageVector? = null,
)

/** Specular rim: bright at the top-left, fading around, like the nav lens. */
@Composable
private fun specularRimBrush(): Brush {
    val isDark = LocalIsDarkTheme.current
    val peak = if (isDark) 0.55f else 0.75f
    return Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = peak),
            Color.White.copy(alpha = peak * 0.35f),
            Color.White.copy(alpha = 0.06f),
            Color.White.copy(alpha = peak * 0.45f),
        ),
    )
}

/** Top sheen: light catching the top of the pane. */
@Composable
private fun sheenBrush(): Brush {
    val isDark = LocalIsDarkTheme.current
    return Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.14f else 0.28f),
            Color.White.copy(alpha = 0.02f),
            Color.Transparent,
        ),
    )
}

/**
 * Glass material for a card. [opaqueColor] is the colour the card had before
 * glass; it is the solid fallback and the translucent tint on the
 * window-blur path. [tint] optionally washes the backdrop glass (e.g. the
 * AutoEQ profile card keeps a hint of primaryContainer). Set
 * [backdropBlur] = false for repeated rows so a long list does not stack
 * blur passes; they stay translucent over the page glass instead.
 */
@Composable
fun Modifier.glassCard(
    shape: Shape,
    opaqueColor: Color,
    tint: Color? = null,
    backdropBlur: Boolean = true,
): Modifier {
    val backdrop = if (backdropBlur) safeSheetGlassBackdrop() else null
    val capable = isDeviceGlassCapable()
    return when {
        backdrop != null -> this
            .headerLiquidGlass(backdrop, shape)
            .then(
                if (tint != null) {
                    Modifier.clip(shape).background(tint.copy(alpha = 0.35f))
                } else {
                    Modifier
                },
            )
            .border(1.dp, specularRimBrush(), shape)
        capable -> this
            .clip(shape)
            .background(opaqueColor.copy(alpha = 0.55f))
            .background(sheenBrush())
            .border(1.dp, specularRimBrush(), shape)
        else -> this.clip(shape).background(opaqueColor)
    }
}

/**
 * Segmented liquid-glass tab switch: a glass track with one sliding glass
 * pill under the selected tab. The pill springs between tabs (near-critical
 * damping, like the nav lens settle), unselected tabs are transparent text.
 * [scrollable] keeps intrinsic tab widths and scrolls horizontally (Mixer
 * presets / motion effects); otherwise tabs share the width equally.
 * [selectedIndex] may be -1 for "none of these" — the pill hides.
 */
@Composable
fun GlassTabSwitch(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = false,
    accent: Color = MaterialTheme.colorScheme.primary,
    onAccent: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val backdrop = safeSheetGlassBackdrop()
    val capable = isDeviceGlassCapable()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val trackShape = RoundedCornerShape(50)
    val pillShape = RoundedCornerShape(50)
    val tabWidths = remember(items.size) {
        mutableStateListOf<Int>().apply { repeat(items.size) { add(0) } }
    }
    val measured = tabWidths.all { it > 0 }
    val pillOffsetPx = if (measured && selectedIndex in items.indices) {
        tabWidths.take(selectedIndex).sum().toFloat()
    } else {
        0f
    }
    val pillWidthPx = if (measured && selectedIndex in items.indices) {
        tabWidths[selectedIndex].toFloat()
    } else {
        0f
    }
    val settle = spring<Float>(dampingRatio = 0.85f, stiffness = 450f)
    val animatedOffset by animateFloatAsState(pillOffsetPx, settle, label = "glassTabOffset")
    val animatedWidth by animateFloatAsState(pillWidthPx, settle, label = "glassTabWidth")
    val animatedAlpha by animateFloatAsState(
        if (measured && selectedIndex in items.indices) 1f else 0f,
        label = "glassTabAlpha",
    )

    val scrollState = rememberScrollState()
    var viewportWidthPx by remember { mutableStateOf(0) }
    if (scrollable) {
        LaunchedEffect(selectedIndex, measured, viewportWidthPx) {
            if (measured && selectedIndex in items.indices && viewportWidthPx > 0) {
                val target = (pillOffsetPx + pillWidthPx / 2f - viewportWidthPx / 2f)
                    .roundToInt()
                    .coerceIn(0, scrollState.maxValue)
                scrollState.animateScrollTo(target)
            }
        }
    }

    val trackModifier = when {
        backdrop != null -> Modifier.liquidGlass(backdrop, trackShape, interactive = false)
        capable -> Modifier
            .clip(trackShape)
            .background(
                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f),
            )
            .background(sheenBrush())
            .border(1.dp, specularRimBrush(), trackShape)
        else -> Modifier
            .clip(trackShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { viewportWidthPx = it.width }
            .then(trackModifier),
    ) {
        val content: @Composable () -> Unit = {
            Box(Modifier.padding(4.dp)) {
                // Sliding glass pill, under the tab labels.
                if (animatedWidth > 0f) {
                    val pillModifier = when {
                        backdrop != null -> Modifier
                            .liquidGlass(backdrop, pillShape, interactive = false)
                            .clip(pillShape)
                            .background(accent.copy(alpha = 0.55f))
                            .background(sheenBrush())
                            .border(1.dp, specularRimBrush(), pillShape)
                        capable -> Modifier
                            .clip(pillShape)
                            .background(accent.copy(alpha = 0.72f))
                            .background(sheenBrush())
                            .border(1.dp, specularRimBrush(), pillShape)
                        else -> Modifier.clip(pillShape).background(accent)
                    }
                    Box(
                        Modifier
                            .graphicsLayer {
                                translationX = animatedOffset
                                alpha = animatedAlpha
                            }
                            .width(with(density) { animatedWidth.toDp() })
                            .height(40.dp)
                            .then(pillModifier),
                    )
                }
                Row(Modifier.height(40.dp)) {
                    items.forEachIndexed { index, item ->
                        val selected = index == selectedIndex
                        Box(
                            modifier = Modifier
                                .then(if (scrollable) Modifier else Modifier.weight(1f))
                                .fillMaxHeight()
                                .onSizeChanged { size ->
                                    if (index in tabWidths.indices &&
                                        tabWidths[index] != size.width
                                    ) {
                                        tabWidths[index] = size.width
                                    }
                                }
                                .clip(pillShape)
                                .semantics {
                                    role = Role.Tab
                                    this.selected = selected
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(index)
                                }
                                .padding(
                                    if (scrollable) {
                                        PaddingValues(horizontal = 16.dp)
                                    } else {
                                        PaddingValues(horizontal = 6.dp)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (item.icon != null) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint = if (selected) {
                                            onAccent
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        onAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (scrollable) {
            Box(Modifier.horizontalScroll(scrollState)) { content() }
        } else {
            content()
        }
    }
}

/**
 * Multi-highlight variant of [GlassTabSwitch] for rows where several pills
 * can be lit at once (e.g. Equalizer + Auto EQ both enabled in Audio
 * Controls): same glass track, each lit pill is its own glass capsule.
 */
@Composable
fun GlassPillRow(
    items: List<GlassTabItem>,
    selectedIndices: Set<Int>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    onAccent: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val backdrop = safeSheetGlassBackdrop()
    val capable = isDeviceGlassCapable()
    val haptic = LocalHapticFeedback.current
    val trackShape = RoundedCornerShape(50)
    val pillShape = RoundedCornerShape(50)
    val trackModifier = when {
        backdrop != null -> Modifier.liquidGlass(backdrop, trackShape, interactive = false)
        capable -> Modifier
            .clip(trackShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f))
            .background(sheenBrush())
            .border(1.dp, specularRimBrush(), trackShape)
        else -> Modifier.clip(trackShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
    }
    Box(modifier.fillMaxWidth().then(trackModifier)) {
        Row(Modifier.padding(4.dp).height(40.dp)) {
            items.forEachIndexed { index, item ->
                val selected = index in selectedIndices
                val pillModifier = when {
                    !selected -> Modifier
                    backdrop != null -> Modifier
                        .liquidGlass(backdrop, pillShape, interactive = false)
                        .clip(pillShape)
                        .background(accent.copy(alpha = 0.55f))
                        .background(sheenBrush())
                        .border(1.dp, specularRimBrush(), pillShape)
                    capable -> Modifier
                        .clip(pillShape)
                        .background(accent.copy(alpha = 0.72f))
                        .background(sheenBrush())
                        .border(1.dp, specularRimBrush(), pillShape)
                    else -> Modifier.clip(pillShape).background(accent)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(pillModifier)
                        .clip(pillShape)
                        .semantics {
                            role = Role.Tab
                            this.selected = selected
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(index)
                        }
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.icon != null) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = if (selected) onAccent
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) onAccent
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

package com.lastwave.app.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import com.lastwave.app.ui.theme.Backdrop
import com.lastwave.app.ui.theme.LocalLiquidGlass
import com.lastwave.app.ui.theme.LocalLiquidGlassBackdrop
import com.lastwave.app.ui.theme.headerLiquidGlass
import com.lastwave.app.ui.theme.isDeviceGlassCapable
import com.lastwave.app.ui.theme.isLiquidGlassBackdropSupported

/**
 * Liquid-glass material for modal bottom sheets (song menu, sleep timer,
 * Audio & Playback, Mixer, track details, ...).
 *
 * A ModalBottomSheet lives in its own dialog window, so there is no sibling
 * layer inside the sheet to capture. Two sanctioned paths, in order:
 *
 * 1. Backdrop glass — when the sheet is opened from the full player, the
 *    player's artwork backdrop is already provided through
 *    [LocalLiquidGlassBackdrop] (the same capture the volume slider's glass
 *    samples). The sheet redraws that capture through the header recipe
 *    (24dp blur, saturation 1.6, tint, sheen, 1dp specular rim, capped lens),
 *    which is the large-surface variant of the liquid-glass recipe; the pill
 *    recipe's lens scales with minDimension and would distort a full sheet.
 * 2. Window-blur glass — opened from lists, there is no backdrop capture, so
 *    the container goes translucent over the dialog window's blur-behind
 *    (see [EdgeToEdgeDialogWindow]), showing the blurred page/artwork behind.
 *
 * Low-end devices, API < 31, no hardware acceleration, or menu blur turned
 * off keep the exact opaque container colour the sheet had before.
 */

/** True while composing inside a glass sheet; inner tiles go translucent. */
val LocalSheetGlass = staticCompositionLocalOf { false }

/**
 * True while composing INSIDE the captured backdrop source layer itself
 * (the shell content box PlayerHost wraps in liquidGlassSource). Drawing
 * that same backdrop from inside its own capture is self-referential and
 * crashed the app on launch in v2.2.3 (home mood chips sampled the layer
 * they were part of). Controls inside the source must use the translucent
 * fallback; sheets live in a separate dialog window, so GlassSheetContent
 * resets this to false and sheet glass keeps sampling as before.
 */
val LocalInsideBackdropSource = staticCompositionLocalOf { false }

/** The player artwork backdrop, when liquid glass is on and supported. */
@Composable
fun sheetGlassBackdrop(): Backdrop? =
    if (LocalLiquidGlass.current && isLiquidGlassBackdropSupported()) {
        LocalLiquidGlassBackdrop.current
    } else {
        null
    }

/**
 * Backdrop for inline glass controls (tab switches, cards): null inside
 * the captured source layer, where sampling it would recurse. Callers
 * already fall back to the translucent tint material on null.
 */
@Composable
fun safeSheetGlassBackdrop(): Backdrop? =
    if (LocalInsideBackdropSource.current) null else sheetGlassBackdrop()

/** Whether the translucent window-blur path may run on this device. */
@Composable
fun sheetWindowBlurSupported(): Boolean = isDeviceGlassCapable()

/**
 * Sheet container colour for the chosen material: transparent when the
 * backdrop glass draws the surface itself, translucent over window blur,
 * otherwise the sheet's original opaque colour.
 */
fun sheetContainerColor(opaque: Color, backdrop: Backdrop?, windowBlur: Boolean): Color = when {
    backdrop != null -> Color.Transparent
    windowBlur -> opaque.copy(alpha = 0.78f)
    else -> opaque
}

/**
 * Wraps sheet content in the glass surface. The drag handle moves inside the
 * glass (same size and padding as before) so no transparent strip is left
 * above the sheet's top edge. Layout, items and order are untouched — only
 * the material behind them changes.
 */
@Composable
fun GlassSheetContent(
    shape: Shape,
    backdrop: Backdrop?,
    windowBlur: Boolean,
    dragHandle: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glassModifier = if (backdrop != null) {
        Modifier.fillMaxWidth().headerLiquidGlass(backdrop, shape)
    } else {
        Modifier.fillMaxWidth()
    }
    CompositionLocalProvider(
        LocalSheetGlass provides (backdrop != null || windowBlur),
        // A sheet is a separate dialog window, never inside the capture.
        LocalInsideBackdropSource provides false,
    ) {
        Column(glassModifier) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                dragHandle()
            }
            content()
        }
    }
}

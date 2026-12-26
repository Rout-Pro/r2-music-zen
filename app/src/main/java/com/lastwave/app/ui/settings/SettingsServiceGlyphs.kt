package com.lastwave.app.ui.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal object SettingsServiceGlyphs {
    val StudioClarity: ImageVector by lazy {
        ImageVector.Builder("StudioClarity", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(2f, 14f)
                lineTo(4.5f, 14f)
                lineTo(7f, 7f)
                lineTo(10.5f, 20f)
                lineTo(13.5f, 10f)
                lineTo(16f, 14f)
                lineTo(21f, 14f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(18f, 2f)
                lineTo(19.2f, 5.2f)
                lineTo(22.4f, 6.4f)
                lineTo(19.2f, 7.6f)
                lineTo(18f, 10.8f)
                lineTo(16.8f, 7.6f)
                lineTo(13.6f, 6.4f)
                lineTo(16.8f, 5.2f)
                close()
            }
        }.build()
    }

    // Source: https://github.com/simple-icons/simple-icons/blob/13.21.0/icons/youtube.svg
    val YouTube: ImageVector by lazy {
        ImageVector.Builder("YouTube", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                moveTo(23.498f, 6.186f)
                arcTo(3.016f, 3.016f, 0f, false, false, 21.376f, 4.05f)
                curveTo(19.505f, 3.545f, 12f, 3.545f, 12f, 3.545f)
                curveTo(12f, 3.545f, 4.495f, 3.545f, 2.623f, 4.05f)
                arcTo(3.017f, 3.017f, 0f, false, false, 0.502f, 6.186f)
                curveTo(0f, 8.07f, 0f, 12f, 0f, 12f)
                curveTo(0f, 12f, 0f, 15.93f, 0.502f, 17.814f)
                arcTo(3.016f, 3.016f, 0f, false, false, 2.624f, 19.95f)
                curveTo(4.495f, 20.455f, 12f, 20.455f, 12f, 20.455f)
                curveTo(12f, 20.455f, 19.505f, 20.455f, 21.377f, 19.95f)
                arcTo(3.015f, 3.015f, 0f, false, false, 23.499f, 17.814f)
                curveTo(24f, 15.93f, 24f, 12f, 24f, 12f)
                curveTo(24f, 12f, 24f, 8.07f, 23.498f, 6.186f)
                close()
                moveTo(9.545f, 15.568f)
                lineTo(9.545f, 8.432f)
                lineTo(15.818f, 12f)
                close()
            }
        }.build()
    }

    val ListenBrainz: ImageVector by lazy {
        ImageVector.Builder("ListenBrainz", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black.copy(alpha = 0.65f))) {
                moveTo(11.5f, 2f); lineTo(2.5f, 7.2f); lineTo(2.5f, 16.8f); lineTo(11.5f, 22f); close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12.5f, 2f); lineTo(21.5f, 7.2f); lineTo(21.5f, 16.8f); lineTo(12.5f, 22f); close()
            }
        }.build()
    }

    /** Rounded radio-wave scrobble mark (pulse wave with broadcast rings) matching Material Rounded icons. */
    val Scrobblers: ImageVector by lazy {
        ImageVector.Builder("Scrobblers", 24.dp, 24.dp, 24f, 24f).apply {
            // Smooth rounded activity wave matching LastWave scrobble tracking
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.3f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(2.8f, 13.5f)
                lineTo(6.2f, 13.5f)
                lineTo(8.6f, 6.2f)
                lineTo(12.2f, 18.0f)
                lineTo(15.6f, 9.2f)
                lineTo(17.8f, 13.5f)
                lineTo(21.2f, 13.5f)
            }
            // Subtle accent pulse dot at the peak of the activity wave
            path(fill = SolidColor(Color.Black.copy(alpha = 0.68f))) {
                moveTo(19.2f, 5.2f)
                arcTo(1.7f, 1.7f, 0f, true, false, 19.2f, 8.6f)
                arcTo(1.7f, 1.7f, 0f, true, false, 19.2f, 5.2f)
                close()
            }
        }.build()
    }

}

package com.lastwave.app.ui.player

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Persisted on/off for the audio visualizer. Plain SharedPreferences: this is
 * a single UI toggle, not worth a DataStore schema of its own.
 */
internal object R2VisualizerPrefs {
    private const val PREFS = "r2_music_prefs"
    private const val KEY_ENABLED = "visualizer_enabled"

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()
    private var loaded = false

    fun init(context: Context) {
        if (loaded) return
        loaded = true
        _enabled.value = runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false)
        }.getOrDefault(false)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        loaded = true
        _enabled.value = enabled
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_ENABLED, enabled).apply()
        }
    }

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
}

private const val BAR_COUNT = 28

/**
 * Audio-reactive bars driven by the platform [Visualizer] on the output mix
 * (session 0), so no playback internals need exposing. The caller must hold
 * RECORD_AUDIO and only compose this while the toggle is on; without the
 * permission, or on devices/outputs the visualizer cannot tap (for example
 * bit-perfect USB), the bars simply stay flat instead of crashing.
 */
@Composable
internal fun R2VisualizerBars(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    var levels by remember { mutableStateOf(FloatArray(BAR_COUNT)) }

    DisposableEffect(isPlaying) {
        if (!isPlaying) {
            levels = FloatArray(BAR_COUNT)
            return@DisposableEffect onDispose { }
        }
        var lastUpdateMs = 0L
        val visualizer = runCatching {
            Visualizer(0).apply {
                val range = Visualizer.getCaptureSizeRange()
                captureSize = 256.coerceIn(range[0], range[1])
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int,
                        ) = Unit

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int,
                        ) {
                            if (fft == null || fft.size < 4) return
                            // ~30 fps is plenty for bars and keeps recomposition cheap.
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastUpdateMs < 33L) return
                            lastUpdateMs = now
                            levels = fftLevels(fft, levels)
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true,
                )
                enabled = true
            }
        }.getOrNull()
        onDispose {
            runCatching {
                visualizer?.enabled = false
                visualizer?.release()
            }
        }
    }

    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val slot = size.width / BAR_COUNT
        val barWidth = (slot * 0.55f).coerceAtLeast(2f)
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        for (i in 0 until BAR_COUNT) {
            val level = levels.getOrElse(i) { 0f }.coerceIn(0f, 1f)
            // A small floor keeps the strip visible (and honest) when paused/flat.
            val barHeight = max(size.height * 0.06f, size.height * level)
            drawRoundRect(
                color = color.copy(alpha = 0.35f + 0.65f * level),
                topLeft = Offset(
                    x = slot * i + (slot - barWidth) / 2f,
                    y = (size.height - barHeight) / 2f,
                ),
                size = Size(barWidth, barHeight),
                cornerRadius = radius,
            )
        }
    }
}

/** Log-spaced FFT magnitude buckets, peak-held with a gentle decay. */
private fun fftLevels(fft: ByteArray, previous: FloatArray): FloatArray {
    val bins = fft.size / 2
    val out = FloatArray(BAR_COUNT)
    for (bar in 0 until BAR_COUNT) {
        // Skip the DC bin; spread the rest logarithmically so bass does not
        // swallow the whole strip.
        val start = 1 + ((bins - 1) * Math.pow(bar.toDouble() / BAR_COUNT, 2.0)).toInt()
        val end = 1 + ((bins - 1) * Math.pow((bar + 1).toDouble() / BAR_COUNT, 2.0)).toInt()
        var peak = 0f
        for (bin in start until max(end, start + 1).coerceAtMost(bins)) {
            val re = fft[bin * 2].toFloat()
            val im = fft[bin * 2 + 1].toFloat()
            peak = max(peak, sqrt(re * re + im * im))
        }
        val level = (ln(1f + peak) / ln(1f + 128f)).coerceIn(0f, 1f)
        out[bar] = max(level, previous.getOrElse(bar) { 0f } * 0.82f)
    }
    return out
}

package com.lastwave.app.ui.r2extra

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.lastwave.app.playback.MusicPlayer
import kotlin.math.PI
import kotlin.math.sin

/**
 * Concert mode: a full-screen animated colour stage that pulses with the
 * song. The pulse is driven by playback position (beat-ish, ~120 BPM feel)
 * plus a slow colour drift; controls sit on frosted glass pills that do not
 * sample any backdrop capture layer, so they can never recurse. Exit with
 * the close button or the system back gesture.
 */
@Composable
fun ConcertMode(musicPlayer: MusicPlayer, onExit: () -> Unit) {
    val state by musicPlayer.state.collectAsStateWithLifecycle()
    val progress by musicPlayer.progressState.collectAsStateWithLifecycle()
    val track = state.current
    val view = LocalView.current

    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    BackHandler { onExit() }

    val transition = rememberInfiniteTransition(label = "concert")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "drift",
    )

    // Beat-ish pulse from the song position: two pulses per second while
    // playing, calm when paused.
    val beatPhase = (progress.positionMs % 500L) / 500f
    val pulse = if (state.isPlaying) {
        (1f - beatPhase) * (1f - beatPhase)
    } else {
        0.15f
    }

    val palette = listOf(
        Color(0xFFFF2E63),
        Color(0xFF7C4DFF),
        Color(0xFF00B0FF),
        Color(0xFF00E5A0),
        Color(0xFFFFC400),
    )
    val shift = ((drift / (2 * PI)) * palette.size).toInt() % palette.size
    val colors = palette.drop(shift) + palette.take(shift)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(colors[0].copy(alpha = 0.55f), Color.Black),
                ),
            )
            // Moving colour orbs; radius breathes with the beat pulse.
            val orbs = listOf(
                Triple(0.22f, 0.26f, colors[0]),
                Triple(0.80f, 0.20f, colors[1]),
                Triple(0.65f, 0.62f, colors[2]),
                Triple(0.25f, 0.78f, colors[3]),
                Triple(0.50f, 0.45f, colors[4]),
            )
            orbs.forEachIndexed { index, (fx, fy, color) ->
                val wobbleX = sin(drift + index * 1.7f) * w * 0.06f
                val wobbleY = sin(drift * 0.8f + index * 2.3f) * h * 0.05f
                val radius = w * (0.34f + 0.10f * pulse) * (1f - index * 0.07f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            color.copy(alpha = 0.50f + 0.30f * pulse),
                            color.copy(alpha = 0f),
                        ),
                        center = Offset(w * fx + wobbleX, h * fy + wobbleY),
                        radius = radius,
                    ),
                    radius = radius,
                    center = Offset(w * fx + wobbleX, h * fy + wobbleY),
                )
            }
            // Equalizer bars along the bottom, heights from position + index.
            val bars = 28
            val barWidth = w / bars
            for (i in 0 until bars) {
                val wave = sin(progress.positionMs / 180.0 + i * 0.9).toFloat()
                val wave2 = sin(progress.positionMs / 90.0 + i * 1.7).toFloat()
                val level = if (state.isPlaying) {
                    (0.25f + 0.55f * pulse + 0.20f * wave * wave2).coerceIn(0.08f, 1f)
                } else {
                    0.10f
                }
                val barHeight = h * 0.16f * level
                drawRoundRect(
                    color = colors[i % colors.size].copy(alpha = 0.75f),
                    topLeft = Offset(i * barWidth + barWidth * 0.22f, h - barHeight),
                    size = androidx.compose.ui.geometry.Size(barWidth * 0.56f, barHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth * 0.28f),
                )
            }
        }

        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Concert mode",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable { onExit() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Exit concert mode", tint = Color.White)
                }
            }

            Spacer(Modifier.weight(1f))

            if (track?.artworkUrl != null) {
                AsyncImage(
                    model = track.artworkUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size((210 + 26 * pulse).dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(28.dp)),
                )
                Spacer(Modifier.height(22.dp))
            }

            Text(
                track?.title ?: "No song playing",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                track?.artist ?: "Play a song, then open concert mode",
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.weight(1f))

            // Frosted glass control pill (translucent tint + rim, no backdrop capture).
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(28.dp))
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                var scrubbing by remember { mutableStateOf<Float?>(null) }
                val duration = progress.durationMs.coerceAtLeast(1L)
                Slider(
                    value = scrubbing ?: (progress.positionMs.toFloat() / duration).coerceIn(0f, 1f),
                    onValueChange = { scrubbing = it },
                    onValueChangeFinished = {
                        scrubbing?.let { musicPlayer.seekTo((it * duration).toLong()) }
                        scrubbing = null
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.35f),
                    ),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { musicPlayer.previous() }, modifier = Modifier.size(52.dp)) {
                        Icon(
                            Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous song",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Box(
                        Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f))
                            .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                            .clickable {
                                if (state.isPlaying) musicPlayer.pause() else musicPlayer.resume()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                    IconButton(onClick = { musicPlayer.next() }, modifier = Modifier.size(52.dp)) {
                        Icon(
                            Icons.Rounded.SkipNext,
                            contentDescription = "Next song",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

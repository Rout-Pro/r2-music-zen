package com.lastwave.app.ui.zen

import android.content.Intent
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.lastwave.app.playback.MusicPlayer
import com.lastwave.app.playback.MusicPlayerState
import com.lastwave.app.playback.PlaybackProgressState
import com.lastwave.app.ui.player.AudioControlsSheet
import com.lastwave.app.ui.player.LyricsUiState
import com.lastwave.app.ui.player.QueuePanel
import com.lastwave.app.ui.theme.ZenInterFamily
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val PlayerBg = Color(0xFF0B0D12)
private val LikePink = Color(0xFFFF4D6D)

/**
 * Preview Now Playing overlay (always dark): burgundy ambient glow,
 * clear-glass controls, mode tabs Player | Synced Lyrics | Spatial 3D |
 * Ink Viz, huge artwork stage, seekbar, transport, like/share/queue/
 * mixer. Lyrics/spatial/visualizer wired to the real engine.
 */
@Composable
fun ZenFullPlayer(
    state: MusicPlayerState,
    progressState: StateFlow<PlaybackProgressState>,
    player: MusicPlayer,
    lyricsState: LyricsUiState,
    onCollapse: () -> Unit,
    onOpenArtist: (String) -> Unit,
    isLiked: Boolean,
    onToggleLiked: () -> Unit,
) {
    val track = state.current ?: return
    val progress by progressState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var mode by remember { mutableIntStateOf(0) }
    var showQueue by remember { mutableStateOf(false) }
    var showMixer by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableStateOf<Float?>(null) }

    val duration = progress.durationMs.takeIf { it > 0 } ?: state.durationMs
    val position = progress.positionMs
    val fraction = scrubFraction ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val qualityBadge = when {
        state.isLossless -> "Lossless${state.bitDepth?.let { " • $it-bit" } ?: ""}"
        state.bitrateKbps != null -> "Audio • ${state.bitrateKbps} kbps"
        state.audioCodec != null -> "Audio • ${state.audioCodec}"
        else -> "Audio"
    }

    Box(Modifier.fillMaxSize().background(PlayerBg)) {
        // Ambient burgundy/violet/teal blobs (preview), artwork-tinted scrim.
        Canvas(Modifier.fillMaxSize()) {
            fun blob(center: Offset, radius: Float, color: Color) {
                drawCircle(
                    brush = Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, radius),
                    radius = radius, center = center,
                )
            }
            blob(Offset(size.width * 0.12f, size.height * 0.10f), size.width * 0.62f, Color(0xFF8E2434).copy(alpha = 0.48f))
            blob(Offset(size.width * 0.92f, size.height * 0.34f), size.width * 0.58f, Color(0xFF4A2A6B).copy(alpha = 0.42f))
            blob(Offset(size.width * 0.30f, size.height * 0.96f), size.width * 0.62f, Color(0xFF1E4440).copy(alpha = 0.34f))
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.36f)))

        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 20.dp).padding(top = 10.dp, bottom = 22.dp),
        ) {
            // Top row: close / quality badge / like
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClearCircleButton(Icons.Rounded.KeyboardArrowDown, "Close player", 44) { onCollapse() }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.08f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        qualityBadge,
                        style = TextStyle(fontFamily = ZenInterFamily, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                    )
                }
                Spacer(Modifier.weight(1f))
                ClearCircleButton(
                    if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    "Like", 44,
                    tint = if (isLiked) LikePink else Color.White,
                ) { onToggleLiked() }
            }
            Spacer(Modifier.height(14.dp))

            ZenSegmented(
                options = listOf("Player", "Synced Lyrics", "Spatial 3D", "Ink Viz"),
                selectedIndex = mode,
                onSelect = { mode = it },
                modifier = Modifier.fillMaxWidth(),
                dark = true,
            )
            Spacer(Modifier.height(16.dp))

            // Stage
            Box(
                Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.48f))))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center,
            ) {
                when (mode) {
                    0 -> {
                        if (!track.artworkUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = track.artworkUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
                            KanjiVertical(
                                zenKanjiFor(track.title),
                                Modifier.align(Alignment.CenterEnd).padding(end = 16.dp),
                                fontSize = 20, color = Color.White.copy(alpha = 0.75f),
                            )
                        } else {
                            KanjiVertical(zenKanjiFor(track.title), fontSize = 48, color = Color.White.copy(alpha = 0.9f))
                        }
                    }
                    1 -> ZenLyricsStage(lyricsState, position) { player.seekTo(it) }
                    2 -> ZenSpatialStage(state.isPlaying)
                    else -> ZenInkVizStage(state.isPlaying)
                }
            }
            Spacer(Modifier.height(16.dp))

            Text(
                track.title,
                style = TextStyle(fontFamily = ZenInterFamily, fontSize = 21.sp, fontWeight = FontWeight.Bold),
                color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                track.artist,
                style = TextStyle(fontFamily = ZenInterFamily, fontSize = 12.sp),
                color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { onOpenArtist(track.artist) },
            )
            Spacer(Modifier.height(12.dp))

            Slider(
                value = fraction,
                onValueChange = { scrubFraction = it },
                onValueChangeFinished = {
                    scrubFraction?.let { f -> if (duration > 0) player.seekTo((f * duration).toLong()) }
                    scrubFraction = null
                },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color(0x47808692),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth()) {
                Text(
                    formatDurationMs(scrubFraction?.let { (it * duration).toLong() } ?: position),
                    style = TextStyle(fontFamily = ZenInterFamily, fontSize = 11.sp),
                    color = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    formatDurationMs(duration),
                    style = TextStyle(fontFamily = ZenInterFamily, fontSize = 11.sp),
                    color = Color.White.copy(alpha = 0.7f),
                )
            }
            Spacer(Modifier.height(14.dp))

            // Transport
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ClearCircleButton(Icons.Rounded.SkipPrevious, "Previous", 52) { player.previous() }
                Spacer(Modifier.size(16.dp))
                Box(
                    Modifier.size(68.dp).clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                        .clickable { player.togglePlayPause() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.isBuffering) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                    } else {
                        Icon(
                            if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = Color.White, modifier = Modifier.size(30.dp),
                        )
                    }
                }
                Spacer(Modifier.size(16.dp))
                ClearCircleButton(Icons.Rounded.SkipNext, "Next", 52) { player.next() }
            }
            Spacer(Modifier.height(16.dp))

            // Secondary row: shuffle / repeat / share / queue / mixer
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerAction(
                    Icons.Rounded.Shuffle, "Shuffle",
                    active = state.shuffleEnabled,
                ) { player.toggleShuffle() }
                PlayerAction(
                    Icons.Rounded.Repeat, "Repeat",
                    active = state.repeatMode != Player.REPEAT_MODE_OFF,
                ) { player.cycleRepeatMode() }
                PlayerAction(Icons.Rounded.Share, "Share", active = false) {
                    val text = "${track.title} — ${track.artist}" +
                        (track.videoId?.let { "\nhttps://music.youtube.com/watch?v=$it" } ?: "")
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            },
                            "Share song",
                        ),
                    )
                }
                PlayerAction(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", active = showQueue) {
                    showQueue = !showQueue
                }
                PlayerAction(Icons.Rounded.Tune, "Mixer", active = false) { showMixer = true }
            }

            if (showQueue) {
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp)),
                ) {
                    QueuePanel(state = state, player = player)
                }
            }
        }
    }

    if (showMixer) {
        AudioControlsSheet(
            player = player,
            state = state,
            onDismiss = { showMixer = false },
            onOpenEqualizer = { showMixer = false },
            onOpenAutoEq = { showMixer = false },
            onOpenFx = { showMixer = false },
        )
    }
}

@Composable
private fun ClearCircleButton(
    icon: ImageVector,
    description: String,
    sizeDp: Int,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(sizeDp.dp).clip(CircleShape)
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size((sizeDp * 0.42f).dp))
    }
}

@Composable
private fun PlayerAction(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .background(if (active) Color.White.copy(alpha = 0.20f) else Color.Transparent)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon, contentDescription = label,
                tint = if (active) Color.White else Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            label,
            style = TextStyle(fontFamily = ZenInterFamily, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
            color = Color.White.copy(alpha = if (active) 0.95f else 0.6f),
        )
    }
}

@Composable
private fun ZenLyricsStage(lyricsState: LyricsUiState, positionMs: Long, onSeekLine: (Long) -> Unit) {
    when (lyricsState) {
        is LyricsUiState.Success -> {
            val lines = lyricsState.lines
            if (lines.isEmpty()) {
                Text(
                    lyricsState.plainLyrics?.take(400) ?: "No lyrics for this track",
                    style = TextStyle(fontFamily = ZenInterFamily, fontSize = 13.sp),
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(20.dp),
                )
                return
            }
            val activeIndex = remember(lines, positionMs) {
                lines.indexOfLast { it.timeMs <= positionMs }.coerceAtLeast(0)
            }
            val listState = rememberLazyListState()
            LaunchedEffect(activeIndex) {
                runCatching { listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0)) }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 90.dp),
            ) {
                itemsIndexed(lines, key = { i, l -> "$i${l.timeMs}" }) { index, line ->
                    val dist = kotlin.math.abs(index - activeIndex)
                    Text(
                        line.text.ifBlank { "♪" },
                        style = TextStyle(
                            fontFamily = ZenInterFamily,
                            fontSize = if (index == activeIndex) 17.sp else 13.sp,
                            fontWeight = if (index == activeIndex) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                            .alpha(maxOf(0.28f, 0.72f - dist * 0.22f).let { if (index == activeIndex) 1f else it })
                            .blur(minOf(4.5f, dist * 1.8f).dp)
                            .clickable { onSeekLine(line.timeMs) }
                            .padding(horizontal = 12.dp),
                    )
                }
            }
        }
        LyricsUiState.Loading -> CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp))
        else -> Text(
            "No synced lyrics for this track",
            style = TextStyle(fontFamily = ZenInterFamily, fontSize = 13.sp),
            color = Color.White.copy(alpha = 0.75f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(20.dp),
        )
    }
}

/** Preview spatial pad: drag orb to pan; auto-orbits while playing (8D feel).
 * The real 3D/8D/16D engine lives in Mixer; this pad mirrors its state. */
@Composable
private fun ZenSpatialStage(isPlaying: Boolean) {
    var orbX by remember { mutableFloatStateOf(0.5f) }
    var orbY by remember { mutableFloatStateOf(0.5f) }
    var dragging by remember { mutableStateOf(false) }
    val transition = rememberInfiniteTransition(label = "orbit")
    val angle by transition.animateFloat(
        initialValue = 0f, targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "orbitAngle",
    )
    val shownX = if (isPlaying && !dragging) 0.5f + 0.34f * cos(angle) else orbX
    val shownY = if (isPlaying && !dragging) 0.5f + 0.34f * sin(angle) else orbY
    val density = LocalDensity.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(220.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0x1F808692), Color.Transparent)))
                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, _ ->
                        orbX = (change.position.x / size.width).coerceIn(0.12f, 0.88f)
                        orbY = (change.position.y / size.height).coerceIn(0.12f, 0.88f)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "3D / 8D",
                style = TextStyle(fontFamily = ZenInterFamily, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp),
                color = Color.White.copy(alpha = 0.6f),
            )
            Box(
                Modifier.offset {
                    IntOffset(
                        with(density) { ((shownX - 0.5f) * 220f).dp.roundToPx() },
                        with(density) { ((shownY - 0.5f) * 220f).dp.roundToPx() },
                    )
                }
                    .size(30.dp).clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color.White, Color(0xFFB4C0D4), Color(0xFF1A1E28)),
                        ),
                    ),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Drag orb to pan stereo · full 3D/8D/16D in Mixer",
            style = TextStyle(fontFamily = ZenInterFamily, fontSize = 10.5.sp),
            color = Color.White.copy(alpha = 0.75f),
        )
    }
}

/** Preview Ink Viz: concentric rings + sine wave, animated while playing. */
@Composable
private fun ZenInkVizStage(isPlaying: Boolean) {
    val transition = rememberInfiniteTransition(label = "viz")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing)),
        label = "vizPhase",
    )
    val energy by transition.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(780), RepeatMode.Reverse),
        label = "vizEnergy",
    )
    Canvas(Modifier.fillMaxSize().padding(12.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val e = if (isPlaying) energy else 0.25f
        listOf(30f to 0.26f, 54f to 0.20f, 78f to 0.14f).forEach { (r, alpha) ->
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = (r + 14f * e).dp.toPx() * 0.9f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
        val path = androidx.compose.ui.graphics.Path()
        val amp = 26.dp.toPx() * e
        var x = 0f
        while (x <= size.width) {
            val y = center.y + sin((x / size.width) * 4f * Math.PI.toFloat() + phase) * amp *
                sin((x / size.width) * Math.PI.toFloat())
            if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
            x += 6f
        }
        drawPath(path, color = Color.White.copy(alpha = 0.9f), style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
    }
}

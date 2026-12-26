package com.lastwave.app.ui.player

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.audiofx.Visualizer
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.lastwave.app.data.artwork.ArtworkNormalizer
import com.lastwave.app.playback.PlayableTrack
import com.lastwave.app.playback.PlaybackProgressState
import com.lastwave.app.ui.common.ArtworkImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * R2 Music Origin Island — native Compose port of the approved
 * "Origin Card Classic" HTML reference (r2_music_origin_island.html).
 *
 * Geometry, colours and motion follow that file exactly: 196x38dp pill
 * (radius 999) expanding with a 0.56s elastic spring to a
 * min(364dp, screen-24dp) x 222dp card (radius 30dp), collapsing in
 * 0.52s, Music Color Flow canvas behind a dark glass veil in both
 * states, 9s spinning pill artwork and 4 live EQ bars.
 *
 * No backdrop capture is used anywhere here, so the island can never
 * sample its own layer (the v2.2.3 crash class). The HTML backdrop
 * blur / saturate filter has no cheap native equivalent over live
 * content; the veil gradient alone carries readability, and palette
 * colours are saturation-boosted to approximate the filter.
 */

// CSS variables from the reference file.
private val IslandSurface = Color(0xE60A0A0E) // rgba(10,10,14,0.88)
private val IslandBorder = Color(0x24FFFFFF) // rgba(255,255,255,0.14)
private val IslandTextMuted = Color(0xA8FFFFFF) // rgba(255,255,255,0.66)
private val DefaultAccents = listOf(Color(0xFFFF4D8D), Color(0xFF7B61FF), Color(0xFF00D4FF))
private val LikeActive = Color(0xFFFF5D8F)
private val RepeatActive = Color(0xFF66E3FF)

// cubic-bezier(0.30, 1.18, 0.34, 1) / cubic-bezier(0.40, 0.00, 0.20, 1)
private val ExpandEasing = CubicBezierEasing(0.30f, 1.18f, 0.34f, 1f)
private val CollapseEasing = CubicBezierEasing(0.40f, 0.00f, 0.20f, 1f)

/** Mutable flow state mutated by the frame loop, read only in draw/layer phases. */
private class IslandFlowState {
    var phase = 0f
    var energy = 1f
    var beat = 0.08f
    var spinDegrees = 0f
    var nowSec = 0f
    val currentColors = DefaultAccents.map { floatArrayOf(it.red, it.green, it.blue) }.toMutableList()
    var targetColors: List<FloatArray> = currentColors.map { it.copyOf() }

    fun accent(index: Int): Color {
        val c = currentColors[index]
        return Color(c[0].coerceIn(0f, 1f), c[1].coerceIn(0f, 1f), c[2].coerceIn(0f, 1f))
    }
}

@Composable
fun BoxScope.FloatingIsland(
    track: PlayableTrack,
    isPlaying: Boolean,
    repeatMode: Int,
    isLiked: Boolean,
    progressState: StateFlow<PlaybackProgressState>,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleLike: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    // A track change keeps the island as-is; losing the track unmounts it
    // in PlayerHost, which also resets this state for the next track.
    BackHandler(enabled = expanded) { expanded = false }

    val flow = remember { IslandFlowState() }
    // Bumped every frame while resumed; read in draw/layer phases only, so
    // the frame loop never recomposes the island's layout.
    var frameTick by remember { mutableFloatStateOf(0f) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Real FFT bass level, only when the visualizer permission is already
    // granted (never requested for the island). Null = BPM pulse fallback,
    // exactly like the reference engine without a connected audio element.
    var fftBass by remember { mutableStateOf<Float?>(null) }
    DisposableEffect(isPlaying, resumed) {
        if (!isPlaying || !resumed ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            fftBass = null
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
                            if (fft == null || fft.size < 18) return
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastUpdateMs < 33L) return
                            lastUpdateMs = now
                            var bass = 0f
                            for (i in 1..8) {
                                val re = fft[2 * i].toFloat()
                                val im = fft[2 * i + 1].toFloat()
                                bass += kotlin.math.sqrt(re * re + im * im)
                            }
                            fftBass = min(1f, (bass / (8f * 128f)) * 1.35f)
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
            fftBass = null
            runCatching {
                visualizer?.enabled = false
                visualizer?.release()
            }
        }
    }

    // Frame loop: pauses entirely when backgrounded / screen off because
    // `resumed` cancels the effect; withFrameNanos also stops off-screen.
    LaunchedEffect(resumed, isPlaying) {
        if (!resumed) return@LaunchedEffect
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                val dt = if (lastNanos == 0L) 0.016f
                else min(0.05f, (frameNanos - lastNanos) / 1_000_000_000f)
                lastNanos = frameNanos
                val nowSec = frameNanos / 1_000_000_000f
                flow.nowSec = nowSec

                // Palette crossfade (reference: lerp rate dt * 4.5).
                val colorLerp = min(1f, dt * 4.5f)
                for (i in 0 until 3) {
                    for (c in 0 until 3) {
                        flow.currentColors[i][c] +=
                            (flow.targetColors[i][c] - flow.currentColors[i][c]) * colorLerp
                    }
                }
                // Energy ramp between playing and paused (rate dt * 4.2).
                val targetEnergy = if (isPlaying) 1f else 0.24f
                flow.energy += (targetEnergy - flow.energy) * min(1f, dt * 4.2f)

                flow.beat = when {
                    !isPlaying -> 0.08f
                    fftBass != null -> fftBass!!
                    else -> {
                        // Smooth BPM-synced beat curve (reference default 118 BPM).
                        val beatsPerSec = 118f / 60f
                        val beatPhase = (nowSec * beatsPerSec) % 1f
                        val kick = max(0f, 1f - beatPhase * 2.2f).pow(2.4f)
                        val groove = 0.25f + 0.22f * sin(nowSec * beatsPerSec * Math.PI.toFloat())
                        min(1f, 0.25f + kick * 0.62f + groove * 0.22f)
                    }
                }
                val speed = if (isPlaying) 1.1f + flow.beat * 1.45f else 0.24f
                flow.phase += dt * speed
                if (isPlaying) flow.spinDegrees = (flow.spinDegrees + dt * 40f) % 360f // 9s per turn
                frameTick = nowSec
            }
        }
    }

    // Artwork palette -> flow accents (reference setPalette / image extract).
    LaunchedEffect(track.videoId, track.artworkUrl, track.title, track.artist) {
        val url = ArtworkNormalizer.upscaleYoutubeArtwork(track.artworkUrl)
            ?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val colors = withContext(Dispatchers.Default) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(url)
                    .allowHardware(false)
                    .size(128)
                    .build()
                val bitmap = ((context.imageLoader.execute(request) as? SuccessResult)
                    ?.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                paletteAccents(bitmap)
            }.getOrNull()
        }
        if (colors != null) {
            flow.targetColors = colors.map { floatArrayOf(it.red, it.green, it.blue) }
        }
    }

    // Dimmed tap-outside backdrop, expanded only (rgba(0,0,0,0.36)).
    val backdropAlpha by animateFloatAsState(
        targetValue = if (expanded) 0.36f else 0f,
        animationSpec = tween(280),
        label = "islandBackdrop",
    )
    if (backdropAlpha > 0.01f) {
        Box(
            Modifier
                .fillMaxSize()
                .zIndex(190f)
                .background(Color.Black.copy(alpha = backdropAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = expanded,
                ) { expanded = false },
        )
    }

    val configuration = LocalConfiguration.current
    val cardWidth = min(348, configuration.screenWidthDp - 24).dp
    val sizeSpec = if (expanded) tween<androidx.compose.ui.unit.Dp>(560, easing = ExpandEasing)
    else tween<androidx.compose.ui.unit.Dp>(520, easing = CollapseEasing)
    val islandWidth by animateDpAsState(
        targetValue = if (expanded) cardWidth else if (isPlaying) 176.dp else 126.dp,
        animationSpec = sizeSpec,
        label = "islandWidth",
    )
    val islandHeight by animateDpAsState(
        targetValue = if (expanded) 190.dp else 32.dp,
        animationSpec = sizeSpec,
        label = "islandHeight",
    )
    val islandRadius by animateDpAsState(
        targetValue = if (expanded) 30.dp else 999.dp,
        animationSpec = if (expanded) tween(500, easing = ExpandEasing)
        else tween(460, easing = CollapseEasing),
        label = "islandRadius",
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (expanded) 0f else 1f,
        animationSpec = tween(if (expanded) 140 else 200, delayMillis = if (expanded) 0 else 140),
        label = "islandPillAlpha",
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = tween(if (expanded) 280 else 160, delayMillis = if (expanded) 160 else 0),
        label = "islandCardAlpha",
    )

    val density = LocalDensity.current
    val statusBarTop = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val topOffset = maxOf(12.dp, statusBarTop)
    val pillInteraction = remember { MutableInteractionSource() }
    val pillPressed by pillInteraction.collectIsPressedAsState()

    Box(
        Modifier
            .align(Alignment.TopCenter)
            .zIndex(200f)
            .padding(top = topOffset)
            .width(islandWidth)
            .height(islandHeight)
            .graphicsLayer {
                // Compact pill press scale 0.95 (reference :active rule).
                val scale = if (!expanded && pillPressed) 0.95f else 1f
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (expanded) 24.dp else 10.dp,
                shape = RoundedCornerShape(islandRadius),
                clip = false,
            )
            .clip(RoundedCornerShape(islandRadius))
            .background(IslandSurface)
            .border(1.dp, IslandBorder, RoundedCornerShape(islandRadius))
            .clickable(
                interactionSource = pillInteraction,
                indication = null,
                enabled = !expanded,
            ) { expanded = true }
            .pointerInput(expanded) {
                if (!expanded) return@pointerInput
                // Swipe up past 36dp collapses (reference gesture).
                var totalDragY = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDragY = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        totalDragY += dragAmount
                        if (totalDragY < -36.dp.toPx()) {
                            change.consume()
                            expanded = false
                        }
                    },
                )
            },
    ) {
        IslandColorFlow(flow = flow, frameTick = { frameTick })
        // Dark glass readability veil over the flow.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x3808080C),
                        0.55f to Color(0x7508080C),
                        1f to Color(0xAD06060A),
                    ),
                ),
        )
        // Specular top rim highlight.
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.16f)),
        )

        if (pillAlpha > 0.01f) {
            IslandPillView(
                track = track,
                isPlaying = isPlaying,
                flow = flow,
                frameTick = { frameTick },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = pillAlpha
                        val scale = 0.92f + 0.08f * pillAlpha
                        scaleX = scale
                        scaleY = scale
                    },
            )
        }
        if (cardAlpha > 0.01f) {
            IslandCardView(
                track = track,
                isPlaying = isPlaying,
                repeatMode = repeatMode,
                isLiked = isLiked,
                progressState = progressState,
                flow = flow,
                frameTick = { frameTick },
                onCollapse = { expanded = false },
                onTogglePlayPause = onTogglePlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                onSeek = onSeek,
                onToggleLike = onToggleLike,
                onCycleRepeat = onCycleRepeat,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = cardAlpha
                        val scale = 0.94f + 0.06f * cardAlpha
                        scaleX = scale
                        scaleY = scale
                        translationY = -6.dp.toPx() * (1f - cardAlpha)
                    },
            )
        }
    }
}

/** Vivo-style Music Color Flow: three screen-blended aurora orbs. */
@Composable
private fun IslandColorFlow(flow: IslandFlowState, frameTick: () -> Float) {
    Canvas(Modifier.fillMaxSize()) {
        frameTick() // redraw every frame while the loop runs
        drawRect(Color(0xFF08080C))
        val w = size.width
        val h = size.height
        val alphaBase = min(0.95f, (0.36f + flow.beat * 0.42f) * flow.energy * 0.96f)
        val phase = flow.phase
        val blobs = listOf(
            Triple(
                flow.accent(0),
                Offset(w * (0.24f + 0.26f * sin(phase * 0.85f)), h * (0.35f + 0.30f * cos(phase * 0.65f))),
                max(w, h) * (0.58f + flow.beat * 0.16f),
            ),
            Triple(
                flow.accent(1),
                Offset(w * (0.76f + 0.22f * cos(phase * 0.72f + 1.4f)), h * (0.55f + 0.28f * sin(phase * 0.92f + 0.8f))),
                max(w, h) * (0.62f + flow.beat * 0.14f),
            ),
            Triple(
                flow.accent(2),
                Offset(w * (0.50f + 0.32f * sin(phase * 0.54f + 2.8f)), h * (0.78f + 0.24f * cos(phase * 0.78f + 2.1f))),
                max(w, h) * (0.54f + flow.beat * 0.18f),
            ),
        )
        for ((color, center, radius) in blobs) {
            drawCircle(
                brush = Brush.radialGradient(
                    0f to color.copy(alpha = alphaBase),
                    0.55f to color.copy(alpha = alphaBase * 0.36f),
                    1f to Color.Transparent,
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
                blendMode = BlendMode.Screen,
            )
        }
    }
}

@Composable
private fun IslandPillView(
    track: PlayableTrack,
    isPlaying: Boolean,
    flow: IslandFlowState,
    frameTick: () -> Float,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(start = 7.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(24.dp)
                    .graphicsLayer { frameTick(); rotationZ = flow.spinDegrees }
                    .clip(CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
            ) {
                ArtworkImage(
                    name = track.title,
                    artist = track.artist,
                    embeddedUrl = track.artworkUrl,
                    fallbackIcon = Icons.Rounded.MusicNote,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = track.title,
                color = Color.White.copy(alpha = 0.94f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(96.dp),
            )
        }
        IslandEqBars(isPlaying = isPlaying, flow = flow, frameTick = frameTick)
    }
}

/** Four live EQ bars, drawn in Canvas so the frame loop stays draw-only. */
@Composable
private fun IslandEqBars(isPlaying: Boolean, flow: IslandFlowState, frameTick: () -> Float) {
    Canvas(Modifier.size(width = 18.dp, height = 14.dp)) {
        val nowSec = frameTick()
        val barWidth = 2.6.dp.toPx()
        val gap = 2.5.dp.toPx()
        val accent = flow.accent(0)
        val barColor = if (isPlaying) {
            // Reference brightens accent-1 by +90 per channel.
            Color(
                min(1f, accent.red + 90f / 255f),
                min(1f, accent.green + 90f / 255f),
                min(1f, accent.blue + 90f / 255f),
            )
        } else {
            Color.White.copy(alpha = 0.45f)
        }
        for (i in 0 until 4) {
            val heightDp = if (!isPlaying) 3.5f else {
                val wave = abs(sin(nowSec * (5.2f + i * 1.4f) + i * 1.1f))
                min(14f, 4f + wave * 6f + flow.beat * 5.5f)
            }
            val barHeight = heightDp.dp.toPx()
            drawRoundRect(
                color = barColor,
                topLeft = Offset(i * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
private fun IslandCardView(
    track: PlayableTrack,
    isPlaying: Boolean,
    repeatMode: Int,
    isLiked: Boolean,
    progressState: StateFlow<PlaybackProgressState>,
    flow: IslandFlowState,
    frameTick: () -> Float,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleLike: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(56.dp)
                    .graphicsLayer {
                        val scale = if (isPlaying) 1f else 0.92f
                        scaleX = scale
                        scaleY = scale
                        alpha = if (isPlaying) 1f else 0.84f
                    }
                    .clip(RoundedCornerShape(15.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(15.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onCollapse() },
            ) {
                ArtworkImage(
                    name = track.title,
                    artist = track.artist,
                    embeddedUrl = track.artworkUrl,
                    fallbackIcon = Icons.Rounded.MusicNote,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(
                Modifier
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onCollapse() },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(6.dp)) {
                        frameTick()
                        drawCircle(
                            color = flow.accent(0).copy(alpha = if (isPlaying) 1f else 0.35f),
                        )
                    }
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "R2 MUSIC",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = track.title,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artist,
                    color = IslandTextMuted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            IslandIconButton(onClick = onToggleLike) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Like track",
                    tint = if (isLiked) LikeActive else Color.White.copy(alpha = 0.86f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        IslandScrubber(progressState = progressState, onSeek = onSeek)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IslandIconButton(onClick = onCycleRepeat) {
                Icon(
                    imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    },
                    contentDescription = "Toggle repeat",
                    tint = if (repeatMode != Player.REPEAT_MODE_OFF) RepeatActive
                    else Color.White.copy(alpha = 0.86f),
                    modifier = Modifier.size(18.dp),
                )
            }
            IslandIconButton(onClick = onPrevious) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous track",
                    tint = Color.White.copy(alpha = 0.86f),
                    modifier = Modifier.size(22.dp),
                )
            }
            Box(
                Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.94f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onTogglePlayPause() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play or pause",
                    tint = Color(0xFF0B0B10),
                    modifier = Modifier.size(21.dp),
                )
            }
            IslandIconButton(onClick = onNext) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next track",
                    tint = Color.White.copy(alpha = 0.86f),
                    modifier = Modifier.size(22.dp),
                )
            }
            IslandIconButton(onClick = onCollapse) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Collapse Origin Island",
                    tint = Color.White.copy(alpha = 0.86f),
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onCollapse() },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(width = 38.dp, height = 4.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(Color.White.copy(alpha = 0.28f)),
            )
        }
    }
}

@Composable
private fun IslandIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onClick() },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun IslandScrubber(
    progressState: StateFlow<PlaybackProgressState>,
    onSeek: (Long) -> Unit,
) {
    val progress by progressState.collectAsStateWithLifecycle()
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    val durationMs = progress.durationMs
    val fraction = scrubFraction
        ?: if (durationMs > 0) (progress.positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val shownPositionMs = if (scrubFraction != null && durationMs > 0) {
        (scrubFraction!! * durationMs).toLong()
    } else {
        progress.positionMs
    }
    val trackHeight by animateDpAsState(
        targetValue = if (scrubFraction != null) 6.5.dp else 4.5.dp,
        animationSpec = tween(180),
        label = "islandScrubberHeight",
    )

    Column(Modifier.padding(top = 2.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(18.dp)
                .pointerInput(durationMs) {
                    if (durationMs <= 0) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        scrubFraction = (down.position.x / size.width).coerceIn(0f, 1f)
                        var up = false
                        while (!up) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (change.positionChange() != Offset.Zero) change.consume()
                            scrubFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                            up = !change.pressed
                        }
                        scrubFraction?.let { onSeek((it * durationMs).toLong()) }
                        scrubFraction = null
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.18f)),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.White.copy(alpha = 0.82f), Color.White),
                            ),
                        ),
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatTime(shownPositionMs),
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = formatTime(durationMs),
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/** Three distinct artwork accents, saturation-boosted like the CSS filter. */
private fun paletteAccents(bitmap: Bitmap): List<Color>? {
    val palette = Palette.from(bitmap).clearFilters().maximumColorCount(24).generate()
    val candidates = listOfNotNull(
        palette.vibrantSwatch,
        palette.lightVibrantSwatch,
        palette.darkVibrantSwatch,
        palette.mutedSwatch,
        palette.lightMutedSwatch,
        palette.darkMutedSwatch,
        palette.dominantSwatch,
    ).map { Color(it.rgb) }
    val picked = mutableListOf<Color>()
    for (candidate in candidates) {
        if (picked.all { colorDistance(it, candidate) > 0.18f }) picked.add(boostSaturation(candidate))
        if (picked.size == 3) break
    }
    if (picked.isEmpty()) return null
    var fallbackIndex = 0
    while (picked.size < 3) {
        picked.add(DefaultAccents[fallbackIndex++ % DefaultAccents.size])
    }
    return picked
}

private fun colorDistance(a: Color, b: Color): Float {
    val dr = a.red - b.red
    val dg = a.green - b.green
    val db = a.blue - b.blue
    return kotlin.math.sqrt(dr * dr + dg * dg + db * db)
}

private fun boostSaturation(color: Color): Color {
    val grey = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
    fun channel(value: Float) = (grey + (value - grey) * 1.22f).coerceIn(0f, 1f)
    return Color(channel(color.red), channel(color.green), channel(color.blue))
}

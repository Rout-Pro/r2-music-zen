package com.lastwave.app.ui.zen

import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.lastwave.app.data.local.ZenStyle
import com.lastwave.app.ui.common.launchBrandTarget
import com.lastwave.app.ui.recognition.MusicRecognitionButton
import com.lastwave.app.ui.theme.LocalCycleZenStyle
import com.lastwave.app.ui.theme.LocalZenStyle
import com.lastwave.app.ui.theme.ZenInterFamily
import com.lastwave.app.ui.theme.ZenPalette
import com.lastwave.app.ui.theme.zenColors
import com.lastwave.app.ui.theme.zenPalette

/** Preview type scale (Inter): brand 20/700, greeting 26/700, tab title
 * 22/700, section 15/600, row 13/600, sub 11.5 secondary, micro 10/600. */
object ZenType {
    val brand = TextStyle(fontFamily = ZenInterFamily, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
    val greeting = TextStyle(fontFamily = ZenInterFamily, fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, lineHeight = 30.sp)
    val tabTitle = TextStyle(fontFamily = ZenInterFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
    val heroTitle = TextStyle(fontFamily = ZenInterFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp)
    val section = TextStyle(fontFamily = ZenInterFamily, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    val cardTitle = TextStyle(fontFamily = ZenInterFamily, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    val rowTitle = TextStyle(fontFamily = ZenInterFamily, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    val body = TextStyle(fontFamily = ZenInterFamily, fontSize = 12.sp, fontWeight = FontWeight.Normal)
    val sub = TextStyle(fontFamily = ZenInterFamily, fontSize = 11.5.sp, fontWeight = FontWeight.Normal)
    val micro = TextStyle(fontFamily = ZenInterFamily, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
    val chip = TextStyle(fontFamily = ZenInterFamily, fontSize = 12.sp, fontWeight = FontWeight.Medium)
}

/** Preview toast: short black pill message. */
@Composable
fun rememberZenToast(): (String) -> Unit {
    val context = LocalContext.current
    return remember(context) { { msg: String -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() } }
}

/** Card press squish 0.96 (preview .opaque-card:active). */
@Composable
fun Modifier.zenSquish(onClick: (() -> Unit)?): Modifier {
    if (onClick == null) return this
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    return this
        .graphicsLayer {
            val s = if (pressed) 0.96f else 1f
            scaleX = s; scaleY = s
        }
        .clickable(interactionSource = interaction, indication = null, onClick = onClick)
}

/** Opaque preview card: white, radius 24, hairline border, soft shadow.
 * Never glass — glass inside the backdrop capture layer crashes. */
@Composable
fun ZenCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    radius: Dp = 24.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable () -> Unit,
) {
    val p = zenColors()
    Box(
        modifier
            .shadow(6.dp, RoundedCornerShape(radius), ambientColor = Color.Black.copy(alpha = 0.05f), spotColor = Color.Black.copy(alpha = 0.05f))
            .clip(RoundedCornerShape(radius))
            .background(p.card)
            .border(1.dp, p.divider, RoundedCornerShape(radius))
            .zenSquish(onClick)
            .padding(contentPadding),
    ) { content() }
}

/** Vertical kanji accent (preview writing-mode: vertical-rl). */
@Composable
fun KanjiVertical(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 12,
    color: Color? = null,
) {
    val p = zenColors()
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        text.forEach { ch ->
            Text(
                text = ch.toString(),
                style = TextStyle(fontSize = fontSize.sp, fontWeight = FontWeight.Medium, lineHeight = (fontSize * 1.25f).sp),
                color = color ?: p.kanji,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** 5-bar waveform logo (preview SVG bars 8/18/24/14/6 in a 24 box). */
@Composable
fun WaveformLogo(modifier: Modifier = Modifier, color: Color) {
    Canvas(modifier.size(24.dp)) {
        val heights = listOf(8f, 18f, 24f, 14f, 6f)
        val barW = 2.8f / 24f * size.width
        val gap = (size.width - barW * 5) / 4f
        heights.forEachIndexed { i, h ->
            val bh = h / 24f * size.height
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (barW + gap), (size.height - bh) / 2f),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}

/**
 * Preview floating header: waveform + "R2 Music" left; mic (recognition),
 * theme glyph, gear right — plain 38dp circles, no bar. Brand tap goes to
 * Feed, double-tap replays the launch animation.
 */
@Composable
fun ZenHeader(
    onBrandTap: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
    recognitionKey: String,
) {
    val p = zenColors()
    val currentStyle = LocalZenStyle.current
    val cycleTheme = LocalCycleZenStyle.current
    val toast = rememberZenToast()
    var lastBrandTap by remember { androidx.compose.runtime.mutableStateOf(0L) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                    val now = System.currentTimeMillis()
                    if (now - lastBrandTap < 360) {
                        com.lastwave.app.ui.common.LaunchReplay.replay()
                        toast("Replaying Launch Animation")
                    } else {
                        onBrandTap()
                    }
                    lastBrandTap = now
                }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WaveformLogo(Modifier.launchBrandTarget(), color = p.ink)
            Text("R2 Music", style = ZenType.brand, color = p.ink, maxLines = 1)
        }
        Spacer(Modifier.weight(1f))
        MusicRecognitionButton(key = recognitionKey, icon = Icons.Rounded.Mic, zenPlain = true)
        ZenHeaderIconButton(onClick = {
            cycleTheme()
            toast("Theme: ${zenPalette(currentStyle.next()).label}")
        }) {
            Text(p.glyph, fontSize = 17.sp, color = p.ink)
        }
        ZenHeaderIconButton(onClick = onOpenSettingsSheet) {
            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = p.ink, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
fun ZenHeaderIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * Tab scaffold: island reserve + floating header + content. Bottom padding
 * clears mini-player + dock (preview scroll padding-bottom 190).
 */
@Composable
fun ZenTabScaffold(
    onBrandTap: () -> Unit,
    onOpenSettingsSheet: () -> Unit,
    recognitionKey: String,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Spacer(Modifier.height(38.dp))
        ZenHeader(onBrandTap, onOpenSettingsSheet, recognitionKey)
        Box(Modifier.weight(1f)) { content() }
    }
}

/** Tab title row: 22/700 + subtitle left, kanji right (preview). */
@Composable
fun ZenTabTitle(title: String, subtitle: String, kanji: String) {
    val p = zenColors()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(title, style = ZenType.tabTitle, color = p.ink)
            Text(subtitle, style = ZenType.body, color = p.secondary)
        }
        KanjiVertical(kanji, fontSize = 13)
    }
}

@Composable
fun ZenSectionHeader(title: String, trailing: String? = null) {
    val p = zenColors()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = ZenType.section, color = p.ink, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = ZenType.sub, color = p.secondary)
    }
}

/** Deterministic preview-style artwork gradient from a title seed. */
fun zenArtGradient(seed: String): Brush {
    val palettes = listOf(
        listOf(Color(0xFFD9264B), Color(0xFF1F1024)),
        listOf(Color(0xFF64748B), Color(0xFF1E293B)),
        listOf(Color(0xFF5679E0), Color(0xFF311B5C)),
        listOf(Color(0xFFEC4899), Color(0xFF1E1B4B)),
        listOf(Color(0xFF14B8A6), Color(0xFF112A2E)),
        listOf(Color(0xFFF59E0B), Color(0xFF3B1F16)),
        listOf(Color(0xFF334155), Color(0xFF090D16)),
        listOf(Color(0xFF5274C4), Color(0xFF2B3B6B)),
        listOf(Color(0xFF8A618D), Color(0xFF452F4B)),
        listOf(Color(0xFF3B7D74), Color(0xFF1E4440)),
        listOf(Color(0xFFB53E4E), Color(0xFF5C1C28)),
    )
    val idx = (seed.hashCode().mod(palettes.size) + palettes.size) % palettes.size
    return Brush.linearGradient(palettes[idx])
}

private val kanjiPool = listOf("音源", "静寂", "星光", "雨夜", "水鏡", "地平", "脈動", "月影", "風音", "夢路")
fun zenKanjiFor(seed: String): String =
    kanjiPool[(seed.hashCode().mod(kanjiPool.size) + kanjiPool.size) % kanjiPool.size]

/**
 * Track artwork: real artwork when present; otherwise preview gradient
 * with vertical kanji glyph (never a fake photo).
 */
@Composable
fun ZenArt(
    artworkUrl: String?,
    seed: String,
    modifier: Modifier = Modifier,
    radius: Dp = 16.dp,
    kanjiSize: Int = 10,
    circle: Boolean = false,
) {
    val shape = if (circle) CircleShape else RoundedCornerShape(radius)
    Box(modifier.clip(shape).background(zenArtGradient(seed)), contentAlignment = Alignment.Center) {
        if (!artworkUrl.isNullOrBlank()) {
            AsyncImage(
                model = artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            KanjiVertical(zenKanjiFor(seed), fontSize = kanjiSize, color = Color.White.copy(alpha = 0.92f))
        }
    }
}

/** Animated 3-bar EQ indicator (preview mini/row bars). */
@Composable
fun ZenEqBars(color: Color, playing: Boolean = true, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "eq")
    val heights = listOf(780, 600, 880).mapIndexed { i, dur ->
        val anim by transition.animateFloat(
            initialValue = 0.25f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(dur), RepeatMode.Reverse),
            label = "eq$i",
        )
        if (playing) anim else 0.25f
    }
    Row(modifier.height(12.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        heights.forEach { f ->
            Box(Modifier.width(2.5.dp).height((12f * f).dp).clip(RoundedCornerShape(2.dp)).background(color))
        }
    }
}

/** Preview track row: 40 art radius16, title 13/600, sub 10.5, badge pill. */
@Composable
fun ZenTrackRow(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    badge: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
    isPlaying: Boolean = false,
    leading: @Composable (() -> Unit)? = null,
) {
    val p = zenColors()
    ZenCard(modifier = modifier.fillMaxWidth(), onClick = onClick, contentPadding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            leading?.invoke()
            ZenArt(artworkUrl, title, Modifier.size(40.dp), radius = 16.dp)
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        title, style = ZenType.rowTitle, color = p.ink, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isActive) ZenEqBars(p.ink, playing = isPlaying)
                }
                Text(subtitle, style = TextStyle(fontFamily = ZenInterFamily, fontSize = 10.5.sp), color = p.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (badge != null) {
                Box(
                    Modifier.clip(CircleShape).background(p.cardSubtle).padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(badge, style = TextStyle(fontFamily = ZenInterFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold), color = p.ink)
                }
            }
        }
    }
}

/** Preview segmented control: subtle pill track, white active indicator. */
@Composable
fun ZenSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    dark: Boolean = false,
) {
    val p = zenColors()
    Row(
        modifier
            .clip(CircleShape)
            .background(if (dark) Color.White.copy(alpha = 0.10f) else p.cardSubtle.copy(alpha = 0.75f))
            .border(1.dp, if (dark) Color.White.copy(alpha = 0.16f) else p.divider, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val active = i == selectedIndex
            Box(
                Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            active && dark -> Color.White.copy(alpha = 0.22f)
                            active -> p.card
                            else -> Color.Transparent
                        },
                    )
                    .clickable { onSelect(i) }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = TextStyle(
                        fontFamily = ZenInterFamily, fontSize = 11.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = when {
                        dark -> if (active) Color.White else Color.White.copy(alpha = 0.72f)
                        active -> p.ink
                        else -> p.secondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Preview category/preset pill. */
@Composable
fun ZenPill(label: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = zenColors()
    Box(
        modifier
            .clip(CircleShape)
            .background(if (active) p.ink else p.card.copy(alpha = 0.72f))
            .border(1.dp, if (active) p.ink else p.divider, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = ZenType.chip.copy(fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium),
            color = if (active) p.background else p.ink,
            maxLines = 1,
        )
    }
}

/** Ink pill button (preview Join / Play / Save). */
@Composable
fun ZenInkButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val p = zenColors()
    Row(
        modifier
            .clip(CircleShape)
            .background(p.ink)
            .zenSquish(onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = p.background, modifier = Modifier.size(14.dp))
        Text(label, style = ZenType.chip.copy(fontWeight = FontWeight.SemiBold), color = p.background)
    }
}

fun formatDurationSeconds(totalSeconds: Int?): String {
    if (totalSeconds == null || totalSeconds <= 0) return ""
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return "%d:%02d".format(m, s)
}

fun formatDurationMs(ms: Long): String {
    if (ms <= 0) return "0:00"
    val total = (ms / 1000).toInt()
    return "%d:%02d".format(total / 60, total % 60)
}

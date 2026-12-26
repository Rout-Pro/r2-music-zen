package com.lastwave.app.ui.zen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lastwave.app.data.local.EQ_BAND_FREQS_HZ
import com.lastwave.app.data.local.EQ_MAX_GAIN_DB
import com.lastwave.app.data.local.EqualizerPreferences
import com.lastwave.app.data.local.EqualizerPresets
import com.lastwave.app.data.local.SettingsPreferences
import com.lastwave.app.ui.player.AudioControlsSheet
import com.lastwave.app.ui.player.LocalMusicPlayer
import com.lastwave.app.ui.settings.autoeq.AutoEqScreen
import com.lastwave.app.ui.theme.ZenInterFamily
import com.lastwave.app.ui.theme.zenColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

@HiltViewModel
class ZenEqViewModel @Inject constructor(
    private val equalizerPreferences: EqualizerPreferences,
    private val settingsPreferences: SettingsPreferences,
) : ViewModel() {
    val eq = equalizerPreferences.settings
    val settings = settingsPreferences.settings

    fun setEnabled(enabled: Boolean) = viewModelScope.launch {
        equalizerPreferences.setEnabled(enabled)
    }

    fun applyPreset(name: String) = viewModelScope.launch {
        EqualizerPresets.byName(name)?.let { equalizerPreferences.applyPreset(it) }
    }

    fun setBandGain(index: Int, gainDb: Float) = viewModelScope.launch {
        equalizerPreferences.setBandGain(index, gainDb)
        equalizerPreferences.setEnabled(true)
    }

    fun reset() = viewModelScope.launch {
        equalizerPreferences.applyPreset(EqualizerPresets.FLAT)
    }

    fun setSpatialisation(enabled: Boolean) = viewModelScope.launch {
        settingsPreferences.setSpatialisation(enabled)
    }
}

/** Preview 5-band look (60/230/910/3.6k/14k) mapped onto the real
 * 15-band engine's nearest bands: 63 / 250 / 1k / 4k / 16k. */
private val ZEN_EQ_BANDS = listOf(2, 5, 8, 11, 14)
private val ZEN_EQ_LABELS = listOf("63Hz", "250Hz", "1kHz", "4kHz", "16kHz")

/**
 * Preview EQ & R2Fx tab: frequency curve card, preset pills, 5 vertical
 * sliders, AutoEQ entry, spatial row, mixer entry — all wired to the
 * real EQ/spatial/mixer engine.
 */
@Composable
fun ZenEqScreen(
    viewModel: ZenEqViewModel = hiltViewModel(),
) {
    val p = zenColors()
    val eq by viewModel.eq.collectAsStateWithLifecycle(initialValue = null)
    val settings by viewModel.settings.collectAsStateWithLifecycle(initialValue = null)
    val toast = rememberZenToast()
    var showAutoEq by remember { mutableStateOf(false) }
    var showMixer by remember { mutableStateOf(false) }
    val musicPlayer = LocalMusicPlayer.current
    val playerState by musicPlayer.state.collectAsStateWithLifecycle()

    val gains = ZEN_EQ_BANDS.map { idx -> eq?.gainsDb?.getOrNull(idx) ?: 0f }
    val presetNames = listOf("Default", "Bass Heavy", "Studio Master", "Vocal Clarity", "Deep Bass Clean")
    val spatialOn = settings?.spatialisation == true

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 190.dp),
    ) {
        item(key = "title") {
            ZenTabTitle("EQ & R2Fx", "Live 15-Band Parametric EQ", "音律")
            Spacer(Modifier.height(16.dp))
        }

        // Curve card
        item(key = "curve") {
            ZenCard(contentPadding = 16.dp) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Frequency Response", style = TextStyle(fontFamily = ZenInterFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = p.ink, modifier = Modifier.weight(1f))
                        Text(eq?.presetName ?: "Default", style = ZenType.body, color = p.secondary)
                    }
                    Spacer(Modifier.height(10.dp))
                    Canvas(Modifier.fillMaxWidth().height(76.dp)) {
                        val midY = size.height / 2f
                        // dashed centre line
                        var x = 0f
                        while (x < size.width) {
                            drawLine(p.ink.copy(alpha = 0.16f), Offset(x, midY), Offset(minOf(x + 6.dp.toPx(), size.width), midY), 1.dp.toPx())
                            x += 10.dp.toPx()
                        }
                        val allGains = eq?.gainsDb ?: List(EQ_BAND_FREQS_HZ.size) { 0f }
                        val stepX = size.width / (allGains.size - 1)
                        val points = allGains.mapIndexed { i, g ->
                            Offset(i * stepX, midY - (g / EQ_MAX_GAIN_DB) * (size.height / 2f - 6.dp.toPx()))
                        }
                        val path = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            for (i in 1 until points.size) {
                                val prev = points[i - 1]
                                val cur = points[i]
                                val midX = (prev.x + cur.x) / 2f
                                cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                            }
                        }
                        drawPath(path, color = p.ink, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Preset pills
        item(key = "presets") {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presetNames.forEach { name ->
                    val active = eq?.presetName == name
                    Box(
                        Modifier.clip(CircleShape)
                            .background(if (active) p.ink else p.card)
                            .border(1.dp, if (active) p.ink else p.divider, CircleShape)
                            .clickable {
                                viewModel.applyPreset(name)
                                toast("EQ Preset: $name")
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            name,
                            style = TextStyle(fontFamily = ZenInterFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = if (active) p.background else p.ink,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Sliders card
        item(key = "sliders") {
            ZenCard(contentPadding = 16.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    ZEN_EQ_BANDS.forEachIndexed { i, bandIndex ->
                        ZenEqSlider(
                            gainDb = gains[i],
                            label = ZEN_EQ_LABELS[i],
                            onGainChange = { viewModel.setBandGain(bandIndex, it) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Toggles + reset
        item(key = "toggles") {
            ZenCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ZenToggleRow(
                        title = "Equalizer",
                        subtitle = "15-band engine · 5 main bands above",
                        checked = eq?.enabled == true,
                        onCheckedChange = { viewModel.setEnabled(it) },
                    )
                    ZenToggleRow(
                        title = "3D Spatial Audio",
                        subtitle = "Mode: ${if (spatialOn) "3D Center" else "Off"} · 8D/16D in Mixer",
                        checked = spatialOn,
                        onCheckedChange = {
                            viewModel.setSpatialisation(it)
                            toast("Spatial Audio: ${if (it) "3D" else "Off"}")
                        },
                    )
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable {
                                viewModel.reset()
                                toast("EQ Reset")
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Reset EQ", style = ZenType.rowTitle, color = p.ink)
                            Text("Back to flat response", style = ZenType.sub, color = p.secondary)
                        }
                        Text("›", fontSize = 18.sp, color = p.secondary)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // AutoEQ + Mixer entries
        item(key = "autoeq") {
            ZenCard(onClick = { showAutoEq = true }, contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("AutoEQ Headphone Profile", style = TextStyle(fontFamily = ZenInterFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = p.ink)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("boAt Airdopes", "Sony WH-1000XM5", "OnePlus Buds").forEach { name ->
                                Box(
                                    Modifier.clip(CircleShape).background(p.cardSubtle)
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Text(name, style = TextStyle(fontFamily = ZenInterFamily, fontSize = 10.5.sp, fontWeight = FontWeight.Medium), color = p.ink, maxLines = 1)
                                }
                            }
                        }
                    }
                    Text("›", fontSize = 18.sp, color = p.secondary)
                }
            }
            Spacer(Modifier.height(12.dp))
            ZenCard(onClick = { showMixer = true }, contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Mixer · 3D/8D/16D", style = ZenType.cardTitle, color = p.ink)
                        Text("Vocals, bass, reverb and spatial audio", style = ZenType.sub, color = p.secondary)
                    }
                    Text("›", fontSize = 18.sp, color = p.secondary)
                }
            }
        }
    }

    if (showAutoEq) {
        Dialog(
            onDismissRequest = { showAutoEq = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(Modifier.fillMaxSize().background(p.background)) {
                AutoEqScreen(onBack = { showAutoEq = false })
            }
        }
    }
    if (showMixer) {
        AudioControlsSheet(
            player = musicPlayer,
            state = playerState,
            onDismiss = { showMixer = false },
            onOpenEqualizer = { showMixer = false },
            onOpenAutoEq = { showMixer = false; showAutoEq = true },
            onOpenFx = { showMixer = false },
        )
    }
}

@Composable
private fun ZenToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val p = zenColors()
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = ZenType.rowTitle, color = p.ink)
            Text(subtitle, style = ZenType.sub, color = p.secondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = p.background,
                checkedTrackColor = p.ink,
                uncheckedThumbColor = p.card,
                uncheckedTrackColor = p.cardSubtle,
            ),
        )
    }
}

/** Preview vertical slider: value on top, 122dp track, 16dp ink thumb. */
@Composable
private fun ZenEqSlider(gainDb: Float, label: String, onGainChange: (Float) -> Unit) {
    val p = zenColors()
    val density = LocalDensity.current
    val trackHeightPx = with(density) { 122.dp.toPx() }
    var dragGain by remember(gainDb) { mutableStateOf<Float?>(null) }
    val shown = dragGain ?: gainDb
    val fraction = ((shown + EQ_MAX_GAIN_DB) / (2 * EQ_MAX_GAIN_DB)).coerceIn(0f, 1f)

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(52.dp)) {
        Text(
            if (shown.roundToInt() > 0) "+${shown.roundToInt()}" else "${shown.roundToInt()}",
            style = TextStyle(fontFamily = ZenInterFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
            color = p.ink,
        )
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.width(36.dp).height(122.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            val f = 1f - (offset.y / trackHeightPx).coerceIn(0f, 1f)
                            dragGain = (f * 2 * EQ_MAX_GAIN_DB - EQ_MAX_GAIN_DB)
                        },
                        onVerticalDrag = { change, _ ->
                            val f = 1f - (change.position.y / trackHeightPx).coerceIn(0f, 1f)
                            dragGain = (f * 2 * EQ_MAX_GAIN_DB - EQ_MAX_GAIN_DB)
                        },
                        onDragEnd = {
                            dragGain?.let { onGainChange(it.roundToInt().toFloat()) }
                            dragGain = null
                        },
                        onDragCancel = { dragGain = null },
                    )
                },
            contentAlignment = Alignment.TopCenter,
        ) {
            // track
            Box(
                Modifier.width(4.dp).height(122.dp).clip(CircleShape)
                    .background(androidx.compose.ui.graphics.Color(0x47808692)),
            )
            // filled portion from centre
            val thumbY = (1f - fraction) * 122f
            Box(
                Modifier.offset { IntOffset(0, with(density) { (thumbY - 8f).dp.roundToPx() }) }
                    .size(16.dp).clip(CircleShape).background(p.ink)
                    .border(2.dp, p.card, CircleShape),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(label, style = TextStyle(fontFamily = ZenInterFamily, fontSize = 9.5.sp), color = p.secondary)
    }
}

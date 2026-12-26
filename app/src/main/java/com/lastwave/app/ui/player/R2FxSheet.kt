@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package com.lastwave.app.ui.player

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lastwave.app.playback.R2FxSettings
import com.lastwave.app.playback.R2MotionEffect
import com.lastwave.app.playback.R2SpatialMode
import kotlin.math.roundToInt

/** Light-blue accent from the approved R2 Music preview. */
private val R2Accent = Color(0xFFA8C7FA)
private val R2OnAccent = Color(0xFF0B1F3A)

private val R2Presets = listOf("Flat", "Bass Boost", "Vocal", "Concert", "Night", "Party")

@Composable
internal fun R2FxSheet(
    onDismiss: () -> Unit,
    onOpenEqualizer: () -> Unit,
    speed: Float = 1f,
    pitch: Float = 1f,
    isPlaying: Boolean = false,
    onSpeedChange: (Float) -> Unit = {},
    onPitchChange: (Float) -> Unit = {},
    onResetSpeedPitch: () -> Unit = {},
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        R2FxSettings.init(context)
        R2VisualizerPrefs.init(context)
    }
    val fx by R2FxSettings.state.collectAsState()
    val visualizerEnabled by R2VisualizerPrefs.enabled.collectAsState()
    var visualizerPermissionDenied by remember { mutableStateOf(false) }
    val visualizerPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        visualizerPermissionDenied = !granted
        if (granted) R2VisualizerPrefs.setEnabled(context, true)
    }
    var currentSpeed by remember(speed) { mutableFloatStateOf(speed.coerceIn(0.5f, 2f)) }
    var currentPitch by remember(pitch) { mutableFloatStateOf(pitch.coerceIn(0.5f, 1.5f)) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val glassBackdrop = com.lastwave.app.ui.common.sheetGlassBackdrop()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = sheetShape,
        containerColor = com.lastwave.app.ui.common.sheetContainerColor(
            MaterialTheme.colorScheme.surfaceContainer, glassBackdrop, windowBlur = false,
        ),
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {},
    ) {
        com.lastwave.app.ui.common.GlassSheetContent(
            shape = sheetShape,
            backdrop = glassBackdrop,
            windowBlur = false,
            dragHandle = {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .padding(top = 12.dp, bottom = 8.dp)
                        .size(width = 36.dp, height = 4.dp),
                ) {}
            },
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            R2FxHeader(
                icon = Icons.Rounded.Tune,
                title = "Mixer",
                subtitle = "Vocals, bass, reverb and stereo width",
                onDismiss = onDismiss,
            )

            // Presets: liquid-glass tab switch, pill slides to the active
            // preset (manual slider edits slide it to Custom).
            val presetTabs = R2Presets + "Custom"
            com.lastwave.app.ui.common.GlassTabSwitch(
                items = presetTabs.map { com.lastwave.app.ui.common.GlassTabItem(it) },
                selectedIndex = presetTabs.indexOf(fx.preset),
                onSelect = { index ->
                    val preset = presetTabs[index]
                    if (preset == "Custom") {
                        R2FxSettings.update { it.copy(preset = "Custom") }
                    } else {
                        R2FxSettings.applyPreset(preset)
                    }
                },
                scrollable = true,
                accent = R2Accent,
                onAccent = R2OnAccent,
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (com.lastwave.app.ui.common.LocalSheetGlass.current) {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    R2FxSlider(
                        label = "Vocals",
                        value = fx.vocals,
                        valueRange = 0f..1f,
                        note = "Lower = karaoke-style vocal reduction",
                    ) { v -> R2FxSettings.update { it.copy(vocals = v, preset = "Custom") } }
                    R2FxSlider(
                        label = "Bass",
                        value = fx.bass,
                        valueRange = -1f..1f,
                        signed = true,
                    ) { v -> R2FxSettings.update { it.copy(bass = v, preset = "Custom") } }
                    R2FxSlider(
                        label = "Treble",
                        value = fx.treble,
                        valueRange = -1f..1f,
                        signed = true,
                    ) { v -> R2FxSettings.update { it.copy(treble = v, preset = "Custom") } }
                    R2FxSlider(
                        label = "Reverb",
                        value = fx.reverb,
                        valueRange = 0f..1f,
                    ) { v -> R2FxSettings.update { it.copy(reverb = v, preset = "Custom") } }
                    R2FxSlider(
                        label = "Echo",
                        value = fx.echo,
                        valueRange = 0f..1f,
                    ) { v -> R2FxSettings.update { it.copy(echo = v, preset = "Custom") } }
                    R2FxSlider(
                        label = "Width",
                        value = fx.width,
                        valueRange = 0f..1f,
                    ) { v -> R2FxSettings.update { it.copy(width = v, preset = "Custom") } }
                }
            }

            // Speed & pitch (playback tempo; independent of the mixer above)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (com.lastwave.app.ui.common.LocalSheetGlass.current) {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Speed & Pitch",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        OutlinedButton(
                            onClick = {
                                currentSpeed = 1f
                                currentPitch = 1f
                                onResetSpeedPitch()
                            },
                            enabled = currentSpeed != 1f || currentPitch != 1f,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(text = "Reset")
                        }
                    }
                    R2FxSlider(
                        label = "Playback speed",
                        value = currentSpeed,
                        valueRange = 0.5f..2f,
                        valueText = String.format(java.util.Locale.US, "%.2fx", currentSpeed),
                        steps = 29,
                    ) { v ->
                        val rounded = (v * 100).roundToInt() / 100f
                        currentSpeed = rounded
                        onSpeedChange(rounded)
                    }
                    R2FxSlider(
                        label = "Pitch",
                        value = currentPitch,
                        valueRange = 0.5f..1.5f,
                        valueText = String.format(java.util.Locale.US, "%.2fx", currentPitch),
                        steps = 19,
                    ) { v ->
                        val rounded = (v * 100).roundToInt() / 100f
                        currentPitch = rounded
                        onPitchChange(rounded)
                    }
                }
            }

            // Visualizer (real output levels; needs the microphone permission
            // Android requires for the Visualizer API, asked only on toggle-on)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (com.lastwave.app.ui.common.LocalSheetGlass.current) {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = R2Accent,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Visualizer",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Audio-reactive bars on the player",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = visualizerEnabled,
                            onCheckedChange = { enabled ->
                                if (!enabled) {
                                    R2VisualizerPrefs.setEnabled(context, false)
                                } else if (R2VisualizerPrefs.hasPermission(context)) {
                                    visualizerPermissionDenied = false
                                    R2VisualizerPrefs.setEnabled(context, true)
                                } else {
                                    visualizerPermissionLauncher.launch(
                                        Manifest.permission.RECORD_AUDIO,
                                    )
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = R2OnAccent,
                                checkedTrackColor = R2Accent,
                            ),
                        )
                    }
                    if (visualizerEnabled && R2VisualizerPrefs.hasPermission(context)) {
                        R2VisualizerBars(
                            isPlaying = isPlaying,
                            color = R2Accent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                        )
                    }
                    Text(
                        text = when {
                            visualizerPermissionDenied ->
                                "Microphone permission is needed for the visualizer. " +
                                    "Nothing is recorded; Android only uses it to read output levels."
                            visualizerEnabled ->
                                "Bars follow the music. They may stay flat with " +
                                    "bit-perfect USB output, which bypasses the system mixer."
                            else ->
                                "Turn on to show live bars over the player artwork."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Existing 15-band equalizer
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (com.lastwave.app.ui.common.LocalSheetGlass.current) {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenEqualizer),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = R2Accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Equalizer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "15-band graphic equalizer",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForwardIos,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            R2FxHeader(
                icon = Icons.Rounded.Headphones,
                title = "Spatial Audio",
                subtitle = "Best with headphones",
                onDismiss = null,
            )

            com.lastwave.app.ui.common.GlassTabSwitch(
                items = R2SpatialMode.entries.map {
                    com.lastwave.app.ui.common.GlassTabItem(it.label)
                },
                selectedIndex = R2SpatialMode.entries.indexOf(fx.spatialMode),
                onSelect = { index ->
                    R2FxSettings.update {
                        it.copy(spatialMode = R2SpatialMode.entries[index], preset = "Custom")
                    }
                },
                accent = R2Accent,
                onAccent = R2OnAccent,
            )

            Text(
                text = when (fx.spatialMode) {
                    R2SpatialMode.OFF -> "Spatial audio is off. Pick 3D, 8D or 16D to move the sound around you."
                    R2SpatialMode.D3 -> "3D places the music on a wide stage in front of you."
                    R2SpatialMode.D8 -> "8D makes the music circle slowly around your head."
                    R2SpatialMode.D16 -> "16D moves the music fast in many directions for a stronger effect."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = "Motion effect",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            com.lastwave.app.ui.common.GlassTabSwitch(
                items = R2MotionEffect.entries.map {
                    com.lastwave.app.ui.common.GlassTabItem(it.label)
                },
                selectedIndex = R2MotionEffect.entries.indexOf(fx.motionEffect),
                onSelect = { index ->
                    R2FxSettings.update {
                        it.copy(motionEffect = R2MotionEffect.entries[index], preset = "Custom")
                    }
                },
                scrollable = true,
                accent = R2Accent,
                onAccent = R2OnAccent,
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (com.lastwave.app.ui.common.LocalSheetGlass.current) {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    R2FxSlider(
                        label = "Speed",
                        value = fx.speed,
                        valueRange = 0f..1f,
                    ) { v -> R2FxSettings.update { it.copy(speed = v, preset = "Custom") } }
                    R2FxSlider(
                        label = "Intensity",
                        value = fx.intensity,
                        valueRange = 0f..1f,
                    ) { v -> R2FxSettings.update { it.copy(intensity = v, preset = "Custom") } }
                    R2FxSlider(
                        label = "Reverb",
                        value = fx.spatialReverb,
                        valueRange = 0f..1f,
                    ) { v -> R2FxSettings.update { it.copy(spatialReverb = v, preset = "Custom") } }
                }
            }

            OutlinedButton(
                onClick = {
                    R2FxSettings.applyPreset("Flat")
                    R2FxSettings.update {
                        it.copy(spatialMode = R2SpatialMode.OFF, preset = "Flat")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(text = "Reset mixer & spatial")
            }
        }
        }
    }
}

@Composable
private fun R2FxHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onDismiss: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(R2Accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = R2Accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (onDismiss != null) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun R2FxSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    note: String? = null,
    signed: Boolean = false,
    valueText: String? = null,
    steps: Int = 0,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (note != null) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = R2Accent.copy(alpha = 0.16f),
            ) {
                val percent = (value * 100).roundToInt()
                Text(
                    text = valueText
                        ?: if (signed && percent > 0) "+$percent%" else "$percent%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = R2Accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = R2Accent,
                activeTrackColor = R2Accent,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

package com.lastwave.app.ui.zen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lastwave.app.data.local.ThemePreferences
import com.lastwave.app.data.local.ZenStyle
import com.lastwave.app.ui.common.LaunchReplay
import com.lastwave.app.ui.theme.LocalSetZenStyle
import com.lastwave.app.ui.theme.LocalZenStyle
import com.lastwave.app.ui.theme.ZenInterFamily
import com.lastwave.app.ui.theme.zenColors
import com.lastwave.app.ui.theme.zenPalette
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ZenSettingsViewModel @Inject constructor(
    private val themePreferences: ThemePreferences,
) : ViewModel() {
    val prefs = themePreferences.prefs

    /** Preview renderer options mapped to the real dock renderers:
     * 0 Fletch Lens (liquid navigation), 1 Kyant Droplet (liquid tabs),
     * 2 Opaque MD3. */
    fun setRenderer(index: Int) = viewModelScope.launch {
        when (index) {
            0 -> { themePreferences.setLiquidTabsNavBar(false); themePreferences.setMd3NavBar(false) }
            1 -> { themePreferences.setMd3NavBar(false); themePreferences.setLiquidTabsNavBar(true) }
            else -> { themePreferences.setLiquidTabsNavBar(false); themePreferences.setMd3NavBar(true) }
        }
    }
}

/**
 * Preview "Settings & Liquid Glass" sheet: replay launch, renderer
 * options, theme palette 2x2 — plus entries to full Settings and
 * R2 Extras so nothing real is hidden behind the preview sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZenSettingsSheet(
    onDismiss: () -> Unit,
    onOpenFullSettings: () -> Unit,
    onOpenExtras: () -> Unit,
    onOpenQuickActions: () -> Unit = {},
    viewModel: ZenSettingsViewModel = hiltViewModel(),
) {
    val p = zenColors()
    val currentStyle = LocalZenStyle.current
    val setStyle = LocalSetZenStyle.current
    val toast = rememberZenToast()
    val prefs by viewModel.prefs.collectAsStateWithLifecycle(initialValue = null)
    val renderer = when {
        prefs?.liquidTabsNavBar == true -> 1
        prefs?.md3NavBar == true -> 2
        else -> 0
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = p.sheet,
        dragHandle = {
            Box(
                Modifier.padding(top = 10.dp).size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape).background(p.ink.copy(alpha = 0.25f)),
            )
        },
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .navigationBarsPadding().padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Settings & Liquid Glass", style = TextStyle(fontFamily = ZenInterFamily, fontSize = 17.sp, fontWeight = FontWeight.Bold), color = p.ink)
                    Text("LastWave Native Optics & Themes", style = ZenType.sub, color = p.secondary)
                }
                Box(
                    Modifier.clip(CircleShape).background(p.cardSubtle).clickable(onClick = onDismiss)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text("Done", style = ZenType.chip.copy(fontWeight = FontWeight.SemiBold), color = p.ink)
                }
            }

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.ink)
                    .zenSquish {
                        onDismiss()
                        LaunchReplay.replay()
                        toast("Replaying Launch Animation")
                    }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = p.background, modifier = Modifier.size(15.dp))
                Spacer(Modifier.size(6.dp))
                Text(
                    "Replay App-Open Launch Animation",
                    style = ZenType.chip.copy(fontWeight = FontWeight.SemiBold), color = p.background,
                )
            }

            ZenSheetGroup("Liquid Glass Renderer") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Fletch Lens", "Kyant Droplet", "Opaque MD3").forEachIndexed { i, label ->
                        val active = renderer == i
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                .background(if (active) p.ink else p.card)
                                .border(1.dp, p.divider, RoundedCornerShape(12.dp))
                                .clickable { viewModel.setRenderer(i) }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                style = TextStyle(fontFamily = ZenInterFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = if (active) p.background else p.ink,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            ZenSheetGroup("Theme Palette") {
                val styles = ZenStyle.entries
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (row in 0 until 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (col in 0 until 2) {
                                val style = styles[row * 2 + col]
                                val palette = zenPalette(style)
                                val active = style == currentStyle
                                Row(
                                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                        .background(if (active) p.ink else p.card)
                                        .border(1.dp, p.divider, RoundedCornerShape(12.dp))
                                        .clickable {
                                            setStyle(style)
                                            toast("Theme: ${palette.label}")
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        Modifier.size(18.dp).clip(CircleShape)
                                            .background(palette.background)
                                            .border(1.dp, palette.divider, CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(Modifier.size(8.dp).clip(CircleShape).background(palette.ink))
                                    }
                                    Text(
                                        palette.label,
                                        style = TextStyle(fontFamily = ZenInterFamily, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                        color = if (active) p.background else p.ink,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ZenSheetGroup("More") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ZenSheetRow("All Settings", "Audio, downloads, accounts and more") {
                        onDismiss(); onOpenFullSettings()
                    }
                    ZenSheetRow("R2 Extras", "Smart Alarm, Song Wallpaper & more") {
                        onDismiss(); onOpenExtras()
                    }
                    ZenSheetRow("Quick Actions", "Profile, Wrapped, Jam, Cast") {
                        onDismiss(); onOpenQuickActions()
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun ZenSheetGroup(label: String, content: @Composable () -> Unit) {
    val p = zenColors()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.cardSubtle.copy(alpha = 0.55f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, style = TextStyle(fontFamily = ZenInterFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = p.ink)
        content()
    }
}

@Composable
private fun ZenSheetRow(title: String, subtitle: String, onClick: () -> Unit) {
    val p = zenColors()
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.card)
            .border(1.dp, p.divider, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = ZenType.rowTitle, color = p.ink)
            Text(subtitle, style = ZenType.sub, color = p.secondary)
        }
        Text("›", fontSize = 18.sp, color = p.secondary)
    }
}

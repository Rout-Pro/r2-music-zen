package com.lastwave.app.ui.zen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lastwave.app.data.jam.JamStations
import com.lastwave.app.ui.jam.LastWaveJamViewModel
import com.lastwave.app.ui.theme.ZenInterFamily
import com.lastwave.app.ui.theme.zenColors

/**
 * Preview Jam tab on the real Jam engine: Start a Jam hero, always-on
 * India/International rooms with live counts, 6-box join code, joined
 * banner with emoji reactions, friends listening (real participants).
 */
@Composable
fun ZenJamScreen(
    viewModel: LastWaveJamViewModel = hiltViewModel(),
) {
    val p = zenColors()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val counts by viewModel.roomCounts.collectAsStateWithLifecycle()
    val toast = rememberZenToast()
    var code by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { viewModel.refreshRoomCounts() }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.takeIf { it.isNotBlank() }?.let { toast(it) }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 190.dp),
    ) {
        item(key = "title") {
            ZenTabTitle("R2 Music Jam", "Listen Together in Real-Time", "共鳴")
            Spacer(Modifier.height(16.dp))
        }

        if (state.isConnected) {
            item(key = "joined") {
                ZenCard(contentPadding = 16.dp) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "● SYNCED LIVE",
                                    style = ZenType.micro.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    color = Color(0xFF10B981),
                                )
                                Text(
                                    state.roomName.ifBlank { state.roomCode },
                                    style = ZenType.cardTitle, color = p.ink,
                                )
                                if (state.currentTrackTitle.isNotBlank()) {
                                    Text(
                                        "${state.currentTrackTitle} · ${state.currentTrackArtist}",
                                        style = ZenType.sub, color = p.secondary, maxLines = 1,
                                    )
                                }
                            }
                            Box(
                                Modifier.clip(CircleShape).background(p.cardSubtle)
                                    .clickable { viewModel.leaveSession() }
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                            ) {
                                Text("Leave", style = TextStyle(fontFamily = ZenInterFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = p.ink)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("🔥", "🎧", "✨", "❤️").forEach { emoji ->
                                Box(
                                    Modifier.clip(RoundedCornerShape(12.dp)).background(p.cardSubtle.copy(alpha = 0.6f))
                                        .border(1.dp, p.divider, RoundedCornerShape(12.dp))
                                        .clickable { viewModel.sendChat(emoji) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(emoji, fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        // Start a Jam hero
        item(key = "hero") {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF21263B), Color(0xFF3A2540), Color(0xFF191B26))))
                    .padding(20.dp),
            ) {
                KanjiVertical("共鳴", Modifier.align(Alignment.TopEnd), fontSize = 16, color = Color.White.copy(alpha = 0.25f))
                Column {
                    Text("Start a Jam", style = ZenType.heroTitle, color = Color.White)
                    Text(
                        "Create a room and listen in sync with friends",
                        style = ZenType.body, color = Color.White.copy(alpha = 0.75f),
                    )
                    Spacer(Modifier.height(16.dp))
                    Box(
                        Modifier.clip(CircleShape).background(Color.White)
                            .zenSquish {
                                if (state.isConnected) toast("Already in a room — leave first")
                                else viewModel.startJamSession()
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            if (state.isConnecting) "Connecting…" else "Create Room",
                            style = ZenType.chip.copy(fontWeight = FontWeight.Bold), color = Color(0xFF12141A),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Always-on rooms (real stations + live counts)
        items(JamStations, key = { it.code }) { station ->
            val count = counts[station.code]
            val accent = if (station.code == "INDIA") Color(0xFF10B981) else Color(0xFF3B82F6)
            ZenCard(contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ZenEqBars(accent, playing = true)
                            Text(
                                if (count != null) "LIVE · $count LISTENING" else "LIVE · ALWAYS ON",
                                style = ZenType.micro, color = p.secondary,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${station.title} Room (Live)",
                            style = TextStyle(fontFamily = ZenInterFamily, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                            color = p.ink,
                        )
                        Text(
                            if (station.code == "INDIA") "Bollywood, Indie & Slowed" else "Global Synth, Ambient & Phonk",
                            style = ZenType.body, color = p.secondary,
                        )
                    }
                    Box(
                        Modifier.clip(CircleShape).background(p.cardSubtle.copy(alpha = 0.8f))
                            .border(1.dp, p.divider, CircleShape)
                            .clickable {
                                if (state.isConnected) toast("Already in a room — leave first")
                                else viewModel.joinJamSession(station.code)
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("Join", style = ZenType.chip.copy(fontWeight = FontWeight.SemiBold), color = p.ink)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // Join by code — 6 boxes
        item(key = "code") {
            Spacer(Modifier.height(4.dp))
            ZenCard(contentPadding = 16.dp) {
                Column {
                    Text("Join by 6-Character Room Code", style = ZenType.cardTitle, color = p.ink)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(Modifier.weight(1f)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (i in 0 until 6) {
                                    Box(
                                        Modifier.weight(1f).height(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(p.cardSubtle)
                                            .border(
                                                1.dp,
                                                if (i == code.length) p.ink.copy(alpha = 0.5f) else p.divider,
                                                RoundedCornerShape(12.dp),
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            code.getOrNull(i)?.toString() ?: "",
                                            style = TextStyle(fontFamily = ZenInterFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                            color = p.ink,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                            BasicTextField(
                                value = code,
                                onValueChange = { raw ->
                                    code = raw.filter { it.isLetterOrDigit() }.uppercase().take(6)
                                },
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                                textStyle = TextStyle(color = Color.Transparent, fontSize = 16.sp),
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                singleLine = true,
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.Transparent),
                            )
                        }
                        ZenInkButton("Join", onClick = {
                            if (code.length < 4) toast("Enter the room code")
                            else if (state.isConnected) toast("Already in a room — leave first")
                            else viewModel.joinJamSession(code)
                        })
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        // Friends listening (real participants only)
        item(key = "friends-head") {
            ZenSectionHeader("Friends Listening")
            Spacer(Modifier.height(12.dp))
        }
        if (state.isConnected && state.participants.isNotEmpty()) {
            items(state.participants, key = { it.userId }) { participant ->
                ZenCard(contentPadding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ZenArt(null, participant.name.ifBlank { "Listener" }, Modifier.size(40.dp), radius = 16.dp, kanjiSize = 10)
                        Column(Modifier.weight(1f)) {
                            Text(participant.name.ifBlank { "Listener" }, style = ZenType.rowTitle, color = p.ink, maxLines = 1)
                            Text(
                                if (participant.userId == state.myUserId) "You · in this room" else "In this room",
                                style = ZenType.sub, color = p.secondary,
                            )
                        }
                        ZenEqBars(Color(0xFF10B981), playing = state.isPlaying)
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        } else {
            item(key = "friends-empty") {
                ZenEmptyCard(
                    "No friends in a room yet",
                    "Create a room or join India / International — everyone listening with you will show here.",
                )
            }
        }
    }
}

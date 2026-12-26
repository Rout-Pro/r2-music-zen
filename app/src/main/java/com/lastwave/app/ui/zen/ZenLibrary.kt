package com.lastwave.app.ui.zen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lastwave.app.ui.playlist.PlaylistViewModel
import com.lastwave.app.ui.theme.zenColors

/**
 * Preview Library tab: source filter chips (All/Local/YT Music/Spotify/
 * JioSaavn/Podcasts) over real playlists, local collections and
 * downloads. Unconnected sources show an honest connect/empty state —
 * no fake tracks.
 */
@Composable
fun ZenLibraryScreen(
    onOpenPlaylist: (Long) -> Unit,
    onOpenFeedPlaylist: (String) -> Unit,
    onOpenDeviceSongs: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPodcasts: () -> Unit,
    onOpenYouTubeLogin: () -> Unit,
    onOpenSpotifyLogin: () -> Unit,
    viewModel: PlaylistViewModel = hiltViewModel(),
) {
    val p = zenColors()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val offline by viewModel.offlinePlaylists.collectAsStateWithLifecycle()
    var filter by remember { mutableIntStateOf(0) }
    val filters = listOf("All", "Local", "YT Music", "Spotify", "JioSaavn", "Podcasts")

    val ytPlaylists = state.playlists.filter { it.remotePlaylistId != null || it.mode.contains("yt", true) }
    val localPlaylists = state.playlists.filter { it !in ytPlaylists }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 190.dp),
    ) {
        item(key = "title") {
            ZenTabTitle("Library", "Unified Multi-Source Vault", "書庫")
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                filters.forEachIndexed { i, label ->
                    ZenPill(label, active = filter == i, onClick = { filter = i })
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        when (filter) {
            0, 1 -> {
                // Device + downloads entry rows (Local / All)
                item(key = "device") {
                    ZenTrackRow(
                        title = "Device Songs",
                        subtitle = "Music stored on this phone",
                        artworkUrl = null,
                        badge = "LOC",
                        onClick = onOpenDeviceSongs,
                    )
                    Spacer(Modifier.height(10.dp))
                    ZenTrackRow(
                        title = "Downloads",
                        subtitle = "Offline Hi-Res collection",
                        artworkUrl = null,
                        badge = "FLAC",
                        onClick = onOpenDownloads,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                if (offline.isNotEmpty()) {
                    items(offline, key = { "off" + it.id }) { playlist ->
                        ZenTrackRow(
                            title = playlist.name,
                            subtitle = "${playlist.trackUrls.size} local tracks",
                            artworkUrl = null,
                            badge = "LOC",
                            onClick = onOpenDeviceSongs,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
                items(localPlaylists, key = { "pl" + it.id }) { playlist ->
                    ZenTrackRow(
                        title = playlist.title,
                        subtitle = playlist.subtitle.ifBlank { "${playlist.tracks.size} songs" },
                        artworkUrl = playlist.customCoverUri ?: playlist.tracks.firstOrNull()?.artworkUrl,
                        badge = "LOC",
                        onClick = { onOpenPlaylist(playlist.id) },
                    )
                    Spacer(Modifier.height(10.dp))
                }
                if (filter == 0) {
                    items(ytPlaylists, key = { "yt" + it.id }) { playlist ->
                        ZenTrackRow(
                            title = playlist.title,
                            subtitle = playlist.subtitle.ifBlank { "YouTube Music playlist" },
                            artworkUrl = playlist.remoteArtworkUrl ?: playlist.tracks.firstOrNull()?.artworkUrl,
                            badge = "YT",
                            onClick = {
                                val remote = playlist.remotePlaylistId
                                if (remote != null) onOpenFeedPlaylist(remote) else onOpenPlaylist(playlist.id)
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    items(state.spotifyPlaylists, key = { "sp" + it.id }) { playlist ->
                        ZenTrackRow(
                            title = playlist.name,
                            subtitle = "Spotify playlist",
                            artworkUrl = playlist.artworkUrl,
                            badge = "SP",
                            onClick = onOpenSpotifyLogin,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
                if (localPlaylists.isEmpty() && offline.isEmpty() && !state.isLoading) {
                    item(key = "empty-local") {
                        ZenEmptyCard(
                            "No local playlists yet",
                            "Save a playlist or download songs and they will live here.",
                        )
                    }
                }
            }
            2 -> {
                if (ytPlaylists.isEmpty()) {
                    item(key = "empty-yt") {
                        ZenEmptyCard(
                            "YouTube Music not synced",
                            "Connect your YouTube Music account to see your playlists here.",
                            actionLabel = "Connect YT Music",
                            onAction = onOpenYouTubeLogin,
                        )
                    }
                } else {
                    items(ytPlaylists, key = { "yt2" + it.id }) { playlist ->
                        ZenTrackRow(
                            title = playlist.title,
                            subtitle = playlist.subtitle.ifBlank { "YouTube Music playlist" },
                            artworkUrl = playlist.remoteArtworkUrl ?: playlist.tracks.firstOrNull()?.artworkUrl,
                            badge = "YT",
                            onClick = {
                                val remote = playlist.remotePlaylistId
                                if (remote != null) onOpenFeedPlaylist(remote) else onOpenPlaylist(playlist.id)
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
            3 -> {
                if (state.spotifyPlaylists.isEmpty()) {
                    item(key = "empty-sp") {
                        ZenEmptyCard(
                            "Spotify not connected",
                            "Connect Spotify to import and play your Spotify playlists.",
                            actionLabel = "Connect Spotify",
                            onAction = onOpenSpotifyLogin,
                        )
                    }
                } else {
                    items(state.spotifyPlaylists, key = { "sp2" + it.id }) { playlist ->
                        ZenTrackRow(
                            title = playlist.name,
                            subtitle = "Spotify playlist",
                            artworkUrl = playlist.artworkUrl,
                            badge = "SP",
                            onClick = onOpenSpotifyLogin,
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
            4 -> item(key = "empty-js") {
                ZenEmptyCard(
                    "JioSaavn not connected",
                    "JioSaavn library sync is not configured in this build. Search still finds online music from the Feed search pill.",
                )
            }
            else -> item(key = "podcasts") {
                ZenTrackRow(
                    title = "Podcasts",
                    subtitle = "Shows and episodes",
                    artworkUrl = null,
                    badge = "POD",
                    onClick = onOpenPodcasts,
                )
            }
        }
    }
}

@Composable
fun ZenEmptyCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val p = zenColors()
    ZenCard(contentPadding = 20.dp) {
        Column {
            KanjiVertical("静寂", fontSize = 13)
            Spacer(Modifier.height(10.dp))
            Text(title, style = ZenType.cardTitle, color = p.ink)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = ZenType.body, color = p.secondary)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                ZenInkButton(actionLabel, onAction)
            }
        }
    }
}

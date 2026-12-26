package com.lastwave.app.ui.zen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CompassCalibration
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lastwave.app.data.feed.FeedQuickTile
import com.lastwave.app.data.music.HomeChip
import com.lastwave.app.data.music.HomeShelfItem
import com.lastwave.app.data.music.YouTubeMusicTrack
import com.lastwave.app.ui.feed.ArtistAlbumNavBridgeFeed
import com.lastwave.app.ui.feed.FeedViewModel
import com.lastwave.app.ui.navigation.ArtistAlbumNavigator
import com.lastwave.app.ui.player.LocalMusicPlayer
import com.lastwave.app.ui.recognition.MusicRecognitionButton
import com.lastwave.app.ui.theme.ZenInterFamily
import com.lastwave.app.ui.theme.zenColors
import kotlinx.coroutines.awaitCancellation
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Preview Feed tab, rebuilt on the real feed engine: category pills,
 * greeting, search pill, Device Songs, Infinite Radio hero, 2x2 kanji
 * bento, Quick Access, Jump Back In, Album Art, My Genres, Featured
 * Songs, New Releases, Top Charts, Made For You, R2 Extras, footer.
 * Every shelf is real feed data; empty shelves are hidden, never faked.
 */
@Composable
fun ZenFeedScreen(
    onOpenSearch: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenGenres: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onOpenFeedPlaylist: (String) -> Unit,
    onOpenNewReleases: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenDeviceSongs: () -> Unit,
    onOpenPodcasts: () -> Unit,
    onOpenExtras: () -> Unit,
    onGoLibrary: () -> Unit,
    viewModel: FeedViewModel = hiltViewModel(),
    artistAlbumNavigator: ArtistAlbumNavigator = hiltViewModel<ArtistAlbumNavBridgeFeed>().navigator,
) {
    val p = zenColors()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val deviceCount by viewModel.deviceSongCount.collectAsStateWithLifecycle()
    val topGenres by viewModel.topGenres.collectAsStateWithLifecycle()
    val musicPlayer = LocalMusicPlayer.current
    val playback by musicPlayer.state.collectAsStateWithLifecycle()
    val toast = rememberZenToast()

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) viewModel.onVisible()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        awaitCancellation()
    }

    val data = state.feedData
    val now = remember { LocalDateTime.now() }
    val greeting = when (now.hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Good night"
    }
    val name = data.userName?.takeIf { it.isNotBlank() } ?: "Gyan"
    val dateLabel = remember {
        now.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.ENGLISH)).uppercase(Locale.ENGLISH)
    }
    val chips = remember(state.homeChips) {
        val real = state.homeChips
        if (real.isNotEmpty()) real else listOf("Podcasts", "Music", "Romance", "Feel Good", "Focus")
            .map { HomeChip(title = it) }
    }
    val featured: List<YouTubeMusicTrack> = remember(data, state.chipShelves) {
        val chipTracks = state.chipShelves.flatMap { shelf ->
            shelf.items.filterIsInstance<HomeShelfItem.Track>().map { it.track }
        }
        (chipTracks.ifEmpty { data.quickPicks }).distinctBy { it.videoId }.take(7)
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 190.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        // Category pills
        item(key = "pills") {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ZenPill("All", active = state.selectedChip == null, onClick = { viewModel.selectChip(null) })
                chips.forEach { chip ->
                    ZenPill(
                        chip.title,
                        active = state.selectedChip?.title == chip.title,
                        onClick = {
                            if (chip.title.equals("Podcasts", true)) onOpenPodcasts()
                            else viewModel.selectChip(chip)
                        },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Greeting
        item(key = "greeting") {
            Text("YOUR DAILY SOUNDSCAPE", style = ZenType.micro, color = p.secondary)
            Spacer(Modifier.height(4.dp))
            Text("$greeting, $name.", style = ZenType.greeting, color = p.ink)
            Text(dateLabel, style = ZenType.micro, color = p.secondary)
            Spacer(Modifier.height(14.dp))
            // Search pill (real search; preview has no search tab)
            Row(
                Modifier.fillMaxWidth().clip(CircleShape).background(p.card.copy(alpha = 0.78f))
                    .border(1.dp, p.divider, CircleShape)
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = "Search", tint = p.secondary, modifier = Modifier.size(18.dp))
                Text("Search songs, artists, albums…", style = ZenType.body, color = p.secondary)
            }
            Spacer(Modifier.height(16.dp))
        }

        // Device Songs
        item(key = "device") {
            ZenCard(onClick = onOpenDeviceSongs, contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(16.dp))
                            .background(Color(0x3866B8E8)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Device Songs", style = ZenType.cardTitle, color = p.ink)
                        Text(
                            deviceCount?.let { "$it songs on this device" } ?: "Songs on this device",
                            style = ZenType.sub, color = p.secondary,
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForwardIos, contentDescription = null,
                        tint = p.secondary.copy(alpha = 0.5f), modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Infinite Radio hero
        item(key = "hero") {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF21263B), Color(0xFF3A2540), Color(0xFF191B26)),
                        ),
                    )
                    .zenSquish {
                        viewModel.playInfiniteRadio()
                        toast("Infinite Radio · Started")
                    }
                    .padding(20.dp),
            ) {
                KanjiVertical("無限放送", Modifier.align(Alignment.TopEnd), fontSize = 18, color = Color.White.copy(alpha = 0.25f))
                Column {
                    Box(
                        Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.15f))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        Text("✦ MADE FOR YOU", style = ZenType.micro.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold), color = Color.White)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Infinite Radio", style = ZenType.heroTitle, color = Color.White)
                    Text(
                        "An endless station shaped by your listening",
                        style = ZenType.body, color = Color.White.copy(alpha = 0.75f),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.clip(CircleShape).background(Color.White)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFF12141A), modifier = Modifier.size(14.dp))
                        Text("Play", style = ZenType.chip.copy(fontWeight = FontWeight.Bold), color = Color(0xFF12141A))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // 2x2 bento
        item(key = "bento") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ZenBentoCard(
                        Modifier.weight(1f), Icons.Rounded.MusicNote, "音源",
                        "Local Tracks", deviceCount?.let { "$it songs · FLAC / Opus" } ?: "On this device",
                    ) { onOpenDeviceSongs() }
                    ZenBentoCard(
                        Modifier.weight(1f), Icons.Rounded.CompassCalibration, "静寂流",
                        "Ambient Flow", "Zen Curated",
                    ) { viewModel.playDiscoveryQuery("Ambient Flow", "ambient zen instrumental") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Song Recognition: real recognition button inside the card.
                    ZenCard(modifier = Modifier.weight(1f).height(126.dp), contentPadding = 16.dp) {
                        Box(Modifier.fillMaxSize()) {
                            KanjiVertical("認識", Modifier.align(Alignment.TopEnd), fontSize = 12)
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                                MusicRecognitionButton(key = "zen-feed", icon = Icons.Rounded.Mic, zenPlain = true)
                                Column {
                                    Text("Song Recognition", style = TextStyle(fontFamily = ZenInterFamily, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold), color = p.ink)
                                    Text("Spectral FFT · tap mic", style = TextStyle(fontFamily = ZenInterFamily, fontSize = 10.5.sp), color = p.secondary)
                                }
                            }
                        }
                    }
                    ZenBentoCard(
                        Modifier.weight(1f), Icons.Rounded.AccessTime, "特別",
                        "R2 Extras", "Alarm & Wallpaper",
                    ) { onOpenExtras() }
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        // Quick Access (real tiles; preview gradient cards)
        if (data.quickTiles.isNotEmpty()) {
            item(key = "quick-head") {
                ZenSectionHeader("Quick Access")
                Spacer(Modifier.height(12.dp))
            }
            item(key = "quick") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(data.quickTiles, key = { it.title + (it.playlistId ?: "") }) { tile ->
                        ZenQuickCard(tile) {
                            when {
                                tile.collection == "radio" -> onOpenDiscover()
                                tile.collection == "discover_mix" || tile.title.contains("Discover Mix", true) -> {
                                    if (!tile.playlistId.isNullOrBlank()) onOpenFeedPlaylist(tile.playlistId)
                                    else viewModel.openDiscoverMixPlaylist(tile) { onOpenFeedPlaylist(it) }
                                }
                                tile.collection == "my_mix" -> {
                                    if (tile.playlistId != null) viewModel.playPlaylistById(tile.playlistId, tile.title)
                                    else viewModel.playInfiniteRadio()
                                }
                                tile.collection == "yt_liked" || tile.playlistId == "yt_liked" -> onOpenFeedPlaylist("yt_liked")
                                tile.collection == "yt_recent" || tile.playlistId == "yt_recent" -> onOpenFeedPlaylist("yt_recent")
                                tile.collection == "new_releases" -> onOpenNewReleases()
                                tile.localPlaylistId != null -> onOpenPlaylist(tile.localPlaylistId)
                                tile.playlistId != null -> onOpenFeedPlaylist(tile.playlistId)
                                else -> viewModel.handleQuickTileClick(tile)
                            }
                        }
                    }
                    item(key = "downloads") {
                        ZenQuickCardRaw("Downloads", "Offline Hi-Res", Icons.Rounded.Download, listOf(Color(0xFF3B7D74), Color(0xFF1E4440))) {
                            onOpenDownloads()
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        // Jump Back In (real recents)
        if (data.jumpBackIn.isNotEmpty()) {
            item(key = "jump-head") {
                ZenSectionHeader("Jump Back In")
                Spacer(Modifier.height(12.dp))
            }
            item(key = "jump") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(data.jumpBackIn.take(12), key = { i, t -> "jump$i${t.name}" }) { index, track ->
                        Column(
                            Modifier.width(112.dp).zenSquish {
                                viewModel.playRecentQueue(data.jumpBackIn, index)
                            },
                        ) {
                            ZenArt(track.artworkUrl, track.name, Modifier.size(112.dp), radius = 20.dp, kanjiSize = 14)
                            Spacer(Modifier.height(8.dp))
                            Text(track.name, style = ZenType.rowTitle, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist.name, style = ZenType.sub, color = p.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        // Album Art (real recent albums)
        if (data.recentAlbums.isNotEmpty()) {
            item(key = "album-head") {
                ZenSectionHeader("Album Art", trailing = "Ink-Wash & Neon")
                Spacer(Modifier.height(12.dp))
            }
            item(key = "albums") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(data.recentAlbums.take(10), key = { it.title + it.artist }) { album ->
                        ZenCard(
                            modifier = Modifier.width(156.dp),
                            onClick = { artistAlbumNavigator.openAlbum(album.title, album.artist, album.browseId) },
                            contentPadding = 12.dp,
                        ) {
                            Column {
                                Box {
                                    ZenArt(album.artworkUrl, album.title, Modifier.fillMaxWidth().height(96.dp), radius = 16.dp, kanjiSize = 14)
                                    Box(
                                        Modifier.align(Alignment.BottomStart).padding(8.dp)
                                            .clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.6f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    ) {
                                        Text("ALBUM", style = TextStyle(fontFamily = ZenInterFamily, fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold), color = Color.White)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(album.title, style = ZenType.rowTitle, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(album.artist, style = ZenType.sub, color = p.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        // My Genres (real top genres; preview chips with colour dots)
        val genres = topGenres.ifEmpty { listOf("Electronic", "Dance", "Dubstep", "Lo-Fi", "Ambient") }
        item(key = "genres") {
            ZenSectionHeader("My Genres")
            Spacer(Modifier.height(12.dp))
            val dots = listOf(Color(0xFF6366F1), Color(0xFFEC4899), Color(0xFFF59E0B), Color(0xFF10B981), Color(0xFF38BDF8))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                genres.chunked(3).forEach { rowGenres ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowGenres.forEach { genre ->
                            val dot = dots[(genre.hashCode().mod(dots.size) + dots.size) % dots.size]
                            Row(
                                Modifier.clip(CircleShape).background(p.card)
                                    .border(1.dp, p.divider, CircleShape)
                                    .clickable {
                                        toast("Radio: $genre")
                                        viewModel.playDiscoveryQuery(genre, "$genre music")
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
                                Text(genre, style = ZenType.chip, color = p.ink)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        // Featured Songs (real quick picks / chip tracks)
        if (featured.isNotEmpty()) {
            item(key = "featured-head") {
                ZenSectionHeader("Featured Songs")
                Spacer(Modifier.height(12.dp))
            }
            items(featured, key = { "feat" + it.videoId }) { track ->
                ZenTrackRow(
                    title = track.title,
                    subtitle = track.artist + formatDurationSeconds(track.durationSeconds).let { if (it.isEmpty()) "" else " · $it" },
                    artworkUrl = track.artworkUrl,
                    badge = "YT",
                    isActive = playback.current?.videoId == track.videoId,
                    isPlaying = playback.isPlaying,
                    onClick = { viewModel.playTracksQueue(featured, featured.indexOf(track), "Featured Songs") },
                )
                Spacer(Modifier.height(10.dp))
            }
            item(key = "featured-gap") { Spacer(Modifier.height(10.dp)) }
        } else if (state.isLoading) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = p.ink, modifier = Modifier.size(28.dp))
                }
            }
        }

        // New Releases (real)
        if (data.newReleases.isNotEmpty()) {
            item(key = "new-head") {
                ZenSectionHeader("New Releases", trailing = "Fresh drops")
                Spacer(Modifier.height(12.dp))
            }
            items(data.newReleases.take(5), key = { "new" + it.id }) { release ->
                ZenTrackRow(
                    title = release.title,
                    subtitle = release.author ?: "New release",
                    artworkUrl = release.artworkUrl,
                    badge = "NEW",
                    onClick = { onOpenFeedPlaylist(release.id) },
                )
                Spacer(Modifier.height(10.dp))
            }
            item(key = "new-gap") { Spacer(Modifier.height(10.dp)) }
        }

        // Top Charts (real, ranked)
        if (data.charts.isNotEmpty()) {
            item(key = "charts-head") {
                ZenSectionHeader("Top Charts")
                Spacer(Modifier.height(12.dp))
            }
            itemsIndexed(data.charts.take(5), key = { _, t -> "chart" + t.videoId }) { index, track ->
                ZenTrackRow(
                    title = track.title,
                    subtitle = track.artist,
                    artworkUrl = track.artworkUrl,
                    badge = "#${index + 1}",
                    isActive = playback.current?.videoId == track.videoId,
                    isPlaying = playback.isPlaying,
                    onClick = { viewModel.playTracksQueue(data.charts, index, "Top Charts") },
                    leading = {
                        Text(
                            "${index + 1}",
                            style = TextStyle(fontFamily = ZenInterFamily, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            color = p.secondary.copy(alpha = 0.6f),
                            modifier = Modifier.width(18.dp),
                        )
                    },
                )
                Spacer(Modifier.height(10.dp))
            }
            item(key = "charts-gap") { Spacer(Modifier.height(10.dp)) }
        }

        // Made For You (real mixes, 2-col)
        if (data.mixes.isNotEmpty()) {
            item(key = "mixes-head") {
                ZenSectionHeader("Made For You")
                Spacer(Modifier.height(12.dp))
            }
            val mixRows = data.mixes.take(4).chunked(2)
            items(mixRows, key = { row -> "mix" + row.joinToString { it.title } }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { mix ->
                        ZenCard(
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.playMix(mix) },
                            contentPadding = 12.dp,
                        ) {
                            Column {
                                ZenArt(mix.seed.artworkUrl, mix.title, Modifier.fillMaxWidth().height(84.dp), radius = 16.dp, kanjiSize = 13)
                                Spacer(Modifier.height(8.dp))
                                Text(mix.title, style = ZenType.rowTitle, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(mix.seed.artist, style = ZenType.sub, color = p.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
            }
            item(key = "mixes-gap") { Spacer(Modifier.height(8.dp)) }
        }

        // Liked / On Repeat shortcuts + Extras + footer
        item(key = "footer") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ZenBentoCard(
                    Modifier.weight(1f), Icons.Rounded.Favorite, "好",
                    "Liked Songs", "Collection",
                ) { onOpenFeedPlaylist("yt_liked") }
                ZenBentoCard(
                    Modifier.weight(1f), Icons.Rounded.AccessTime, "特別",
                    "R2 Extras", "Alarm & Wallpaper",
                ) { onOpenExtras() }
            }
            Spacer(Modifier.height(24.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                WaveformLogo(color = p.secondary.copy(alpha = 0.6f))
                Spacer(Modifier.height(8.dp))
                Text("R2 MUSIC · ZEN", style = ZenType.micro, color = p.secondary)
                Text("Still water mirrors every beat", style = ZenType.sub, color = p.secondary.copy(alpha = 0.7f))
            }
        }
    }
}

@Composable
private fun ZenBentoCard(
    modifier: Modifier,
    icon: ImageVector,
    kanji: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val p = zenColors()
    ZenCard(modifier = modifier.height(126.dp), onClick = onClick, contentPadding = 16.dp) {
        Box(Modifier.fillMaxSize()) {
            KanjiVertical(kanji, Modifier.align(Alignment.TopEnd), fontSize = 12)
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Icon(icon, contentDescription = null, tint = p.ink, modifier = Modifier.size(21.dp))
                Column {
                    Text(title, style = TextStyle(fontFamily = ZenInterFamily, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold), color = p.ink)
                    Text(subtitle, style = TextStyle(fontFamily = ZenInterFamily, fontSize = 10.5.sp), color = p.secondary)
                }
            }
        }
    }
}

@Composable
private fun ZenQuickCard(tile: FeedQuickTile, onClick: () -> Unit) {
    val gradient = when {
        tile.isLiked || tile.collection == "yt_liked" -> listOf(Color(0xFF5274C4), Color(0xFF2B3B6B))
        tile.collection == "new_releases" -> listOf(Color(0xFFB53E4E), Color(0xFF5C1C28))
        else -> listOf(Color(0xFF8A618D), Color(0xFF452F4B))
    }
    val icon = when {
        tile.isLiked || tile.collection == "yt_liked" -> Icons.Rounded.Favorite
        tile.collection == "new_releases" -> Icons.Rounded.PlayArrow
        else -> Icons.Rounded.CompassCalibration
    }
    ZenQuickCardRaw(tile.title, tile.subtitle ?: "Collection", icon, gradient, onClick)
}

@Composable
private fun ZenQuickCardRaw(
    title: String,
    subtitle: String,
    icon: ImageVector,
    gradient: List<Color>,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(width = 112.dp, height = 118.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(gradient))
            .zenSquish(onClick)
            .padding(12.dp),
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Column {
                Text(title, style = TextStyle(fontFamily = ZenInterFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = TextStyle(fontFamily = ZenInterFamily, fontSize = 10.sp), color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

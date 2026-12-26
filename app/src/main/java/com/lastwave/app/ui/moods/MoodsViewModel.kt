package com.lastwave.app.ui.moods

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lastwave.app.data.music.MoodGroup
import com.lastwave.app.data.music.MoodTile
import com.lastwave.app.data.music.MoodsRepository
import com.lastwave.app.ui.navigation.AppRouteNavigator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class MoodsUiState(
    val groups: List<MoodGroup> = emptyList(),
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    /** Label of the quick mood currently being turned into a queue, if any. */
    val playingMood: String? = null,
    val moodError: String? = null,
)

/** The five quick moods, always offered even when the catalog tiles differ. */
internal val QUICK_MOODS: List<Pair<String, String>> = listOf(
    "Sad" to "sad songs",
    "Party" to "party songs",
    "Workout" to "workout songs",
    "Chill" to "chill songs",
    "Romantic" to "romantic songs",
)

@HiltViewModel
internal class MoodsViewModel @Inject constructor(
    private val repository: MoodsRepository,
    private val navigator: AppRouteNavigator,
    private val searchRepository: com.lastwave.app.data.search.SearchRepository,
    private val musicPlayer: com.lastwave.app.playback.MusicPlayer,
) : ViewModel() {
    private val mutableState = MutableStateFlow(MoodsUiState())
    val state = mutableState.asStateFlow()
    private var loadJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            mutableState.value = MoodsUiState()
            try {
                mutableState.value = MoodsUiState(groups = repository.fetchGroups(), isLoading = false)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = MoodsUiState(isLoading = false, failed = true)
            }
        }
    }

    /**
     * Builds a playable queue for a quick mood from catalog search results
     * (labelled as such in the UI) and starts playback.
     */
    fun playMood(label: String, query: String) {
        if (mutableState.value.playingMood != null) return
        mutableState.value = mutableState.value.copy(playingMood = label, moodError = null)
        viewModelScope.launch {
            try {
                val tracks = searchRepository
                    .search(com.lastwave.app.data.search.SearchTab.TRACKS, query)
                    .filter { !it.videoId.isNullOrBlank() }
                    .take(30)
                    .map { item ->
                        com.lastwave.app.playback.PlayableTrack(
                            title = item.name,
                            artist = item.artist?.takeIf { it.isNotBlank() } ?: "Unknown artist",
                            artworkUrl = item.artworkUrl,
                            videoId = item.videoId,
                            durationMs = item.durationMs,
                            isExplicit = item.isExplicit,
                        )
                    }
                if (tracks.isEmpty()) {
                    mutableState.value = mutableState.value.copy(
                        playingMood = null,
                        moodError = "No $label songs found. Check your connection and try again.",
                    )
                } else {
                    musicPlayer.playQueue(tracks, sourceLabel = "$label mood")
                    mutableState.value = mutableState.value.copy(playingMood = null)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(
                    playingMood = null,
                    moodError = "Could not load $label songs. Check your connection and try again.",
                )
            }
        }
    }

    fun openAll() = navigator.navigateTo(MoodsRoutes.GROUPS)

    fun openTile(tile: MoodTile) = navigator.navigateTo(MoodsRoutes.category(tile))
}

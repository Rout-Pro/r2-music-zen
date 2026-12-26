package com.lastwave.app.ui.r2extra

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lastwave.app.data.local.SettingsPreferences
import com.lastwave.app.data.lossless.LosslessMusicApi
import com.lastwave.app.data.music.InnerTubeMusicApi
import com.lastwave.app.data.music.YouTubeMusicTrack
import com.lastwave.app.data.playlist.PlaylistRepository
import com.lastwave.app.data.playlist.SavedPlaylist
import com.lastwave.app.data.r2extra.R2ExtrasStore
import com.lastwave.app.data.r2extra.SmartAlarm
import com.lastwave.app.playback.MusicPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class R2ExtrasViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val musicPlayer: MusicPlayer,
    private val settingsPreferences: SettingsPreferences,
    private val playlistRepository: PlaylistRepository,
    private val innerTube: InnerTubeMusicApi,
) : ViewModel() {

    val playlists: StateFlow<List<SavedPlaylist>> = playlistRepository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Lyrics translation target: "hi", "en", or "" (app language). */
    val translationLanguage: StateFlow<String> = settingsPreferences.settings
        .map { it.translationLanguage }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    fun setLyricsLanguage(code: String) {
        viewModelScope.launch { settingsPreferences.setTranslationLanguage(code) }
    }

    /**
     * 320 kbps maps to the real 320k download tier. There is no exact
     * 128 kbps source tier in the download backends, so 128 uses the
     * data-saver tier (96 kbps HE-AAC) - labelled honestly in the UI.
     */
    fun setDownloadKbps(kbps: Int) {
        R2ExtrasStore.saveDownloadKbps(context, kbps)
        viewModelScope.launch {
            settingsPreferences.setDownloadQuality(
                if (kbps >= 320) LosslessMusicApi.QUALITY_MP3_320
                else LosslessMusicApi.QUALITY_DATA_SAVER,
            )
        }
    }

    // ---- Smart alarm song search ----

    private val _alarmSearchResults = MutableStateFlow<List<YouTubeMusicTrack>>(emptyList())
    val alarmSearchResults: StateFlow<List<YouTubeMusicTrack>> = _alarmSearchResults.asStateFlow()
    private val _alarmSearching = MutableStateFlow(false)
    val alarmSearching: StateFlow<Boolean> = _alarmSearching.asStateFlow()

    fun searchAlarmSong(query: String) {
        val q = query.trim()
        if (q.isEmpty()) {
            _alarmSearchResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            _alarmSearching.value = true
            _alarmSearchResults.value = runCatching {
                innerTube.searchSongs(q, limit = 6)
            }.getOrDefault(emptyList())
            _alarmSearching.value = false
        }
    }

    fun clearAlarmSearch() {
        _alarmSearchResults.value = emptyList()
    }

    fun saveAlarm(config: R2ExtrasStore.AlarmConfig) {
        R2ExtrasStore.saveAlarm(context, config)
        if (config.enabled) SmartAlarm.schedule(context) else SmartAlarm.cancel(context)
    }
}

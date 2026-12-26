package com.lastwave.app.data.r2extra

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Small durable store for the R2 Extras features (smart alarm, playlist
 * locks, download-quality choice). SharedPreferences on purpose: these are
 * read from a broadcast receiver and a navigation gate, where a DataStore
 * flow would need a coroutine and a warm process.
 */
object R2ExtrasStore {
    private const val PREFS = "r2_extras"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---- Smart alarm ----

    data class AlarmConfig(
        val enabled: Boolean = false,
        val hour: Int = 7,
        val minute: Int = 0,
        val repeatDaily: Boolean = true,
        val trackTitle: String = "",
        val trackArtist: String = "",
        val trackVideoId: String = "",
        val trackArtworkUrl: String = "",
        /** Playlist to wake up to instead of one song; 0 = single song. */
        val playlistId: Long = 0L,
        val playlistTitle: String = "",
    ) {
        val hasTrack: Boolean get() = trackTitle.isNotBlank()
        val hasPlaylist: Boolean get() = playlistId != 0L
    }

    fun alarm(context: Context): AlarmConfig {
        val p = prefs(context)
        return AlarmConfig(
            enabled = p.getBoolean("alarm_enabled", false),
            hour = p.getInt("alarm_hour", 7),
            minute = p.getInt("alarm_minute", 0),
            repeatDaily = p.getBoolean("alarm_repeat", true),
            trackTitle = p.getString("alarm_title", "").orEmpty(),
            trackArtist = p.getString("alarm_artist", "").orEmpty(),
            trackVideoId = p.getString("alarm_video_id", "").orEmpty(),
            trackArtworkUrl = p.getString("alarm_artwork", "").orEmpty(),
            playlistId = p.getLong("alarm_playlist_id", 0L),
            playlistTitle = p.getString("alarm_playlist_title", "").orEmpty(),
        )
    }

    fun saveAlarm(context: Context, config: AlarmConfig) {
        prefs(context).edit()
            .putBoolean("alarm_enabled", config.enabled)
            .putInt("alarm_hour", config.hour)
            .putInt("alarm_minute", config.minute)
            .putBoolean("alarm_repeat", config.repeatDaily)
            .putString("alarm_title", config.trackTitle)
            .putString("alarm_artist", config.trackArtist)
            .putString("alarm_video_id", config.trackVideoId)
            .putString("alarm_artwork", config.trackArtworkUrl)
            .putLong("alarm_playlist_id", config.playlistId)
            .putString("alarm_playlist_title", config.playlistTitle)
            .apply()
    }

    // ---- Download quality choice (kbps label the user picked) ----

    fun downloadKbps(context: Context): Int = prefs(context).getInt("download_kbps", 320)

    fun saveDownloadKbps(context: Context, kbps: Int) {
        prefs(context).edit().putInt("download_kbps", kbps).apply()
    }

    // ---- Playlist PIN locks (salted SHA-256, PIN itself never stored) ----

    private fun lockKey(playlistId: Long) = "playlist_lock_$playlistId"

    fun isPlaylistLocked(context: Context, playlistId: Long): Boolean =
        prefs(context).getString(lockKey(playlistId), null) != null

    fun setPlaylistPin(context: Context, playlistId: Long, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            .joinToString("") { "%02x".format(it) }
        prefs(context).edit()
            .putString(lockKey(playlistId), "$salt:${hash(salt, pin)}")
            .apply()
        sessionUnlocked.remove(playlistId)
    }

    fun removePlaylistPin(context: Context, playlistId: Long) {
        prefs(context).edit().remove(lockKey(playlistId)).apply()
        sessionUnlocked.remove(playlistId)
    }

    fun checkPlaylistPin(context: Context, playlistId: Long, pin: String): Boolean {
        val stored = prefs(context).getString(lockKey(playlistId), null) ?: return true
        val salt = stored.substringBefore(':')
        val expected = stored.substringAfter(':', "")
        val actual = hash(salt, pin)
        // Constant-time compare; PINs are short, do not leak timing.
        var diff = expected.length xor actual.length
        for (i in 0 until minOf(expected.length, actual.length)) {
            diff = diff or (expected[i].code xor actual[i].code)
        }
        return diff == 0
    }

    private fun hash(salt: String, pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest("$salt:$pin".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    /** Playlists unlocked since the app process started. */
    val sessionUnlocked: MutableSet<Long> = mutableSetOf()
}

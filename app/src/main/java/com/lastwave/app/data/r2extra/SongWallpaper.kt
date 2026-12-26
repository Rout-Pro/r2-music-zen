package com.lastwave.app.data.r2extra

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Song wallpaper: while music plays, the playing song's cover (blurred and
 * slightly darkened so home-screen icons stay readable) becomes the home
 * wallpaper, and changes with each track.
 *
 * Discipline so it never lags or drains battery:
 *  - off by default, only runs when the user turns it on;
 *  - updates on track change only (deduped by track key), debounced;
 *  - blur works on a downscaled copy, all off the main thread;
 *  - tracks without artwork keep the previous wallpaper;
 *  - every failure is swallowed - wallpaper is decoration, never a crash.
 *
 * Restore: the previous wallpaper is saved before the first change when
 * Android lets the app read it. When it cannot be read (common on newer
 * Android), turning the toggle off or stopping playback clears back to the
 * system default wallpaper instead - the settings text says so plainly.
 * Music off gives the old wallpaper back: stop/dismiss/service teardown
 * restores immediately, pause restores after a short grace so a brief
 * pause or track skip does not flicker the wallpaper. "Wallpaper is ours"
 * is persisted, so even if the process dies mid-song the next stop can
 * still restore - and the saved original is never overwritten by a song
 * wallpaper.
 */
object SongWallpaper {
    private const val PREFS = "r2_extras"
    private const val KEY_ENABLED = "song_wallpaper_enabled"
    private const val KEY_SAVED_ORIGINAL = "song_wallpaper_saved_original"
    private const val KEY_WALLPAPER_OURS = "song_wallpaper_is_ours"
    private const val PAUSE_RESTORE_GRACE_MS = 10_000L
    private const val ORIGINAL_FILE = "wallpaper_original.jpg"
    private const val ORIGINAL_LOCK_FILE = "wallpaper_original_lock.jpg"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var applyJob: Job? = null
    private var restoreJob: Job? = null

    @Volatile private var lastAppliedTrackKey: String? = null

    fun isEnabled(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (!enabled) {
            lastAppliedTrackKey = null
            applyJob?.cancel()
            restoreJob?.cancel()
            restore(context)
        }
    }

    /**
     * Called from the playback service whenever state/artwork publishes.
     * Cheap when nothing changed: one preference read and a string compare.
     */
    fun onArtwork(context: Context, trackKey: String, artwork: Bitmap?, isPlaying: Boolean) {
        if (!isPlaying) {
            // Paused (or notification dismissed into pause): music is off,
            // so the user's own wallpaper comes back after a short grace.
            onPlaybackPaused(context)
            return
        }
        restoreJob?.cancel()
        if (artwork == null || trackKey.isBlank()) return
        if (trackKey == lastAppliedTrackKey) return
        if (!isEnabled(context)) return
        lastAppliedTrackKey = trackKey
        val appContext = context.applicationContext
        val source = runCatching {
            artwork.copy(Bitmap.Config.ARGB_8888, false)
        }.getOrNull() ?: return
        applyJob?.cancel()
        applyJob = scope.launch {
            // Debounce rapid skips: only the song that settles gets applied.
            delay(600L)
            runCatching { applyWallpaper(appContext, source) }
                .onFailure { android.util.Log.w("SongWallpaper", "Apply failed", it) }
            source.recycle()
        }
    }

    /**
     * Paused: restore after a grace period. Resuming inside the grace
     * cancels it (onArtwork), so brief pauses never flicker. A pending
     * apply is dropped - a paused song must not set the wallpaper.
     */
    fun onPlaybackPaused(context: Context) {
        applyJob?.cancel()
        if (!isWallpaperOurs(context)) return
        if (restoreJob?.isActive == true) return
        val appContext = context.applicationContext
        restoreJob = scope.launch {
            delay(PAUSE_RESTORE_GRACE_MS)
            lastAppliedTrackKey = null
            restore(appContext)
        }
    }

    /** Playback fully stopped (queue cleared): give the old wallpaper back now. */
    fun onPlaybackStopped(context: Context) {
        lastAppliedTrackKey = null
        applyJob?.cancel()
        restoreJob?.cancel()
        restore(context)
    }

    /** Service torn down / app closed while our wallpaper is up: restore now. */
    fun onServiceDestroyed(context: Context) = onPlaybackStopped(context)

    private fun isWallpaperOurs(context: Context): Boolean =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_WALLPAPER_OURS, false)

    private fun setWallpaperOurs(context: Context, ours: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_WALLPAPER_OURS, ours).apply()
    }

    private fun applyWallpaper(context: Context, artwork: Bitmap) {
        val wm = WallpaperManager.getInstance(context) ?: return
        saveOriginalOnce(context, wm)

        val metrics = context.resources.displayMetrics
        val screenW = metrics.widthPixels.coerceIn(360, 1440)
        val screenH = metrics.heightPixels.coerceIn(640, 3200)

        // Blur on a small copy, then stretch-crop to the screen: the blur
        // hides the upscale completely and keeps this fast on any phone.
        val smallW = 270
        val smallH = (smallW.toLong() * screenH / screenW).toInt().coerceIn(270, 720)
        val cropped = centerCrop(artwork, smallW, smallH)
        val blurred = boxBlur(cropped, radius = 18, passes = 3)
        if (blurred !== cropped) cropped.recycle()

        val output = Bitmap.createBitmap(screenW, screenH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawBitmap(
            blurred,
            Rect(0, 0, blurred.width, blurred.height),
            Rect(0, 0, screenW, screenH),
            Paint(Paint.FILTER_BITMAP_FLAG),
        )
        blurred.recycle()
        // Slight darken so white icon labels stay readable on bright covers.
        canvas.drawColor(Color.argb(64, 0, 0, 0))

        wm.setBitmap(output, null, true, WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK)
        output.recycle()
        setWallpaperOurs(context, true)
    }

    private fun saveOriginalOnce(context: Context, wm: WallpaperManager) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Never save over the original while a song wallpaper is up: what
        // Android would hand back then is our own blurred cover.
        if (prefs.getBoolean(KEY_WALLPAPER_OURS, false)) return
        if (prefs.getBoolean(KEY_SAVED_ORIGINAL, false)) return
        // Mark first: even when Android refuses to share the current
        // wallpaper, we must not retry (and re-save our own) every track.
        prefs.edit().putBoolean(KEY_SAVED_ORIGINAL, true).apply()
        runCatching {
            val drawable = wm.drawable ?: return
            val bitmap = drawable.toBitmap()
            File(context.filesDir, ORIGINAL_FILE).outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            // Lock-screen original, when Android shares it (separate file:
            // home and lock wallpapers are often different pictures).
            runCatching {
                wm.getWallpaperFile(WallpaperManager.FLAG_LOCK)?.use { pfd ->
                    val lockBitmap = BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor)
                    if (lockBitmap != null) {
                        File(context.filesDir, ORIGINAL_LOCK_FILE).outputStream().use { out ->
                            lockBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                        }
                        lockBitmap.recycle()
                    }
                }
            }
        }.onFailure {
            android.util.Log.w("SongWallpaper", "Original wallpaper not readable", it)
        }
    }

    private fun restore(context: Context) {
        if (!isWallpaperOurs(context)) return
        setWallpaperOurs(context, false)
        val appContext = context.applicationContext
        scope.launch {
            runCatching {
                val wm = WallpaperManager.getInstance(appContext) ?: return@launch
                val saved = File(appContext.filesDir, ORIGINAL_FILE)
                val bitmap = if (saved.exists()) {
                    BitmapFactory.decodeFile(saved.absolutePath)
                } else {
                    null
                }
                if (bitmap != null) {
                    wm.setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
                    bitmap.recycle()
                } else {
                    // Original could not be read earlier; back to default.
                    wm.clear(WallpaperManager.FLAG_SYSTEM)
                }
                val lockSaved = File(appContext.filesDir, ORIGINAL_LOCK_FILE)
                val lockBitmap = if (lockSaved.exists()) {
                    BitmapFactory.decodeFile(lockSaved.absolutePath)
                } else {
                    null
                }
                if (lockBitmap != null) {
                    wm.setBitmap(lockBitmap, null, true, WallpaperManager.FLAG_LOCK)
                    lockBitmap.recycle()
                } else {
                    wm.clear(WallpaperManager.FLAG_LOCK)
                }
                lockSaved.delete()
                appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .edit().remove(KEY_SAVED_ORIGINAL).apply()
                saved.delete()
            }.onFailure {
                android.util.Log.w("SongWallpaper", "Restore failed", it)
            }
        }
    }

    private fun centerCrop(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val scale = maxOf(
            targetW.toFloat() / source.width,
            targetH.toFloat() / source.height,
        )
        val scaledW = (source.width * scale).toInt().coerceAtLeast(targetW)
        val scaledH = (source.height * scale).toInt().coerceAtLeast(targetH)
        val scaled = Bitmap.createScaledBitmap(source, scaledW, scaledH, true)
        val x = (scaledW - targetW) / 2
        val y = (scaledH - targetH) / 2
        val cropped = Bitmap.createBitmap(scaled, x, y, targetW, targetH)
        if (cropped !== scaled) scaled.recycle()
        return cropped
    }

    /** Simple separable box blur; radius in pixels on the small copy. */
    private fun boxBlur(source: Bitmap, radius: Int, passes: Int): Bitmap {
        val w = source.width
        val h = source.height
        var pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)
        repeat(passes) {
            pixels = blurPass(pixels, w, h, radius, horizontal = true)
            pixels = blurPass(pixels, w, h, radius, horizontal = false)
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    private fun blurPass(
        src: IntArray,
        w: Int,
        h: Int,
        radius: Int,
        horizontal: Boolean,
    ): IntArray {
        val dst = IntArray(src.size)
        val window = radius * 2 + 1
        for (y in 0 until h) {
            for (x in 0 until w) {
                var r = 0
                var g = 0
                var b = 0
                for (k in -radius..radius) {
                    val sx = if (horizontal) (x + k).coerceIn(0, w - 1) else x
                    val sy = if (horizontal) y else (y + k).coerceIn(0, h - 1)
                    val pixel = src[sy * w + sx]
                    r += Color.red(pixel)
                    g += Color.green(pixel)
                    b += Color.blue(pixel)
                }
                dst[y * w + x] = Color.rgb(r / window, g / window, b / window)
            }
        }
        return dst
    }
}

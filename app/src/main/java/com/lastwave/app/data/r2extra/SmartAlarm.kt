package com.lastwave.app.data.r2extra

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.lastwave.app.MainShellActivity
import com.lastwave.app.R
import com.lastwave.app.data.playlist.PlaylistRepository
import com.lastwave.app.playback.MusicPlayer
import com.lastwave.app.playback.PlayableTrack
import com.lastwave.app.playback.toPlayableTrack
import dagger.hilt.android.AndroidEntryPoint
import java.util.Calendar
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Smart alarm: wake up to a chosen song or playlist, volume rising gently
 * over about a minute instead of blasting at full volume.
 *
 * Scheduling uses an exact alarm (SCHEDULE_EXACT_ALARM, granted by the user
 * in system settings on Android 12+). Without that grant we fall back to
 * setAlarmClock, which is also exact and needs no permission, so the alarm
 * still fires - the UI tells the user which path is active.
 */
object SmartAlarm {
    const val ACTION_FIRE = "com.lastwave.app.r2extra.ALARM_FIRE"
    const val ACTION_STOP = "com.lastwave.app.r2extra.ALARM_STOP"
    private const val REQUEST_CODE = 7311
    const val NOTIFICATION_ID = 7312
    private const val CHANNEL_ID = "r2_smart_alarm"

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return am.canScheduleExactAlarms()
    }

    /** Next fire time for [config] strictly after now. */
    fun nextTriggerMs(config: R2ExtrasStore.AlarmConfig, nowMs: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, config.hour)
            set(Calendar.MINUTE, config.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMs) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    fun schedule(context: Context) {
        val config = R2ExtrasStore.alarm(context)
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = pendingIntent(context)
        if (!config.enabled || (!config.hasTrack && !config.hasPlaylist)) {
            am.cancel(pending)
            return
        }
        val triggerAt = nextTriggerMs(config)
        if (canScheduleExact(context)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } else {
            // Exact too, and exempt from the exact-alarm permission.
            val show = PendingIntent.getActivity(
                context,
                REQUEST_CODE + 1,
                Intent(context, MainShellActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, show), pending)
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, SmartAlarmReceiver::class.java).setAction(ACTION_FIRE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    internal fun showAlarmNotification(context: Context, title: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Smart alarm", NotificationManager.IMPORTANCE_HIGH)
                    .apply {
                        description = "Wake-up song alarm"
                        setSound(null, null)
                        enableVibration(true)
                    },
            )
        }
        val open = PendingIntent.getActivity(
            context,
            REQUEST_CODE + 2,
            Intent(context, MainShellActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE + 3,
            Intent(context, SmartAlarmReceiver::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION") Notification.Builder(context)
        }
        nm.notify(
            NOTIFICATION_ID,
            builder
                .setSmallIcon(R.drawable.ic_launcher_logo)
                .setContentTitle("R2 Music alarm")
                .setContentText(title)
                .setContentIntent(open)
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(
                    Notification.Action.Builder(
                        android.R.drawable.ic_media_pause, "Stop alarm", stop,
                    ).build(),
                )
                .build(),
        )
    }

    internal fun cancelAlarmNotification(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
    }
}

@AndroidEntryPoint
class SmartAlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var musicPlayer: MusicPlayer
    @Inject lateinit var playlistRepository: PlaylistRepository

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            SmartAlarm.ACTION_STOP -> {
                rampHandler.removeCallbacksAndMessages(null)
                musicPlayer.pause()
                musicPlayer.setAppVolume(volumeBeforeAlarm)
                SmartAlarm.cancelAlarmNotification(context)
            }
            Intent.ACTION_BOOT_COMPLETED -> SmartAlarm.schedule(context)
            else -> fire(context)
        }
    }

    private fun fire(context: Context) {
        val config = R2ExtrasStore.alarm(context)
        if (!config.enabled) return
        // Book tomorrow first, so a crash below cannot lose the alarm.
        if (config.repeatDaily) {
            SmartAlarm.schedule(context)
        } else {
            R2ExtrasStore.saveAlarm(context, config.copy(enabled = false))
        }
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            try {
                volumeBeforeAlarm = musicPlayer.state.value.appVolume
                // Start quiet, rise to the user's normal volume over ~60 s.
                musicPlayer.setAppVolume(0.08f)
                if (config.hasPlaylist) {
                    val playlist = playlistRepository.getById(config.playlistId)
                    val tracks = playlist?.tracks?.map { it.toPlayableTrack() }.orEmpty()
                    if (tracks.isNotEmpty()) {
                        musicPlayer.playQueue(
                            tracks = tracks,
                            startIndex = 0,
                            sourceLabel = "Smart alarm",
                        )
                        SmartAlarm.showAlarmNotification(
                            context,
                            "Playing ${config.playlistTitle.ifBlank { playlist?.title ?: "your playlist" }}",
                        )
                    } else {
                        playSingleSong(context, config)
                    }
                } else {
                    playSingleSong(context, config)
                }
                rampVolume()
            } catch (e: Exception) {
                android.util.Log.w("SmartAlarm", "Alarm playback failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    private fun playSingleSong(context: Context, config: R2ExtrasStore.AlarmConfig) {
        if (!config.hasTrack) return
        musicPlayer.play(
            track = PlayableTrack(
                title = config.trackTitle,
                artist = config.trackArtist,
                artworkUrl = config.trackArtworkUrl.ifBlank { null },
                videoId = config.trackVideoId.ifBlank { null },
            ),
            sourceLabel = "Smart alarm",
            startRadio = false,
        )
        SmartAlarm.showAlarmNotification(context, "Playing ${config.trackTitle}")
    }

    private fun rampVolume() {
        rampHandler.removeCallbacksAndMessages(null)
        val target = volumeBeforeAlarm.coerceIn(0.3f, 1f)
        var step = 0
        val steps = 30
        val runnable = object : Runnable {
            override fun run() {
                step++
                val fraction = step.toFloat() / steps
                musicPlayer.setAppVolume(0.08f + (target - 0.08f) * fraction)
                if (step < steps) rampHandler.postDelayed(this, 2_000L)
            }
        }
        rampHandler.postDelayed(runnable, 2_000L)
    }

    companion object {
        private val rampHandler = Handler(Looper.getMainLooper())

        @Volatile private var volumeBeforeAlarm: Float = 1f
    }
}

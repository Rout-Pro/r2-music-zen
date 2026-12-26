package com.lastwave.app.ui.ringtone

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Ringtone cutter: trims a user-picked local/downloaded audio file by copying
 * the encoded samples in the chosen range (no re-encode), then saves the clip
 * into the MediaStore ringtones collection. MP3 frames are concatenated raw;
 * AAC is remuxed into an M4A container. Other formats get a clear error.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RingtoneCutterSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedName by remember { mutableStateOf<String?>(null) }
    var durationSec by remember { mutableFloatStateOf(0f) }
    var startSec by remember { mutableFloatStateOf(0f) }
    var lengthSec by remember { mutableFloatStateOf(30f) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var savedUri by remember { mutableStateOf<Uri?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        pickedUri = uri
        savedUri = null
        message = null
        scope.launch {
            val info = withContext(Dispatchers.IO) { readAudioInfo(context, uri) }
            pickedName = info.first
            durationSec = info.second
            startSec = 0f
            lengthSec = if (info.second > 0f) info.second.coerceIn(5f, 30f) else 30f
            if (info.second <= 0f) {
                message = "Could not read this file's duration. Try another audio file."
            }
        }
    }

    val maxStart = (durationSec - 5f).coerceAtLeast(0f)
    val effectiveLength = lengthSec.coerceAtMost((durationSec - startSec).coerceAtLeast(0f))

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Ringtone Cutter", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "Pick a local or downloaded MP3 or AAC/M4A file, choose the best part, " +
                    "and save it as a ringtone. Other formats are not supported yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = { runCatching { picker.launch(arrayOf("audio/*")) }
                    .onFailure { message = "No file picker is available on this device." } },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (pickedUri == null) "Choose audio file" else "Choose a different file") }

            if (pickedUri != null) {
                Text(
                    pickedName ?: "Selected audio",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                if (durationSec > 0f) {
                    Text(
                        "Duration ${formatSeconds(durationSec)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("Start at ${formatSeconds(startSec)}", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = startSec.coerceIn(0f, maxStart),
                        onValueChange = { startSec = it },
                        valueRange = 0f..maxStart.coerceAtLeast(0.1f),
                        enabled = !busy && maxStart > 0f,
                    )
                    Text("Length ${effectiveLength.roundToInt()} seconds", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = lengthSec.coerceIn(5f, 40f),
                        onValueChange = { lengthSec = it },
                        valueRange = 5f..40f,
                        steps = 34,
                        enabled = !busy,
                    )
                }
            }

            message?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }

            if (busy) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text("Creating ringtone…", style = MaterialTheme.typography.bodyMedium)
                }
            }

            Button(
                onClick = {
                    val uri = pickedUri ?: return@Button
                    busy = true
                    message = null
                    scope.launch {
                        try {
                            val name = (pickedName ?: "Ringtone").substringBeforeLast('.')
                                .ifBlank { "Ringtone" } + " (R2 Music)"
                            savedUri = withContext(Dispatchers.IO) {
                                trimToRingtone(context, uri, name, startSec, effectiveLength)
                            }
                            message = null
                            Toast.makeText(context, "Ringtone saved", Toast.LENGTH_SHORT).show()
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (error: Exception) {
                            message = error.message ?: "Could not create the ringtone from this file."
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = !busy && pickedUri != null && durationSec >= 5f && effectiveLength >= 5f,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Create ringtone") }

            if (savedUri != null) {
                Text(
                    "Saved to your ringtones.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Button(
                    onClick = {
                        val uri = savedUri ?: return@Button
                        if (Settings.System.canWrite(context)) {
                            runCatching {
                                RingtoneManager.setActualDefaultRingtoneUri(
                                    context, RingtoneManager.TYPE_RINGTONE, uri,
                                )
                            }.onSuccess {
                                Toast.makeText(context, "Ringtone set", Toast.LENGTH_SHORT).show()
                            }.onFailure {
                                message = "Saved, but Android would not set it automatically. " +
                                    "Pick it in Settings → Sound → Phone ringtone."
                            }
                        } else {
                            message = "Allow R2 Music to modify system settings, then tap " +
                                "\"Set as ringtone\" again."
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                        Uri.parse("package:${context.packageName}"),
                                    ),
                                )
                            }.onFailure {
                                message = "Saved. Pick it in Settings → Sound → Phone ringtone."
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Set as ringtone") }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

private fun formatSeconds(seconds: Float): String {
    val total = seconds.roundToInt().coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}

private fun readAudioInfo(context: Context, uri: Uri): Pair<String?, Float> {
    val name = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()
    val durationMs = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull() ?: 0L
    return name to (durationMs / 1000f)
}

private fun trimToRingtone(
    context: Context,
    source: Uri,
    displayName: String,
    startSec: Float,
    lengthSec: Float,
): Uri {
    val extractor = MediaExtractor()
    var muxer: MediaMuxer? = null
    val temp = File.createTempFile("ringtone-", ".tmp", context.cacheDir)
    try {
        extractor.setDataSource(context, source, null)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val candidate = extractor.getTrackFormat(i)
            val mime = candidate.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = candidate
                break
            }
        }
        val audioFormat = format ?: throw IllegalArgumentException("No audio track found in this file.")
        val mime = audioFormat.getString(MediaFormat.KEY_MIME).orEmpty()
        val isMp3 = mime == "audio/mpeg"
        val isAac = mime == "audio/mp4a-latm"
        if (!isMp3 && !isAac) {
            throw IllegalArgumentException(
                "Unsupported format ($mime). Please pick an MP3 or AAC/M4A file.",
            )
        }
        extractor.selectTrack(trackIndex)
        val startUs = (startSec * 1_000_000f).toLong()
        val endUs = startUs + (lengthSec * 1_000_000f).toLong()
        extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

        val buffer = ByteBuffer.allocate(512 * 1024)
        var samples = 0
        if (isAac) {
            muxer = MediaMuxer(temp.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outTrack = muxer.addTrack(audioFormat)
            muxer.start()
            val info = android.media.MediaCodec.BufferInfo()
            while (true) {
                val sampleTime = extractor.sampleTime
                if (sampleTime < 0 || sampleTime > endUs) break
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                val pts = sampleTime - startUs
                if (pts >= 0) {
                    info.set(
                        0, size, pts,
                        if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
                            android.media.MediaCodec.BUFFER_FLAG_KEY_FRAME
                        } else {
                            0
                        },
                    )
                    muxer.writeSampleData(outTrack, buffer, info)
                    samples++
                }
                if (!extractor.advance()) break
            }
            muxer.stop()
        } else {
            temp.outputStream().use { out ->
                while (true) {
                    val sampleTime = extractor.sampleTime
                    if (sampleTime < 0 || sampleTime > endUs) break
                    buffer.clear()
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) break
                    if (sampleTime >= startUs - 1_000_000L) {
                        out.write(buffer.array(), 0, size)
                        samples++
                    }
                    if (!extractor.advance()) break
                }
            }
        }
        if (samples == 0 || temp.length() == 0L) {
            throw IllegalArgumentException("No audio found in the selected range. Try a different start point.")
        }
        return insertRingtone(
            context, temp, displayName,
            extension = if (isAac) "m4a" else "mp3",
            mimeType = if (isAac) "audio/mp4" else "audio/mpeg",
        )
    } finally {
        runCatching { muxer?.release() }
        runCatching { extractor.release() }
        runCatching { temp.delete() }
    }
}

private fun insertRingtone(
    context: Context,
    file: File,
    displayName: String,
    extension: String,
    mimeType: String,
): Uri {
    val resolver = context.contentResolver
    val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    } else {
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    }
    val values = ContentValues().apply {
        put(MediaStore.Audio.Media.DISPLAY_NAME, "$displayName.$extension")
        put(MediaStore.Audio.Media.TITLE, displayName)
        put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
        put(MediaStore.Audio.Media.IS_RINGTONE, 1)
        put(MediaStore.Audio.Media.IS_MUSIC, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            put(MediaStore.Audio.Media.RELATIVE_PATH, "Ringtones")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
    }
    val uri = resolver.insert(collection, values)
        ?: throw IllegalStateException("Android would not save the ringtone.")
    try {
        val output = resolver.openOutputStream(uri)
            ?: throw IllegalStateException("Android would not save the ringtone.")
        output.use { out -> file.inputStream().use { it.copyTo(out) } }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) },
                null, null,
            )
        }
    } catch (error: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        throw error
    }
    return uri
}

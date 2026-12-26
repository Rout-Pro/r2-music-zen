package com.lastwave.app.ui.r2extra

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Permanent download link; always serves the newest R2 Music release. */
const val R2_MUSIC_PERMANENT_LINK =
    "https://github.com/Rout-Pro/r2-music-zen/releases/download/store/R2MusicZen-arm64.apk"

/**
 * Share R2 Music with a friend, two clearly labelled ways:
 *  (a) the APK file itself - the receiver can install it directly;
 *  (b) the permanent download link as text.
 */
@Composable
fun ShareR2MusicDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var preparing by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share R2 Music") },
        text = {
            Column {
                Text(
                    "Send the app to a friend. The APK file installs directly; " +
                        "the link always downloads the newest version.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (preparing) return@Button
                        preparing = true
                        scope.launch {
                            val ok = shareApkFile(context)
                            preparing = false
                            if (ok) onDismiss()
                        }
                    },
                    enabled = !preparing,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (preparing) "Preparing APK file..." else "Share APK file (install directly)")
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        shareLinkText(context)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Share download link")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    R2_MUSIC_PERMANENT_LINK,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        },
    )
}

/**
 * Copies the installed APK into cache and shares it as a file, so WhatsApp
 * (or any app) sends the real installer. Returns false with a clear toast
 * when the copy cannot be made - never a silent failure.
 */
private suspend fun shareApkFile(context: Context): Boolean = withContext(Dispatchers.IO) {
    try {
        val source = File(context.applicationInfo.sourceDir)
        if (!source.exists() || source.length() == 0L) {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    "APK file not found on this phone. Share the download link instead.",
                    Toast.LENGTH_LONG,
                ).show()
            }
            return@withContext false
        }
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val target = File(dir, "R2Music.apk")
        // Reuse the copy when it already matches the installed APK.
        if (!target.exists() || target.length() != source.length()) {
            source.inputStream().use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
        if (target.length() != source.length()) {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    "APK copy was incomplete (storage full?). Share the download link instead.",
                    Toast.LENGTH_LONG,
                ).show()
            }
            return@withContext false
        }
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            target,
        )
        val sizeMb = target.length() / (1024.0 * 1024.0)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.android.package-archive"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                "R2 Music app - install this APK file to use it. " +
                    "If the file does not send, download here: $R2_MUSIC_PERMANENT_LINK",
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        withContext(Dispatchers.Main) {
            Toast.makeText(
                context,
                "APK is %.0f MB - it may take a while to send on slow internet.".format(sizeMb),
                Toast.LENGTH_LONG,
            ).show()
            context.startActivity(
                Intent.createChooser(intent, "Share R2 Music APK")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        true
    } catch (e: Exception) {
        withContext(Dispatchers.Main) {
            Toast.makeText(
                context,
                "Could not share the APK file. Share the download link instead.",
                Toast.LENGTH_LONG,
            ).show()
        }
        false
    }
}

private fun shareLinkText(context: Context) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "R2 Music")
        putExtra(
            Intent.EXTRA_TEXT,
            "Download R2 Music (free music app) from here:\n$R2_MUSIC_PERMANENT_LINK",
        )
    }
    context.startActivity(
        Intent.createChooser(intent, "Share R2 Music link")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}

package com.lastwave.app.ui.common

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Builds a shareable poster for a song (artwork when available, gradient
 * otherwise) and opens the system share sheet with it. Runs off the UI thread;
 * failures surface as a toast instead of crashing the menu.
 */
internal fun shareSongCard(context: Context, title: String, artist: String, artworkUrl: String?) {
    val appContext = context.applicationContext
    CoroutineScope(Dispatchers.IO).launch {
        try {
            val bitmap = renderSongCard(appContext, title, artist, artworkUrl)
            val dir = File(appContext.cacheDir, "shared").apply { mkdirs() }
            val file = File(dir, "song-card-${System.currentTimeMillis()}.png")
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.provider", file)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "$title — $artist • R2 Music")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, "Share song card").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) { appContext.startActivity(chooser) }
        } catch (_: Exception) {
            withContext(Dispatchers.Main) {
                Toast.makeText(appContext, "Could not create the song card", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

private fun renderSongCard(context: Context, title: String, artist: String, artworkUrl: String?): Bitmap {
    val width = 1080
    val height = 1350
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val background = Paint().apply {
        shader = LinearGradient(
            0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(Color.rgb(24, 18, 38), Color.rgb(92, 32, 72), Color.rgb(196, 64, 48)),
            null, Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), background)

    val margin = 72f
    val artSize = width - margin * 2
    val artRect = RectF(margin, margin, margin + artSize, margin + artSize)
    val artwork = artworkUrl?.takeIf { it.isNotBlank() }?.let { loadArtwork(context, it) }
    if (artwork != null) {
        val side = minOf(artwork.width, artwork.height)
        val src = Rect(
            (artwork.width - side) / 2, (artwork.height - side) / 2,
            (artwork.width + side) / 2, (artwork.height + side) / 2,
        )
        canvas.save()
        val clip = android.graphics.Path().apply {
            addRoundRect(artRect, 48f, 48f, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clip)
        canvas.drawBitmap(artwork, src, artRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
    } else {
        val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(70, 255, 255, 255) }
        canvas.drawCircle(width / 2f, margin + artSize / 2, artSize / 3f, disc)
        val note = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 260f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        canvas.drawText("♪", width / 2f, margin + artSize / 2 + 92f, note)
    }

    var y = margin + artSize + 56f
    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 64f
        typeface = Typeface.DEFAULT_BOLD
    }
    val titleLayout = StaticLayout.Builder
        .obtain(title.ifBlank { "Unknown title" }, 0, title.ifBlank { "Unknown title" }.length, titlePaint, (width - margin * 2).toInt())
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setMaxLines(2)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()
    canvas.save()
    canvas.translate(margin, y)
    titleLayout.draw(canvas)
    canvas.restore()
    y += titleLayout.height + 24f

    val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(220, 255, 255, 255)
        textSize = 44f
    }
    val artistText = artist.ifBlank { "Unknown artist" }
    val artistLayout = StaticLayout.Builder
        .obtain(artistText, 0, artistText.length, artistPaint, (width - margin * 2).toInt())
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setMaxLines(1)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()
    canvas.save()
    canvas.translate(margin, y)
    artistLayout.draw(canvas)
    canvas.restore()

    val brand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 40f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        letterSpacing = 0.18f
    }
    canvas.drawText("R2 MUSIC", width / 2f, height - 64f, brand)
    return bitmap
}

private fun loadArtwork(context: Context, url: String): Bitmap? = runCatching {
    when {
        url.startsWith("http://") || url.startsWith("https://") -> {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                instanceFollowRedirects = true
            }
            try {
                connection.inputStream.use { BitmapFactory.decodeStream(it) }
            } finally {
                connection.disconnect()
            }
        }
        url.startsWith("content://") ->
            context.contentResolver.openInputStream(Uri.parse(url))?.use { BitmapFactory.decodeStream(it) }
        else -> null
    }
}.getOrNull()

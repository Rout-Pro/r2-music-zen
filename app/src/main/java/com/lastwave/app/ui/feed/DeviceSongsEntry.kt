package com.lastwave.app.ui.feed

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lastwave.app.R

// Light-blue accent for on-device entries, so they read as "works offline"
// next to the online shelves without borrowing the theme accent.
private val DeviceAccent = Color(0xFF8ED8FF)
private val OnDeviceAccent = Color(0xFF0B2A3C)

/**
 * Quick-access entry to the songs stored on this phone. Same card anatomy as
 * the Library hero cards (dark container, icon tile, title + subtitle), with
 * the light-blue device accent.
 */
@Composable
internal fun DeviceSongsCard(
    songCount: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
) {
    DeviceEntryCard(
        title = stringResource(R.string.feed_device_songs),
        subtitle = when {
            songCount == null -> stringResource(R.string.feed_device_songs_sub)
            songCount > 0 -> stringResource(R.string.feed_device_songs_count, songCount)
            else -> stringResource(R.string.feed_device_songs_empty_sub)
        },
        icon = Icons.Rounded.LibraryMusic,
        onClick = onClick,
        modifier = modifier,
        prominent = prominent,
    )
}

/** Offline-first home: banner first, then the entries that work without a network. */
@Composable
internal fun OfflineFeedContent(
    deviceSongCount: Int?,
    onOpenDeviceSongs: () -> Unit,
    onOpenDownloads: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DeviceEntryCard(
            title = stringResource(R.string.feed_offline_title),
            subtitle = if (deviceSongCount != null && deviceSongCount > 0) {
                stringResource(R.string.feed_offline_sub_count, deviceSongCount)
            } else {
                stringResource(R.string.feed_offline_sub)
            },
            icon = Icons.Rounded.CloudOff,
            onClick = null,
            prominent = true,
        )
        DeviceSongsCard(
            songCount = deviceSongCount,
            onClick = onOpenDeviceSongs,
            prominent = true,
        )
        DeviceEntryCard(
            title = stringResource(R.string.feed_downloads),
            subtitle = stringResource(R.string.feed_downloads_sub),
            icon = Icons.Rounded.Download,
            onClick = onOpenDownloads,
            prominent = true,
        )
    }
}

@Composable
private fun DeviceEntryCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier.clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                            onClick()
                        }
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 16.dp, vertical = if (prominent) 16.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DeviceAccent,
                modifier = Modifier.size(if (prominent) 56.dp else 48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = OnDeviceAccent,
                        modifier = Modifier.size(if (prominent) 28.dp else 24.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = if (prominent) {
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onClick != null) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

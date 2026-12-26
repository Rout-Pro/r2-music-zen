package com.lastwave.app.ui.feed

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lastwave.app.ui.theme.LocalZenStyle
import com.lastwave.app.ui.theme.zenPalette

/**
 * Zen Bento Grid (Gemini spec): 2x2 opaque rounded cards (28dp) above the
 * existing feed. Press squishes to 0.96 with a spring. Content stays opaque;
 * liquid glass belongs to floating chrome only.
 */
@Composable
fun ZenBentoGrid(
    chartsCount: Int,
    deviceSongCount: Int,
    likedCount: Int,
    onPlayDailyZen: () -> Unit,
    onPlayCharts: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenFavorites: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ZenBentoCard(
                title = "Daily Zen",
                subtitle = "Morning Ink Mix",
                detail = "Tap to play",
                icon = Icons.Rounded.PlayArrow,
                accentFilled = true,
                showEnso = true,
                onClick = onPlayDailyZen,
                modifier = Modifier.weight(1f),
            )
            ZenBentoCard(
                title = "Charts",
                subtitle = "Top 50",
                detail = if (chartsCount > 0) "$chartsCount songs" else "Loading charts",
                icon = Icons.Rounded.TrendingUp,
                onClick = onPlayCharts,
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ZenBentoCard(
                title = "Library",
                subtitle = "Device songs",
                detail = "$deviceSongCount songs",
                icon = Icons.Rounded.LibraryMusic,
                onClick = onOpenLibrary,
                modifier = Modifier.weight(1f),
            )
            ZenBentoCard(
                title = "Favorites",
                subtitle = "Liked songs",
                detail = if (likedCount > 0) "$likedCount liked" else "Sign in to sync likes",
                icon = Icons.Rounded.Favorite,
                onClick = onOpenFavorites,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
private fun ZenBentoCard(
    title: String,
    subtitle: String,
    detail: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentFilled: Boolean = false,
    showEnso: Boolean = false,
) {
    val palette = zenPalette(LocalZenStyle.current)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "zenBentoSquish",
    )
    Box(
        modifier = modifier
            .height(132.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(16.dp),
    ) {
        if (showEnso) {
            Canvas(Modifier.size(84.dp).align(Alignment.BottomEnd)) {
                drawArc(
                    color = palette.ink.copy(alpha = 0.16f),
                    startAngle = -38f,
                    sweepAngle = 292f,
                    useCenter = false,
                    size = Size(size.width, size.height),
                    style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
        Column(Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.size(40.dp).clip(CircleShape)
                    .background(
                        if (accentFilled) palette.accent
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = title,
                    tint = if (accentFilled) MaterialTheme.colorScheme.onPrimary else palette.accent,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(detail, style = MaterialTheme.typography.bodySmall,
                color = palette.accent, fontWeight = FontWeight.SemiBold)
        }
    }
}

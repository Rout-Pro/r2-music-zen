package com.lastwave.app.ui.zen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lastwave.app.ui.stats.ListeningStatsViewModel
import com.lastwave.app.ui.stats.StatsTimeRange
import com.lastwave.app.ui.theme.ZenInterFamily
import com.lastwave.app.ui.theme.zenColors

/**
 * Preview Stats tab on real listening data: Week/Month/Year/Wrapped
 * segmented, total listening hero + line chart, Wrapped banner,
 * top tracks leaderboard. Wrapped opens the real Wrapped story.
 */
@Composable
fun ZenStatsScreen(
    onOpenWrapped: () -> Unit,
    onOpenListeningStats: () -> Unit,
    viewModel: ListeningStatsViewModel = hiltViewModel(),
) {
    val p = zenColors()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val ranges = listOf(StatsTimeRange.WEEK, StatsTimeRange.MONTH_TO_DATE, StatsTimeRange.YEAR_TO_DATE)
    val selected = ranges.indexOf(state.selectedRange).coerceAtLeast(0)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 190.dp),
    ) {
        item(key = "title") {
            ZenTabTitle("Stats", "Listening Analytics & Wrapped", "記録")
            Spacer(Modifier.height(16.dp))
            ZenSegmented(
                options = listOf("Week", "Month", "Year", "Wrapped 2026"),
                selectedIndex = selected,
                onSelect = { i ->
                    if (i == 3) onOpenWrapped() else viewModel.setTimeRange(ranges[i])
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
        }

        item(key = "hero") {
            ZenCard(contentPadding = 16.dp) {
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text("Total Listening Time", style = TextStyle(fontFamily = ZenInterFamily, fontSize = 11.sp), color = p.secondary)
                            Text(
                                state.totalListeningLabel.ifBlank { "0m" },
                                style = TextStyle(fontFamily = ZenInterFamily, fontSize = 26.sp, fontWeight = FontWeight.Bold),
                                color = p.ink,
                            )
                        }
                        Text(
                            "${state.totalPlays} plays",
                            style = TextStyle(fontFamily = ZenInterFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = p.secondary,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    val bars = state.timelineBars
                    Canvas(Modifier.fillMaxWidth().height(78.dp)) {
                        val baselineY = size.height - 4.dp.toPx()
                        drawLine(
                            color = p.ink.copy(alpha = 0.10f),
                            start = Offset(0f, baselineY),
                            end = Offset(size.width, baselineY),
                            strokeWidth = 1.dp.toPx(),
                        )
                        if (bars.size >= 2) {
                            val maxV = bars.maxOf { it.value }.coerceAtLeast(0.01f)
                            val stepX = size.width / (bars.size - 1)
                            val points = bars.mapIndexed { i, bar ->
                                Offset(i * stepX, baselineY - (bar.value / maxV) * (size.height - 14.dp.toPx()))
                            }
                            val path = Path().apply {
                                moveTo(points.first().x, points.first().y)
                                for (i in 1 until points.size) {
                                    val prev = points[i - 1]
                                    val cur = points[i]
                                    val midX = (prev.x + cur.x) / 2f
                                    cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                                }
                            }
                            drawPath(path, color = p.ink, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                            points.forEach { pt -> drawCircle(p.ink, radius = 2.5.dp.toPx(), center = pt) }
                        }
                    }
                    if (state.scopeLabel.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(state.scopeLabel, style = ZenType.sub, color = p.secondary)
                    }
                    if (state.totalPlays == 0 && !state.isLoading) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "No listening yet in this period — play something and it will show here.",
                            style = ZenType.sub, color = p.secondary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Top artist / genre summary from real ranked categories.
        val topCategory = state.categoryItems.firstOrNull()
        if (topCategory != null) {
            item(key = "topcat") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ZenCard(modifier = Modifier.weight(1f), contentPadding = 16.dp) {
                        Column {
                            Text("TOP ${state.selectedCategory.name}", style = ZenType.micro, color = p.secondary)
                            Spacer(Modifier.height(6.dp))
                            Text(topCategory.title, style = ZenType.cardTitle, color = p.ink, maxLines = 1)
                            Text(topCategory.subtitle, style = ZenType.sub, color = p.secondary, maxLines = 1)
                        }
                    }
                    ZenCard(modifier = Modifier.weight(1f), contentPadding = 16.dp) {
                        Column {
                            Text("ACTIVE DAYS", style = ZenType.micro, color = p.secondary)
                            Spacer(Modifier.height(6.dp))
                            Text("${state.activeDays}", style = TextStyle(fontFamily = ZenInterFamily, fontSize = 20.sp, fontWeight = FontWeight.Bold), color = p.ink)
                            Text("${state.uniqueTracks} unique tracks", style = ZenType.sub, color = p.secondary)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }

        item(key = "wrapped") {
            ZenCard(onClick = onOpenWrapped, contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("WRAPPED 2026 · TAP FOR STORY", style = ZenType.micro.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = p.secondary)
                        Spacer(Modifier.height(4.dp))
                        Text("The Zen Architect", style = TextStyle(fontFamily = ZenInterFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold), color = p.ink)
                        Text("Your year in music, as a story", style = ZenType.body, color = p.secondary)
                    }
                    KanjiVertical("年鑑", fontSize = 14)
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        if (state.tracksInRange.isNotEmpty()) {
            item(key = "leader-head") {
                Text("Top Tracks Leaderboard", style = TextStyle(fontFamily = ZenInterFamily, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold), color = p.ink)
                Spacer(Modifier.height(12.dp))
            }
            itemsIndexed(state.tracksInRange.take(10), key = { _, t -> "rank" + t.rank + t.title }) { _, track ->
                ZenCard(onClick = onOpenListeningStats, contentPadding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "${track.rank}",
                            style = TextStyle(fontFamily = ZenInterFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold),
                            color = p.secondary.copy(alpha = 0.6f),
                            modifier = Modifier.width(16.dp),
                        )
                        ZenArt(track.artworkUrl, track.title, Modifier.size(36.dp), radius = 12.dp, kanjiSize = 9)
                        Column(Modifier.weight(1f)) {
                            Text(track.title, style = TextStyle(fontFamily = ZenInterFamily, fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = p.ink, maxLines = 1)
                            Text(track.artist, style = TextStyle(fontFamily = ZenInterFamily, fontSize = 10.5.sp), color = p.secondary, maxLines = 1)
                        }
                        Text(
                            "${track.playCount} plays",
                            style = TextStyle(fontFamily = ZenInterFamily, fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = p.secondary,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }

        item(key = "full") {
            Spacer(Modifier.height(6.dp))
            ZenCard(onClick = onOpenListeningStats, contentPadding = 16.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Full Listening Stats", style = ZenType.cardTitle, color = p.ink)
                        Text("Habits, records, heatmap and more", style = ZenType.sub, color = p.secondary)
                    }
                    Text("›", fontSize = 18.sp, color = p.secondary)
                }
            }
        }
    }
}

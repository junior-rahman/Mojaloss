package com.mojaloss.app.feature.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mojaloss.core.model.*
import com.mojaloss.core.ui.GlassSurface
import com.mojaloss.core.ui.MojaLossColors
import java.util.Locale

internal fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000_000 -> String.format(Locale.US, "%.1f GB", bytes / 1e9)
    bytes >= 1_000_000 -> "${bytes / 1_000_000} MB"
    else -> "${(bytes / 1000).coerceAtLeast(0)} KB"
}

/** Compact artwork tile: real poster when present (Coil handled by caller), Sage monogram otherwise. */
@Composable
internal fun DownloadArt(name: String, width: Dp, height: Dp, corner: Dp = 12.dp) {
    Box(Modifier.size(width, height).clip(RoundedCornerShape(corner))
        .background(Brush.linearGradient(listOf(MojaLossColors.Forest, MojaLossColors.Sage.copy(alpha = .85f)))),
        contentAlignment = Alignment.Center) {
        Text(platformMonogram(name), color = MojaLossColors.OnForest, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DownloadsTopBar(onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = MojaLossColors.Ink) }
        Text("Downloads", style = MaterialTheme.typography.titleLarge, color = MojaLossColors.Ink, modifier = Modifier.semantics { heading() })
    }
}

@Composable
internal fun StorageHeader(used: Long, budget: Long, free: Long?) {
    GlassSurface(Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.SdStorage, null, tint = MojaLossColors.Forest, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("${formatBytes(used)} of ${formatBytes(budget)}", style = MaterialTheme.typography.titleSmall, color = MojaLossColors.Ink, modifier = Modifier.weight(1f))
                free?.let { Text("${formatBytes(it)} free on device", style = MaterialTheme.typography.labelSmall, color = MojaLossColors.SecondaryInk) }
            }
            LinearProgressIndicator(progress = { (used.toFloat() / budget).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = MojaLossColors.Forest, trackColor = MojaLossColors.ControlGlass)
        }
    }
}

private fun statusText(item: DownloadItem): String = when (item.status) {
    DownloadStatus.READY -> formatBytes(item.totalBytes ?: item.bytesDownloaded)
    DownloadStatus.DOWNLOADING -> "${((item.progress ?: 0f) * 100).toInt()}% · ${formatBytes(item.bytesDownloaded)} of ${item.totalBytes?.let(::formatBytes) ?: "?"}"
    DownloadStatus.QUEUED -> "Queued"
    DownloadStatus.PAUSED -> "Paused"
    DownloadStatus.WAITING_FOR_WIFI -> "Waiting for Wi-Fi"
    DownloadStatus.ERROR -> item.message ?: "Interrupted"
    DownloadStatus.REMOVING -> "Removing…"
}

/* ───────────────────────── Design A: poster shelves + season chips ───────────────────────── */

@Composable
fun DownloadsDesignA(groups: DownloadGroups, used: Long, budget: Long, free: Long?,
    onPlay: (DownloadItem) -> Unit = {}, onDeleteSeries: (DownloadSeries) -> Unit = {}, onBack: () -> Unit = {}) {
    var selectedSeries by remember(groups) { mutableStateOf(groups.series.firstOrNull()?.key) }
    val series = groups.series.firstOrNull { it.key == selectedSeries }
    var season by remember(selectedSeries) { mutableStateOf(series?.seasons?.firstOrNull()?.number) }
    LazyColumn(Modifier.fillMaxSize().testTag("downloads-design-a"), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { DownloadsTopBar(onBack) }
        item { StorageHeader(used, budget, free) }
        if (groups.series.isNotEmpty()) {
            item { SectionHeading("Series") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(groups.series, key = { it.key }) { s ->
                        val selected = s.key == selectedSeries
                        Column(Modifier.width(118.dp).clip(RoundedCornerShape(14.dp)).clickable { selectedSeries = s.key }
                            .background(if (selected) MojaLossColors.ControlGlass else Color.Transparent).padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            DownloadArt(s.name, 106.dp, 150.dp)
                            Text(s.name, style = MaterialTheme.typography.labelLarge, color = MojaLossColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                            Text("${s.count} ep · ${formatBytes(s.totalBytes)}", style = MaterialTheme.typography.labelSmall, color = MojaLossColors.SecondaryInk)
                        }
                    }
                }
            }
            if (series != null) item {
                GlassSurface(Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(series.name, style = MaterialTheme.typography.titleMedium, color = MojaLossColors.Ink)
                                Text("${series.count} episodes · ${formatBytes(series.totalBytes)}", style = MaterialTheme.typography.labelMedium, color = MojaLossColors.SecondaryInk)
                            }
                            IconButton(onClick = { onDeleteSeries(series) }) { Icon(Icons.Outlined.DeleteOutline, "Delete ${series.name}", tint = MojaLossColors.SecondaryInk) }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            series.seasons.forEach { s -> FilterChip(selected = s.number == season, onClick = { season = s.number }, label = { Text(s.label) }) }
                        }
                        series.seasons.firstOrNull { it.number == season }?.episodes?.forEach { ep ->
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(enabled = ep.ready) { onPlay(ep) }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.size(64.dp, 36.dp).clip(RoundedCornerShape(8.dp)).background(MojaLossColors.ControlGlass), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Outlined.PlayArrow, null, tint = MojaLossColors.Forest)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(episodeLabel(ep.title), style = MaterialTheme.typography.bodyMedium, color = MojaLossColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(statusText(ep), style = MaterialTheme.typography.labelSmall, color = MojaLossColors.SecondaryInk)
                                }
                                Icon(if (ep.ready) Icons.Outlined.DownloadDone else Icons.Outlined.Downloading, null, tint = MojaLossColors.Forest, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
        if (groups.movies.isNotEmpty()) {
            item { SectionHeading("Movies") }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(groups.movies, key = { it.id }) { m ->
                        Column(Modifier.width(118.dp).clickable(enabled = m.ready) { onPlay(m) }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            DownloadArt(m.title.title, 118.dp, 166.dp)
                            Text(m.title.title, style = MaterialTheme.typography.labelLarge, color = MojaLossColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(statusText(m), style = MaterialTheme.typography.labelSmall, color = MojaLossColors.SecondaryInk)
                        }
                    }
                }
            }
        }
    }
}

/* ───────────────────────── Design B: compact grouped list ───────────────────────── */

@Composable
fun DownloadsDesignB(groups: DownloadGroups, used: Long, budget: Long, free: Long?,
    onPlay: (DownloadItem) -> Unit = {}, onDeleteSeries: (DownloadSeries) -> Unit = {}, onDelete: (DownloadItem) -> Unit = {},
    onBack: () -> Unit = {}, initiallyExpanded: Set<String> = emptySet()) {
    var expanded by remember(groups) { mutableStateOf(initiallyExpanded) }
    LazyColumn(Modifier.fillMaxSize().testTag("downloads-design-b"), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { DownloadsTopBar(onBack) }
        item { StorageHeader(used, budget, free) }
        if (groups.series.isNotEmpty()) item { Text("SERIES · ${groups.series.size}", style = MaterialTheme.typography.labelMedium, color = MojaLossColors.SecondaryInk) }
        items(groups.series, key = { it.key }) { s ->
            val open = s.key in expanded
            GlassSurface(Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                Column {
                    Row(Modifier.fillMaxWidth().clickable { expanded = if (open) expanded - s.key else expanded + s.key }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        DownloadArt(s.name, 44.dp, 62.dp, 8.dp)
                        Column(Modifier.weight(1f)) {
                            Text(s.name, style = MaterialTheme.typography.titleSmall, color = MojaLossColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${s.count} ${if (s.count == 1) "episode" else "episodes"} · ${formatBytes(s.totalBytes)}" +
                                (if (s.activeCount > 0) " · ${s.activeCount} downloading" else ""), style = MaterialTheme.typography.labelSmall, color = MojaLossColors.SecondaryInk)
                        }
                        Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, if (open) "Collapse" else "Expand", tint = MojaLossColors.SecondaryInk)
                    }
                    if (open) {
                        s.seasons.forEach { season ->
                            Text(season.label, style = MaterialTheme.typography.labelMedium, color = MojaLossColors.Forest, modifier = Modifier.padding(start = 66.dp, top = 2.dp, bottom = 2.dp))
                            season.episodes.forEach { ep -> CompactEpisodeRow(ep, onPlay, onDelete) }
                        }
                        TextButton(onClick = { onDeleteSeries(s) }, modifier = Modifier.padding(start = 56.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Delete series")
                        }
                    }
                }
            }
        }
        if (groups.movies.isNotEmpty()) item { Text("MOVIES · ${groups.movies.size}", style = MaterialTheme.typography.labelMedium, color = MojaLossColors.SecondaryInk, modifier = Modifier.padding(top = 6.dp)) }
        items(groups.movies, key = { it.id }) { m ->
            GlassSurface(Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                Row(Modifier.fillMaxWidth().clickable(enabled = m.ready) { onPlay(m) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DownloadArt(m.title.title, 44.dp, 62.dp, 8.dp)
                    Column(Modifier.weight(1f)) {
                        Text(m.title.title, style = MaterialTheme.typography.titleSmall, color = MojaLossColors.Ink)
                        Text(listOfNotNull(m.title.year?.toString(), statusText(m)).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MojaLossColors.SecondaryInk)
                    }
                    IconButton(onClick = { onDelete(m) }) { Icon(Icons.Outlined.DeleteOutline, "Delete ${m.title.title}", tint = MojaLossColors.SecondaryInk) }
                }
            }
        }
    }
}

@Composable
private fun CompactEpisodeRow(ep: DownloadItem, onPlay: (DownloadItem) -> Unit, onDelete: (DownloadItem) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(enabled = ep.ready) { onPlay(ep) }.padding(start = 66.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(episodeLabel(ep.title), style = MaterialTheme.typography.bodyMedium, color = MojaLossColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (ep.status == DownloadStatus.DOWNLOADING) LinearProgressIndicator(progress = { ep.progress ?: 0f },
                modifier = Modifier.fillMaxWidth(.9f).padding(vertical = 3.dp).height(3.dp), color = MojaLossColors.Forest, trackColor = MojaLossColors.ControlGlass)
            Text(statusText(ep), style = MaterialTheme.typography.labelSmall, color = MojaLossColors.SecondaryInk)
        }
        IconButton(onClick = { onDelete(ep) }) { Icon(Icons.Outlined.DeleteOutline, "Delete", tint = MojaLossColors.SecondaryInk, modifier = Modifier.size(20.dp)) }
    }
}

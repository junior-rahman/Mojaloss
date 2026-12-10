package com.mojaloss.app.feature.ui

import androidx.compose.foundation.background
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mojaloss.core.model.*
import com.mojaloss.core.ui.*
import com.mojaloss.core.ui.motion.LocalMotionPolicy
import com.mojaloss.core.ui.motion.motionPressFeedback

/** Downloads remain usable without a network; the engine owns transfer and account admission. */
@Composable
fun DownloadsScreen(
    library: DownloadLibrary, onClose: () -> Unit, onPlay: (DownloadItem) -> Unit,
    onPause: (DownloadItem) -> Unit, onResume: (DownloadItem) -> Unit,
    onRetry: (DownloadItem) -> Unit, onRemove: (DownloadItem) -> Unit,
    onSettings: (DownloadSettings) -> Unit, onRetryLibrary: (() -> Unit)? = null,
    notificationsBlocked: Boolean = false, onOpenNotificationSettings: (() -> Unit)? = null,
) {
    val motion = LocalMotionPolicy.current
    val owned = library.items.filter { library.ownerKey != null && it.ownerKey == library.ownerKey }
    var settingsOpen by remember(library.ownerKey) { mutableStateOf(false) }
    var pendingRemoval by remember(library.ownerKey) { mutableStateOf<DownloadItem?>(null) }
    var clearAll by remember(library.ownerKey) { mutableStateOf(false) }
    var collapsed by remember(library.ownerKey) { mutableStateOf(setOf<String>()) }
    var pendingSeriesRemoval by remember(library.ownerKey) { mutableStateOf<DownloadSeries?>(null) }
    var undoPending by remember(library.ownerKey) { mutableStateOf(setOf<String>()) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val currentRemove by rememberUpdatedState(onRemove)
    fun swipeRemove(item: DownloadItem) {
        undoPending = undoPending + item.id
        scope.launch {
            val result = snackbar.showSnackbar("Removed ${if (item.title.kind == MediaKind.EPISODE) episodeLabel(item.title) else item.title.title}",
                actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (result != SnackbarResult.ActionPerformed) currentRemove(item)
            undoPending = undoPending - item.id
        }
    }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().testTag("downloads-screen")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose, modifier = Modifier.v4Round()) { Icon(Icons.Outlined.ArrowBack, "Back to Home", Modifier.size(20.dp), tint = MojaLossColors.Ink) }
            com.mojaloss.core.ui.V4Title("Downloads", Modifier.weight(1f).padding(start = 12.dp))
            IconButton(onClick = { settingsOpen = true }, modifier = Modifier.v4Round()) { Icon(Icons.Outlined.Tune, "Download settings", Modifier.size(20.dp), tint = MojaLossColors.Ink) }
        }
        LazyColumn(Modifier.fillMaxSize().testTag("downloads-list"), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (notificationsBlocked) item(key = "notifications-blocked") {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MojaLossColors.SurfaceHigh)
                    .padding(horizontal = 12.dp, vertical = 8.dp).testTag("notifications-blocked"), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.NotificationsOff, null, Modifier.size(24.dp), tint = MojaLossColors.Forest) // decorative: text below says it
                    Text("Notifications are off, so download progress and errors only show here.",
                        Modifier.weight(1f).padding(horizontal = 12.dp), color = MojaLossColors.SecondaryInk)
                    onOpenNotificationSettings?.let { open -> TextButton(onClick = open, modifier = Modifier.heightIn(min = 48.dp)) { Text("Settings") } }
                }
            }
            item(key = "storage") { StorageSummary(library.usedBytes, library.settings.storageLimitBytes, library.freeBytes) }
            if (!library.message.isNullOrBlank()) item(key = "library-message") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(library.message.orEmpty(), Modifier.weight(1f), color = MojaLossColors.SecondaryInk)
                    onRetryLibrary?.let { retry -> TextButton(onClick = retry, modifier = Modifier.heightIn(min = 48.dp)) { Text("Retry") } }
                }
            }
            if (!library.initialized) items(2, key = { "download-placeholder-$it" }) {
                Row(Modifier.fillMaxWidth().height(108.dp).clip(RoundedCornerShape(16.dp)).background(MojaLossColors.SurfaceHigh).testTag("download-placeholder-$it")) {}
            } else if (owned.isEmpty()) item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.DownloadForOffline, null, Modifier.size(42.dp), tint = MojaLossColors.Forest)
                    Text("Your next watch, anywhere", style = MaterialTheme.typography.titleLarge)
                    Text("Download a movie or episode from its page. Finished downloads play here without internet.", color = MojaLossColors.SecondaryInk)
                }
            }
            val visible = owned.filter { it.id !in undoPending }
            val groups = groupDownloads(visible)
            if (groups.series.isNotEmpty()) item(key = "series-label") { com.mojaloss.core.ui.V4SectionLabel("Series · ${groups.series.size}") }
            groups.series.forEach { series ->
                val open = series.key !in collapsed
                item(key = "series-${series.key}") {
                    SeriesHeader(series, open, { collapsed = if (open) collapsed + series.key else collapsed - series.key }, { pendingSeriesRemoval = series })
                }
                if (open) series.seasons.forEach { season ->
                    item(key = "season-${series.key}-${season.number}") {
                        Text(season.label, style = MaterialTheme.typography.labelMedium, color = MojaLossColors.Forest, modifier = Modifier.padding(start = 12.dp))
                    }
                    items(season.episodes, key = { it.id }) { item -> SwipeRow(item, ::swipeRemove) {
                        DownloadRow(item, { onPlay(item) }, { onPause(item) }, { onResume(item) }, { onRetry(item) }, { pendingRemoval = item })
                    } }
                }
            }
            if (groups.movies.isNotEmpty()) item(key = "movies-label") { com.mojaloss.core.ui.V4SectionLabel("Movies · ${groups.movies.size}") }
            items(groups.movies, key = { it.id }) { item -> SwipeRow(item, ::swipeRemove) {
                DownloadRow(item, { onPlay(item) }, { onPause(item) }, { onResume(item) }, { onRetry(item) }, { pendingRemoval = item },
                    Modifier.animateItem(fadeInSpec = if (motion.animationsEnabled) tween(motion.pageDurationMillis) else null, placementSpec = null, fadeOutSpec = null))
            } }
            if (owned.isNotEmpty()) item(key = "clear") {
                TextButton(onClick = { clearAll = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Remove all downloads", color = MojaLossColors.Error) }
            }
            item(key = "private-note") { Text("Saved on this device for this account.", style = MaterialTheme.typography.labelMedium, color = MojaLossColors.SecondaryInk) }
        }
    }
    SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }
    pendingSeriesRemoval?.let { series -> AlertDialog(
        onDismissRequest = { pendingSeriesRemoval = null }, title = { Text("Remove ${series.name}?") },
        text = { Text("All ${series.count} downloaded ${if (series.count == 1) "episode" else "episodes"} (${formatBytes(series.totalBytes)}) will be removed from this device.") },
        confirmButton = { TextButton(onClick = { series.episodes.forEach(onRemove); pendingSeriesRemoval = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Remove series", color = MojaLossColors.Error) } },
        dismissButton = { TextButton(onClick = { pendingSeriesRemoval = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Keep") } },
    ) }
    if (settingsOpen) DownloadSettingsSheet(library.settings, onSettings) { settingsOpen = false }
    pendingRemoval?.let { item -> AlertDialog(
        onDismissRequest = { pendingRemoval = null }, title = { Text("Remove download?") },
        text = { Text("${item.title.title} will be removed from this device. You can download it again when available.") },
        confirmButton = { TextButton(onClick = { onRemove(item); pendingRemoval = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Remove", color = MojaLossColors.Error) } },
        dismissButton = { TextButton(onClick = { pendingRemoval = null }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Keep download") } },
    ) }
    if (clearAll) AlertDialog(onDismissRequest = { clearAll = false }, title = { Text("Remove all downloads?") },
        text = { Text("This removes ${owned.size} ${if (owned.size == 1) "download" else "downloads"} for this account from this device.") },
        confirmButton = { TextButton(onClick = { owned.forEach(onRemove); clearAll = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Remove all", color = MojaLossColors.Error) } },
        dismissButton = { TextButton(onClick = { clearAll = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Keep downloads") } })
}

@Composable
private fun StorageSummary(usedBytes: Long, quota: Long, freeBytes: Long?) {
    val fraction = if (quota > 0) (usedBytes.toFloat() / quota).coerceIn(0f, 1f) else 0f
    val ring = MojaLossColors.Forest; val track = MojaLossColors.Ink.copy(alpha = .1f)
    GlassSurface(Modifier.fillMaxWidth().testTag("download-storage").semantics(mergeDescendants = true) {
        contentDescription = "${downloadSize(usedBytes)} used of ${downloadSize(quota)} limit" + (freeBytes?.takeIf { it >= 0 }?.let { ", ${downloadSize(it)} free on device" } ?: "")
    }) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                    val sw = 7.dp.toPx(); val st = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    val inset = sw / 2; val sz = androidx.compose.ui.geometry.Size(size.width - sw, size.height - sw); val tl = androidx.compose.ui.geometry.Offset(inset, inset)
                    drawArc(track, 0f, 360f, false, tl, sz, style = st)
                    if (fraction > 0f) drawArc(ring, -90f, 360f * fraction.coerceAtLeast(.02f), false, tl, sz, style = st)
                }
                Text("${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MojaLossColors.Ink)
            }
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("${downloadSize(usedBytes)} used", style = MaterialTheme.typography.titleSmall, color = MojaLossColors.Ink)
                Text("${downloadSize(quota)} limit", style = MaterialTheme.typography.labelMedium, color = MojaLossColors.SecondaryInk)
                freeBytes?.takeIf { it >= 0 }?.let { Text("${downloadSize(it)} free on device", style = MaterialTheme.typography.labelMedium, color = MojaLossColors.SecondaryInk) }
            }
        }
    }
}

@Composable
private fun DownloadRow(item: DownloadItem, onPlay: () -> Unit, onPause: () -> Unit, onResume: () -> Unit, onRetry: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val fullWidthStatus = LocalDensity.current.fontScale >= 1.3f
    val interactions = remember { MutableInteractionSource() }
    val motion = LocalMotionPolicy.current
    GlassSurface(modifier.fillMaxWidth().testTag("download-row-${item.id}"), 16.dp) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                // The transfer index deliberately contains no remote artwork/authorization.
                // Do not request poster URLs from an offline page or leak headers to Coil.
                val label = if (item.title.kind == MediaKind.EPISODE) episodeLabel(item.title) else item.title.title
                Row(Modifier.weight(1f).motionPressFeedback(interactions, motion).clip(RoundedCornerShape(10.dp))
                    .then(if (item.ready) Modifier.clickable(interactionSource = interactions, indication = ripple(), role = Role.Button, onClickLabel = "Play downloaded $label", onClick = onPlay) else Modifier)
                    .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(width = 64.dp, height = 84.dp).clip(RoundedCornerShape(10.dp)).background(MojaLossColors.SurfaceHigh), contentAlignment = Alignment.Center) {
                        Icon(if (item.ready) Icons.Outlined.PlayArrow else Icons.Outlined.Movie, null, Modifier.size(28.dp), tint = MojaLossColors.Forest)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val metadata = listOfNotNull(item.title.year?.toString())
                        if (metadata.isNotEmpty()) Text(metadata.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MojaLossColors.SecondaryInk)
                        if (!fullWidthStatus) DownloadStateLabel(item)
                        if (item.ready && item.offlineResumeMs > 0) Text("Resume", style = MaterialTheme.typography.labelMedium, color = MojaLossColors.Forest)
                    }
                }
                // Actions remain separate 48dp touch targets at every font scale.
                Column {
                    when (item.status) {
                        DownloadStatus.QUEUED, DownloadStatus.DOWNLOADING, DownloadStatus.WAITING_FOR_WIFI -> DownloadAction(Icons.Outlined.Pause, "Pause $label", onPause)
                        DownloadStatus.PAUSED -> DownloadAction(Icons.Outlined.PlayArrow, "Resume download $label", onResume)
                        DownloadStatus.ERROR -> DownloadAction(Icons.Outlined.Refresh, "Retry download $label", onRetry)
                        else -> Unit
                    }
                    DownloadAction(Icons.Outlined.DeleteOutline, "Remove download $label", onRemove, enabled = item.status != DownloadStatus.REMOVING)
                }
            }
            // At large text sizes the poster and independent controls must not squeeze
            // transfer state into broken words. Keep the normal-size row compact.
            if (fullWidthStatus) DownloadStateLabel(item)
            if (item.status == DownloadStatus.DOWNLOADING) {
                val progress = item.progress
                if (progress != null) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(3.dp), color = MojaLossColors.Forest, trackColor = MojaLossColors.SurfaceHigh)
                else LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(3.dp), color = MojaLossColors.Forest, trackColor = MojaLossColors.SurfaceHigh)
            }
            item.message?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MojaLossColors.SecondaryInk) }
        }
    }
}

@Composable
private fun DownloadStateLabel(item: DownloadItem) {
    Text(downloadStatus(item), style = MaterialTheme.typography.labelMedium,
        color = if (item.status == DownloadStatus.ERROR) MojaLossColors.Error else MojaLossColors.SecondaryInk)
}

@Composable
private fun DownloadAction(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) { Icon(icon, label) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadSettingsSheet(settings: DownloadSettings, onSettings: (DownloadSettings) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MojaLossColors.Porcelain) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).testTag("download-settings"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Download settings", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
            DownloadWifiRow(settings.wifiOnly) { onSettings(settings.copy(wifiOnly = it)) }
            Text("Storage limit", style = MaterialTheme.typography.titleMedium)
            Text("Your limit for downloads on this device. Lowering it does not remove saved videos.", style = MaterialTheme.typography.bodyMedium, color = MojaLossColors.SecondaryInk)
            listOf(10L, 20L, 30L, 40L, 50L).forEach { gib ->
                val bytes = gib * DownloadStorageBudget.GIB
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected = settings.storageLimitBytes == bytes, role = Role.RadioButton,
                    onClick = { onSettings(settings.copy(storageLimitBytes = bytes)) }).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = settings.storageLimitBytes == bytes, onClick = null)
                    Text("$gib GB", Modifier.padding(start = 12.dp))
                }
            }
            Text("Original files only. File size and playback compatibility depend on the source video.", style = MaterialTheme.typography.labelMedium, color = MojaLossColors.SecondaryInk)
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Done") }
        }
    }
}

@Composable
private fun DownloadWifiRow(wifiOnly: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(value = wifiOnly, role = Role.Switch, onValueChange = onChange), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("Wi-Fi only", style = MaterialTheme.typography.titleMedium)
            Text("Wait for Wi-Fi before downloading", style = MaterialTheme.typography.labelMedium, color = MojaLossColors.SecondaryInk)
        }
        Switch(checked = wifiOnly, onCheckedChange = null)
    }
}

/** Shared artwork action. A fresh download is admitted by the repository, not isPlayable. */
@Composable
internal fun DownloadControl(title: MediaTitle, item: DownloadItem?, onClick: (MediaTitle) -> Unit,
    modifier: Modifier = Modifier, preparing: Boolean = false, onArtwork: Boolean = false) {
    val label = when {
        preparing -> "Preparing download…"
        item == null -> "Download"
        item.ready -> "Downloaded"
        else -> downloadStatus(item)
    }
    val icon = when {
        item?.ready == true -> Icons.Outlined.DownloadDone
        item?.status == DownloadStatus.PAUSED -> Icons.Outlined.Pause
        item?.status == DownloadStatus.ERROR -> Icons.Outlined.Refresh
        else -> Icons.Outlined.Download
    }
    val foreground = if (onArtwork) Color.White else MojaLossColors.Forest
    OutlinedIconButton(onClick = { onClick(title) }, enabled = !preparing && item?.status != DownloadStatus.REMOVING,
        modifier = modifier.size(48.dp).semantics { contentDescription = "$label ${title.title}"; stateDescription = label },
        colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = foreground, disabledContentColor = foreground.copy(alpha = .6f)),
        border = androidx.compose.foundation.BorderStroke(1.dp, foreground.copy(alpha = .65f)), shape = RoundedCornerShape(14.dp),
    ) {
        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
            if (preparing || item?.status == DownloadStatus.DOWNLOADING && item.progress == null) {
                CircularProgressIndicator(Modifier.fillMaxSize(), color = foreground, strokeWidth = 2.dp)
            } else if (item?.status == DownloadStatus.DOWNLOADING && item.progress != null) {
                CircularProgressIndicator(progress = { item.progress ?: 0f }, modifier = Modifier.fillMaxSize(),
                    color = foreground, strokeWidth = 2.dp, trackColor = foreground.copy(alpha = .22f))
            }
            Icon(icon, null, Modifier.size(20.dp))
        }
    }
}

private fun downloadStatus(item: DownloadItem): String = when (item.status) {
    DownloadStatus.QUEUED -> "Queued"
    DownloadStatus.DOWNLOADING -> item.progress?.let { "Downloading ${(it * 100).toInt()}%" } ?: "Downloading · ${downloadSize(item.bytesDownloaded)}"
    DownloadStatus.PAUSED -> "Paused · ${downloadSize(item.bytesDownloaded)}"
    DownloadStatus.WAITING_FOR_WIFI -> "Waiting for Wi-Fi"
    DownloadStatus.READY -> "Downloaded · ${downloadSize(item.bytesDownloaded)}"
    DownloadStatus.ERROR -> "Download interrupted"
    DownloadStatus.REMOVING -> "Removing…"
}

internal fun downloadSize(bytes: Long): String {
    val safe = bytes.coerceAtLeast(0)
    val gib = 1024L * 1024 * 1024
    return when {
        safe >= gib -> String.format(java.util.Locale.ROOT, "%.1f GB", safe.toDouble() / gib)
        safe >= 1024 * 1024 -> String.format(java.util.Locale.ROOT, "%.0f MB", safe.toDouble() / (1024 * 1024))
        safe >= 1024 -> String.format(java.util.Locale.ROOT, "%.0f KB", safe.toDouble() / 1024)
        else -> "$safe B"
    }
}

@Composable
private fun SeriesHeader(series: DownloadSeries, open: Boolean, onToggle: () -> Unit, onDelete: () -> Unit) {
    GlassSurface(Modifier.fillMaxWidth().testTag("download-series-${series.key}"), 16.dp) {
        Row(Modifier.fillMaxWidth().clickable(onClickLabel = if (open) "Collapse ${series.name}" else "Expand ${series.name}", onClick = onToggle).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DownloadArt(series.name, 44.dp, 62.dp, 8.dp)
            Column(Modifier.weight(1f)) {
                Text(series.name, style = MaterialTheme.typography.titleSmall, color = MojaLossColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${series.count} ${if (series.count == 1) "episode" else "episodes"} · ${formatBytes(series.totalBytes)}" +
                    (if (series.activeCount > 0) " · ${series.activeCount} downloading" else ""), style = MaterialTheme.typography.labelSmall, color = MojaLossColors.SecondaryInk)
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) { Icon(Icons.Outlined.DeleteOutline, "Remove ${series.name}", tint = MojaLossColors.SecondaryInk) }
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = MojaLossColors.SecondaryInk)
        }
    }
}

@Composable
private fun SwipeRow(item: DownloadItem, onSwiped: (DownloadItem) -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    LaunchedEffect(state.currentValue) {
        if (state.currentValue != SwipeToDismissBoxValue.Settled) { onSwiped(item); state.reset() }
    }
    SwipeToDismissBox(state, backgroundContent = {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(MojaLossColors.Error.copy(alpha = .18f)).padding(horizontal = 20.dp),
            contentAlignment = Alignment.CenterEnd) { Icon(Icons.Outlined.DeleteOutline, null, tint = MojaLossColors.Error) }
    }, enableDismissFromStartToEnd = false) { content() }
}

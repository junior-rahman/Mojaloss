package com.mojaloss.app.feature.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mojaloss.core.model.ContentStatus
import com.mojaloss.core.model.MediaTitle
import com.mojaloss.core.model.SiteTodayEntry
import com.mojaloss.core.model.SiteTodayState
import com.mojaloss.core.ui.v4Round
import com.mojaloss.core.ui.v4ChipColors
import com.mojaloss.core.ui.V4Title
import com.mojaloss.core.ui.GlassSurface
import com.mojaloss.core.ui.MojaLossColors

/** Badges from the site feed: at most "NEW · S2 E6" and "4K". */
data class PosterBadge(val episode: String? = null, val isNew: Boolean = false, val fourK: Boolean = false) {
    val spoken: String get() = listOfNotNull(if (isNew) "New" else null, episode?.replace("S", "Season ")?.replace(" E", " episode "), if (fourK) "4K" else null).joinToString(", ")
    companion object { fun of(e: SiteTodayEntry) = PosterBadge(e.episodeLabel, e.isNew, e.fourKAdded) }
}

private val Mint = Color(0xFFD5E8D4)
private val MintInk = Color(0xFF14301F)

@Composable
internal fun PosterBadges(badge: PosterBadge, modifier: Modifier = Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
    val ep = badge.episode
    if (ep != null || badge.isNew) Text(listOfNotNull(if (badge.isNew) "NEW" else null, ep).joinToString(" · "),
        Modifier.clip(RoundedCornerShape(6.dp)).background(Mint).padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MintInk, maxLines = 1)
    if (badge.fourK) Text("4K", Modifier.clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = .62f))
        .border(.75.dp, Color.White.copy(alpha = .5f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color.White)
}

/** v4 row header: title (heading) and an optional "All ›" with a 48 dp target. */
@Composable
internal fun RowHeader(title: String, onAll: (() -> Unit)? = null, actionLabel: String = "All") = Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = MojaLossColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (onAll != null) Row(Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "See all $title", onClick = onAll).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = MojaLossColors.Ink); Icon(Icons.Outlined.ChevronRight, null, Modifier.size(18.dp), tint = MojaLossColors.Ink) }
}

enum class SiteRowKind(val heading: String) { NEW_TODAY("New today"), UPGRADED_4K("Recently upgraded to 4K") }

/**
 * Site-sourced Home row. Only library-matched titles; hidden when empty or when an earlier
 * load never produced titles and is not retrying. Errors show an inline retry for this row only.
 */
@Composable
internal fun SiteTodayRow(kind: SiteRowKind, state: SiteTodayState, onRequest: (() -> Unit)?, onRetry: (() -> Unit)?, onTitle: (MediaTitle) -> Unit) {
    LaunchedEffect(Unit) { onRequest?.invoke() }
    val entries = if (kind == SiteRowKind.NEW_TODAY) state.newToday else state.upgradedTo4k
    val width = posterMinimumWidth(118.dp)
    when {
        entries.isNotEmpty() -> Column(Modifier.testTag("site-row-${kind.name}"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RowHeader(kind.heading)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(entries, key = { it.title.id }) { e -> PosterCard(e.title, { onTitle(e.title) }, Modifier.width(width).testTag("site-title-${e.title.id}"), PosterBadge.of(e)) }
            }
        }
        state.status == ContentStatus.LOADING && kind == SiteRowKind.NEW_TODAY -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.width(120.dp).height(16.dp).clip(RoundedCornerShape(6.dp)).background(MojaLossColors.Ink.copy(alpha = .08f)))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { repeat(3) { SkeletonCard(Modifier.width(width)) } }
        }
        state.status == ContentStatus.ERROR && kind == SiteRowKind.NEW_TODAY && onRetry != null -> RowError("New today didn't load", state.message ?: "Other rows are fine.", onRetry)
        else -> Unit
    }
}

@Composable
internal fun RowError(title: String, body: String, onRetry: () -> Unit, action: String = "Retry") = GlassSurface(Modifier.fillMaxWidth()) {
    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.ErrorOutline, null, tint = MojaLossColors.Ink)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MojaLossColors.Ink)
            Text(body, style = MaterialTheme.typography.labelSmall, color = MojaLossColors.SecondaryInk, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text(action) }
    }
}

/** End-of-feed card: the way into the full library now that there is no navigation bar. */
@Composable
internal fun BrowseLibraryCard(onBrowse: () -> Unit) = GlassSurface(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
    .clickable(role = Role.Button, onClickLabel = "Browse the full library", onClick = onBrowse).testTag("home-browse-library")) {
    Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.GridView, null, tint = MojaLossColors.Ink)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text("Browse the full library", style = MaterialTheme.typography.labelLarge, color = MojaLossColors.Ink)
            Text("Filter by genre, year and type", style = MaterialTheme.typography.labelSmall, color = MojaLossColors.SecondaryInk)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = MojaLossColors.Ink)
    }
}

const val SITE_REQUEST_URL = "https://www.mojaloss.stream/request/"

/** Opens the site's own request/report page in the browser; the app never handles site credentials. */
@Composable
internal fun RequestReportRow() {
    val uri = LocalUriHandler.current
    GlassSurface(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable(role = Role.Button, onClickLabel = "Open mojaloss.stream request page") {
        runCatching { uri.openUri(SITE_REQUEST_URL) } }.testTag("settings-request-report")) {
        Row(Modifier.heightIn(min = 64.dp).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Request a title or report a problem", style = MaterialTheme.typography.titleSmall, color = MojaLossColors.Ink)
                Text("Opens mojaloss.stream/request in your browser", style = MaterialTheme.typography.bodySmall, color = MojaLossColors.SecondaryInk)
            }
            Icon(Icons.Outlined.OpenInNew, "Opens in browser", tint = MojaLossColors.Ink)
        }
    }
}

/** Floating v4 Search pill (replaces the corner FAB). */
@Composable
internal fun SearchPill(onClick: () -> Unit, modifier: Modifier = Modifier) = Row(modifier.heightIn(min = 52.dp).clip(CircleShape)
    .background(MojaLossColors.NavigationGlass.copy(alpha = .94f)).border(.75.dp, MojaLossColors.GlassRim, CircleShape)
    .clickable(role = Role.Button, onClickLabel = "Search", onClick = onClick).semantics { contentDescription = "Search movies and shows" }
    .padding(horizontal = 22.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(Icons.Outlined.Search, null, Modifier.size(20.dp), tint = MojaLossColors.Ink)
    Spacer(Modifier.width(8.dp))
    Text("Search movies & shows", style = MaterialTheme.typography.labelLarge, color = MojaLossColors.Ink, maxLines = 1)
}

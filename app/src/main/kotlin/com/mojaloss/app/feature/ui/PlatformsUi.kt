package com.mojaloss.app.feature.ui

import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mojaloss.core.model.ContentStatus
import com.mojaloss.core.model.MediaKind
import com.mojaloss.core.model.MediaTitle
import com.mojaloss.core.model.StreamingPlatform
import com.mojaloss.core.model.StreamingPlatformTitlesState
import com.mojaloss.core.model.StreamingPlatformsState
import com.mojaloss.core.model.PlatformFilter
import com.mojaloss.core.model.PlatformSort
import com.mojaloss.core.model.applyPlatformFilter
import com.mojaloss.core.model.platformGenres
import com.mojaloss.core.model.hasRatings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AssistChip
import androidx.compose.material3.InputChip
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mojaloss.core.ui.v4Round
import com.mojaloss.core.ui.v4ChipColors
import com.mojaloss.core.ui.V4Title
import com.mojaloss.core.ui.GlassSurface
import com.mojaloss.core.ui.MojaLossColors
import com.mojaloss.core.ui.motion.LocalMotionPolicy
import com.mojaloss.core.ui.motion.motionPressFeedback

/** Monogram used instead of trademarked artwork: the website provides no platform images. */
internal fun platformMonogram(name: String): String {
    val words = name.replace("+", " ").split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "?"
        words.size == 1 -> words[0].take(2).replaceFirstChar { it.uppercase() }
        else -> words.take(2).joinToString("") { it.take(1).uppercase() }
    }
}

/** Bundled Simple Icons marks (CC0, see NOTICE-platform-logos.txt), keyed by website category slug. Lookup only. */
internal data class PlatformLogo(val drawable: Int, val brand: Long)
internal fun platformLogo(slug: String): PlatformLogo? = when (slug) {
    "netflix" -> PlatformLogo(com.mojaloss.app.R.drawable.platform_logo_netflix, 0xFFE50914)
    "prime" -> PlatformLogo(com.mojaloss.app.R.drawable.platform_logo_primevideo, 0xFF00A8E1)
    "hulu" -> PlatformLogo(com.mojaloss.app.R.drawable.platform_logo_hulu, 0xFF1CE783)
    "hbo" -> PlatformLogo(com.mojaloss.app.R.drawable.platform_logo_hbo, 0xFF000000)
    "paramount" -> PlatformLogo(com.mojaloss.app.R.drawable.platform_logo_paramountplus, 0xFF0064FF)
    "apple" -> PlatformLogo(com.mojaloss.app.R.drawable.platform_logo_appletv, 0xFF000000)
    "showtime" -> PlatformLogo(com.mojaloss.app.R.drawable.platform_logo_showtime, 0xFFB10000)
    "cruncyroll", "crunchyroll" -> PlatformLogo(com.mojaloss.app.R.drawable.platform_logo_crunchyroll, 0xFFFF5E00)
    else -> null
}

/** Hidden entirely while loading, empty, or failed: Home never shows a broken platform row. */
@Composable
internal fun StreamingPlatformRow(state: StreamingPlatformsState, onRequest: (() -> Unit)?, onSelect: ((StreamingPlatform) -> Unit)?) {
    LaunchedEffect(Unit) { onRequest?.invoke() }
    if (state.platforms.isEmpty()) return
    // No visible heading; the row is announced as a group for accessibility.
    LazyRow(Modifier.fillMaxWidth().padding(top = 4.dp).testTag("home-streaming-platforms").semantics { contentDescription = "Streaming platforms" },
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(state.platforms, key = { it.id }) { platform -> PlatformLogoButton(platform) { onSelect?.invoke(platform) } }
    }
}

@Composable
private fun PlatformLogoButton(platform: StreamingPlatform, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val motion = LocalMotionPolicy.current
    GlassSurface(Modifier.width(96.dp).motionPressFeedback(interactions, motion)
        .clickable(interactionSource = interactions, indication = ripple(), onClickLabel = "Browse ${platform.name}", onClick = onClick)
        .testTag("platform-logo-${platform.slug}")
        .semantics(mergeDescendants = true) { contentDescription = "Browse ${platform.name}" }, 16.dp) {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val logo = platformLogo(platform.slug)
            if (logo != null) Box(Modifier.size(44.dp).background(androidx.compose.ui.graphics.Color(logo.brand), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = .18f), androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center) {
                Icon(androidx.compose.ui.res.painterResource(logo.drawable), null, Modifier.size(24.dp), tint = androidx.compose.ui.graphics.Color.White)
            } else Box(Modifier.size(44.dp).background(MojaLossColors.Forest, CircleShape), contentAlignment = Alignment.Center) {
                Text(platformMonogram(platform.name), color = MojaLossColors.OnForest, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(platform.name, style = MaterialTheme.typography.labelMedium, color = MojaLossColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PlatformTitlesScreen(
    platform: StreamingPlatform?, state: StreamingPlatformTitlesState, filter: PlatformFilter, onFilter: (PlatformFilter) -> Unit,
    onMore: () -> Unit, onRetry: () -> Unit, onTitle: (MediaTitle) -> Unit, onBack: () -> Unit,
) {
    val name = platform?.name ?: "Platform"
    val all = remember(state) { state.movies + state.series }
    val titles = remember(state, filter) { applyPlatformFilter(state, filter) }
    val genres = remember(all) { platformGenres(all) }
    val ratings = remember(all) { hasRatings(all) }
    var sheet by remember { mutableStateOf(false) }
    val hasMore = when (filter.kind) { MediaKind.MOVIE -> state.moviesNext != null; MediaKind.SERIES -> state.seriesNext != null; else -> state.moviesNext != null || state.seriesNext != null }
    Column(Modifier.fillMaxSize().testTag("platform-titles-screen")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.v4Round()) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
            Text(name, style = MaterialTheme.typography.titleLarge, color = MojaLossColors.Ink, modifier = Modifier.weight(1f).semantics { heading() })
            IconButton(onClick = { sheet = true }, modifier = Modifier.v4Round().testTag("platform-filters")) {
                Icon(Icons.AutoMirrored.Filled.List, if (filter.isDefault) "Filters" else "Filters (active)",
                    tint = if (filter.isDefault) MojaLossColors.Ink else MojaLossColors.Forest)
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(null to "All", MediaKind.MOVIE to "Movies", MediaKind.SERIES to "Series").forEach { (kind, label) ->
                FilterChip(colors = v4ChipColors(), shape = androidx.compose.foundation.shape.CircleShape, selected = filter.kind == kind, onClick = { onFilter(filter.copy(kind = kind)) }, label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("platform-kind-${kind?.name ?: "ALL"}"))
            }
            AssistChip(shape = androidx.compose.foundation.shape.CircleShape, onClick = { sheet = true }, label = { Text(filter.sort.label) }, modifier = Modifier.heightIn(min = 48.dp))
            filter.genre?.let { g -> InputChip(selected = true, onClick = { onFilter(filter.copy(genre = null)) }, label = { Text(g) },
                trailingIcon = { Icon(Icons.Filled.Close, "Clear genre", Modifier.size(16.dp)) }, modifier = Modifier.heightIn(min = 48.dp)) }
            if (filter.yearFrom != null || filter.yearTo != null) InputChip(selected = true, onClick = { onFilter(filter.copy(yearFrom = null, yearTo = null)) },
                label = { Text("${filter.yearFrom ?: "…"}–${filter.yearTo ?: "…"}") },
                trailingIcon = { Icon(Icons.Filled.Close, "Clear years", Modifier.size(16.dp)) }, modifier = Modifier.heightIn(min = 48.dp))
        }
        LazyVerticalGrid(GridCells.Adaptive(posterMinimumWidth(120.dp)), Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.status == ContentStatus.LOADING && all.isEmpty()) items(6) { SkeletonCard() }
            items(titles, key = { it.id }) { title -> PosterCard(title, { onTitle(title) }, Modifier.testTag("platform-grid-${title.id}")) }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    when {
                        state.status == ContentStatus.ERROR -> {
                            Text(state.message ?: "Couldn’t load $name.", color = MojaLossColors.SecondaryInk)
                            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text("Retry") }
                        }
                        state.status == ContentStatus.READY && titles.isEmpty() && !hasMore ->
                            Text(if (filter.isDefault) "Nothing from $name is in your library yet." else "No titles match these filters.",
                                color = MojaLossColors.SecondaryInk, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (hasMore && state.status != ContentStatus.LOADING) TextButton(onClick = onMore, enabled = !state.loadingMore,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("platform-load-more")) { Text(if (state.loadingMore) "Loading…" else "Load more") }
                }
            }
        }
    }
    if (sheet) androidx.compose.material3.ModalBottomSheet(onDismissRequest = { sheet = false }) {
        PlatformFilterSheet(filter, genres, ratings, onFilter)
    }
}

@Composable
private fun PlatformFilterSheet(filter: PlatformFilter, genres: List<String>, ratings: Boolean, onFilter: (PlatformFilter) -> Unit) {
    val years = (java.time.Year.now().value downTo 1950).toList()
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        com.mojaloss.core.ui.V4SectionLabel("Sort by")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PlatformSort.entries.filter { it != PlatformSort.RATING || ratings }.forEach { sort ->
                FilterChip(colors = v4ChipColors(), shape = androidx.compose.foundation.shape.CircleShape, selected = filter.sort == sort, onClick = { onFilter(filter.copy(sort = sort)) }, label = { Text(sort.label) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        if (genres.isNotEmpty()) {
            com.mojaloss.core.ui.V4SectionLabel("Genre")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(colors = v4ChipColors(), shape = androidx.compose.foundation.shape.CircleShape, selected = filter.genre == null, onClick = { onFilter(filter.copy(genre = null)) }, label = { Text("Any") }, modifier = Modifier.heightIn(min = 48.dp))
                genres.forEach { g -> FilterChip(colors = v4ChipColors(), shape = androidx.compose.foundation.shape.CircleShape, selected = filter.genre == g, onClick = { onFilter(filter.copy(genre = g)) }, label = { Text(g) }, modifier = Modifier.heightIn(min = 48.dp)) }
            }
        }
        com.mojaloss.core.ui.V4SectionLabel("Release years")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val now = years.first()
            listOf("Any" to (null to null), "This year" to (now to now), "Last 3 years" to (now - 2 to now), "2020s" to (2020 to 2029),
                "2010s" to (2010 to 2019), "2000s" to (2000 to 2009), "Before 2000" to (null to 1999)).forEach { (label, range) ->
                FilterChip(colors = v4ChipColors(), shape = androidx.compose.foundation.shape.CircleShape, selected = filter.yearFrom == range.first && filter.yearTo == range.second,
                    onClick = { onFilter(filter.copy(yearFrom = range.first, yearTo = range.second)) }, label = { Text(label) }, modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        TextButton(onClick = { onFilter(PlatformFilter()) }, enabled = !filter.isDefault, modifier = Modifier.heightIn(min = 48.dp)) { Text("Reset filters") }
        Spacer(Modifier.height(24.dp))
    }
}

package com.mojaloss.app.feature.ui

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

/** Hidden entirely while loading, empty, or failed: Home never shows a broken platform row. */
@Composable
internal fun StreamingPlatformRow(state: StreamingPlatformsState, onRequest: (() -> Unit)?, onSelect: ((StreamingPlatform) -> Unit)?) {
    LaunchedEffect(Unit) { onRequest?.invoke() }
    if (state.platforms.isEmpty()) return
    Column(Modifier.testTag("home-streaming-platforms"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeading("Platforms")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.platforms, key = { it.id }) { platform -> PlatformLogoButton(platform) { onSelect?.invoke(platform) } }
        }
    }
}

@Composable
private fun PlatformLogoButton(platform: StreamingPlatform, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val motion = LocalMotionPolicy.current
    GlassSurface(Modifier.width(96.dp).motionPressFeedback(interactions, motion)
        .clickable(interactionSource = interactions, indication = ripple(), onClickLabel = "Browse ${platform.name}", onClick = onClick)
        .testTag("platform-logo-${platform.slug}")
        .semantics(mergeDescendants = true) { contentDescription = "${platform.name}, ${platform.count} titles" }, 16.dp) {
        Column(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(44.dp).background(MojaLossColors.Forest, CircleShape), contentAlignment = Alignment.Center) {
                Text(platformMonogram(platform.name), color = MojaLossColors.OnForest, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(platform.name, style = MaterialTheme.typography.labelMedium, color = MojaLossColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun PlatformTitlesScreen(
    platform: StreamingPlatform?, state: StreamingPlatformTitlesState,
    onKind: (MediaKind) -> Unit, onMore: () -> Unit, onRetry: () -> Unit, onTitle: (MediaTitle) -> Unit, onBack: () -> Unit,
) {
    val name = platform?.name ?: "Platform"
    Column(Modifier.fillMaxSize().testTag("platform-titles-screen")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
            Text(name, style = MaterialTheme.typography.titleLarge, color = MojaLossColors.Ink, modifier = Modifier.semantics { heading() })
        }
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(MediaKind.MOVIE to "Movies", MediaKind.SERIES to "Series").forEach { (kind, label) ->
                FilterChip(selected = state.kind == kind, onClick = { onKind(kind) }, label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("platform-kind-${kind.name}"))
            }
        }
        LazyVerticalGrid(GridCells.Adaptive(posterMinimumWidth(120.dp)), Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.status == ContentStatus.LOADING && state.titles.isEmpty()) items(6) { SkeletonCard() }
            items(state.titles, key = { it.id }) { title -> PosterCard(title, { onTitle(title) }, Modifier.testTag("platform-grid-${title.id}")) }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    when {
                        state.status == ContentStatus.ERROR -> {
                            Text(state.message ?: "Couldn’t load ${name}.", color = MojaLossColors.SecondaryInk)
                            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text("Retry") }
                        }
                        state.status == ContentStatus.READY && state.titles.isEmpty() && state.nextPage == null ->
                            Text("No ${if (state.kind == MediaKind.SERIES) "series" else "movies"} from $name are in your library yet.",
                                color = MojaLossColors.SecondaryInk, style = MaterialTheme.typography.bodyMedium)
                        state.nextPage != null -> TextButton(onClick = onMore, enabled = !state.loadingMore,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("platform-load-more")) {
                            Text(if (state.loadingMore) "Loading…" else "Load more")
                        }
                    }
                }
            }
        }
    }
}

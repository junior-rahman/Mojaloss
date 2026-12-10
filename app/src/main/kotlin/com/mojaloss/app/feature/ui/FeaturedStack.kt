package com.mojaloss.app.feature.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.BitmapImage
import coil3.Image
import coil3.compose.AsyncImage
import coil3.request.allowHardware
import com.mojaloss.core.model.MediaKind
import com.mojaloss.core.model.MediaTitle
import com.mojaloss.core.ui.MojaLossColors
import com.mojaloss.core.ui.motion.LocalMotionPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Portrait release cards translate directly with the finger; their artwork colors the backdrop. */
@Composable
internal fun FeaturedCarousel(
    titles: List<MediaTitle>,
    onTitle: (MediaTitle) -> Unit,
    onSeeAll: (() -> Unit)? = null,
    selectedId: String? = null,
    onSelectedIdChange: (String) -> Unit = {},
    active: Boolean = true,
    onBackdropColorChange: (Color) -> Unit = {},
) {
    val featured = titles.distinctBy { it.id }
    if (featured.isEmpty()) return
    val ids = featured.map { it.id }
    val artworkKeys = featured.map(::heroArtworkIdentity)
    var retainedId by rememberSaveable { mutableStateOf(selectedId ?: featured.first().id) }
    val pager = rememberPagerState(initialPage = featuredRetainedPage(ids, selectedId, 0)) {
        featured.size + if (onSeeAll != null) 1 else 0
    }
    val scope = rememberCoroutineScope()
    val motion = LocalMotionPolicy.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val colors = remember { mutableStateMapOf<HeroArtworkIdentity, Color>() }
    var terminalDispatched by remember { mutableStateOf(false) }
    var terminalGesture by remember { mutableStateOf(false) }
    val latestFeatured by rememberUpdatedState(featured)
    val latestSelection by rememberUpdatedState(onSelectedIdChange)
    val latestSeeAll by rememberUpdatedState(onSeeAll)
    val latestActive by rememberUpdatedState(active)
    val latestBackdrop by rememberUpdatedState(onBackdropColorChange)
    val latestOpenTitle by rememberUpdatedState(onTitle)
    val visiblePage = pager.currentPage.coerceIn(0, featured.lastIndex)
    val canInteract = active && !terminalDispatched

    fun exploreReleases(): Boolean {
        val action = latestSeeAll ?: return false
        if (!latestActive || terminalDispatched) return false
        terminalDispatched = true
        terminalGesture = false
        action()
        return true
    }

    fun moveTo(page: Int): Boolean {
        if (!latestActive || terminalDispatched || pager.isScrollInProgress || page !in latestFeatured.indices) return false
        scope.launch {
            if (motion.animationsEnabled) pager.animateScrollToPage(page, animationSpec = tween(motion.transitionDurationMillis))
            else pager.scrollToPage(page)
        }
        return true
    }

    fun dispatchTitle(id: String) {
        if (!latestActive || terminalDispatched || pager.isScrollInProgress) return
        val title = latestFeatured.firstOrNull { it.id == id } ?: return
        latestOpenTitle(title)
    }

    // Identity, not numeric index, owns selection across refresh/reorder and navigation.
    LaunchedEffect(ids, selectedId) {
        val wanted = selectedId?.takeIf { it in ids } ?: retainedId
        val target = featuredRetainedPage(ids, wanted, pager.settledPage)
        if (pager.currentPage != target || pager.currentPageOffsetFraction != 0f) pager.scrollToPage(target)
        retainedId = ids[target]
        latestSelection(ids[target])
    }
    LaunchedEffect(artworkKeys) { colors.keys.retainAll(artworkKeys.toSet()) }
    LaunchedEffect(pager) {
        pager.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> if (latestActive) terminalGesture = true
                is DragInteraction.Cancel -> terminalGesture = false
                else -> Unit
            }
        }
    }
    LaunchedEffect(pager, active) {
        if (!active) {
            pager.stopScroll()
            pager.scrollToPage(featuredRetainedPage(ids, retainedId, pager.settledPage))
            terminalGesture = false
            terminalDispatched = false
        } else {
            // A saved terminal tile must never navigate again on returning to Home.
            if (pager.currentPage >= featured.size) pager.scrollToPage(featured.lastIndex)
            terminalDispatched = false
            var observedMotion = false
            snapshotFlow { pager.settledPage to pager.isScrollInProgress }.distinctUntilChanged().collect { (page, scrolling) ->
                if (scrolling) observedMotion = true
                if (!scrolling && latestActive) {
                    val title = latestFeatured.getOrNull(page)
                    if (title != null) {
                        retainedId = title.id
                        latestSelection(title.id)
                        if (observedMotion) terminalGesture = false
                    } else if (observedMotion && terminalGesture && page == latestFeatured.size) exploreReleases()
                    observedMotion = false
                }
            }
        }
    }

    val fallback = MojaLossColors.Sage
    val position = if (motion.animationsEnabled)
        featuredColorPosition(pager.currentPage, pager.currentPageOffsetFraction, featured.size)
    else featuredColorPosition(pager.settledPage, 0f, featured.size)
    val fromColor = colors[heroArtworkIdentity(featured[position.from])] ?: fallback
    val toColor = colors[heroArtworkIdentity(featured[position.to])] ?: fallback
    val blendedColor = lerp(fromColor, toColor, position.fraction)
    // Directly follow a swipe. Only a late image decode softly introduces its color.
    val backdropColor by animateColorAsState(blendedColor,
        animationSpec = if (motion.animationsEnabled && !pager.isScrollInProgress) tween(180) else snap(), label = "release backdrop")
    LaunchedEffect(backdropColor, active) { if (active) latestBackdrop(backdropColor) }

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cardWidth = featuredCardWidth(maxWidth.value).dp
        val textWidth = with(density) { (cardWidth - 28.dp).roundToPx().coerceAtLeast(1) }
        val titleStyle = MaterialTheme.typography.titleLarge
        val metadataStyle = MaterialTheme.typography.labelMedium
        val largestCaption = remember(featured, textWidth, density.density, density.fontScale, titleStyle, metadataStyle) {
            featured.maxOf { title ->
                textMeasurer.measure(title.title, titleStyle, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, constraints = Constraints(maxWidth = textWidth)).size.height +
                    textMeasurer.measure(heroMetadata(title), metadataStyle, maxLines = 2,
                        overflow = TextOverflow.Ellipsis, constraints = Constraints(maxWidth = textWidth)).size.height
            }
        }
        val captionHeight = with(density) { largestCaption.toDp() } + 32.dp
        val cardHeight = featuredCardHeight(cardWidth.value, captionHeight.value).dp
        HorizontalPager(state = pager, pageSize = PageSize.Fixed(cardWidth), pageSpacing = 8.dp,
            // Let the final title/terminal tile reach the same leading snap position.
            contentPadding = PaddingValues(end = (maxWidth - cardWidth).coerceAtLeast(0.dp)),
            beyondViewportPageCount = 1, userScrollEnabled = canInteract,
            flingBehavior = PagerDefaults.flingBehavior(pager,
                snapAnimationSpec = if (motion.animationsEnabled) tween(motion.transitionDurationMillis) else snap()),
            modifier = Modifier.fillMaxWidth().height(cardHeight).testTag("featured-pager").semantics {
                stateDescription = "New releases. Featured card ${visiblePage + 1} of ${featured.size}"
                customActions = buildList {
                    if (!canInteract) return@buildList
                    if (visiblePage > 0) add(CustomAccessibilityAction("Previous featured card") { moveTo(visiblePage - 1) })
                    if (visiblePage < featured.lastIndex) add(CustomAccessibilityAction("Next featured card") { moveTo(visiblePage + 1) })
                    if (onSeeAll != null) add(CustomAccessibilityAction("Explore all new releases") { exploreReleases() })
                }
            },
            key = { page -> featured.getOrNull(page)?.id?.let { "title:$it" } ?: "all-releases" }) { page ->
            val title = featured.getOrNull(page)
            if (title != null) {
                val identity = heroArtworkIdentity(title)
                HeroArtworkCard(title, cardHeight, Modifier.testTag("featured-card-${title.id}"),
                    canInteract && !pager.isScrollInProgress,
                    { dispatchTitle(title.id) },
                    sampleColor = colors[identity] == null, onColor = { colors[identity] = it })
            } else AllReleasesCard(cardHeight, canInteract, { exploreReleases() })
        }
    }
}

@Composable
private fun HeroArtworkCard(title: MediaTitle, height: Dp, modifier: Modifier, interactive: Boolean,
    onTitle: () -> Unit,
    sampleColor: Boolean, onColor: (Color) -> Unit) {
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(18.dp))
        .border(1.dp, Color.White.copy(alpha = .18f), RoundedCornerShape(18.dp))
        .clickable(enabled = interactive, onClickLabel = "Open ${title.title}", onClick = onTitle)
        .semantics { contentDescription = "Details for ${title.title}" }) {
        HeroPortraitArtwork(title, sampleColor, onColor)
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().testTag("featured-caption-${title.id}")) {
            Spacer(Modifier.fillMaxWidth().height(36.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .80f)))))
            Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = .80f)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title.title, style = MaterialTheme.typography.titleLarge, color = Color.White,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(heroMetadata(title), style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = .95f),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HeroPortraitArtwork(title: MediaTitle, sampleColor: Boolean, onColor: (Color) -> Unit) {
    val url = title.posterUrl ?: title.backdropUrl
    val latestColor by rememberUpdatedState(onColor)
    var decoded by remember(heroArtworkIdentity(title)) { mutableStateOf<Image?>(null) }
    LaunchedEffect(decoded, sampleColor) {
        val image = decoded
        if (sampleColor && image != null) {
            val color = withContext(Dispatchers.Default) {
                runCatching {
                    if (image.width <= 0 || image.height <= 0) return@runCatching null
                    val sample = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
                    try {
                        val canvas = Canvas(sample)
                        if (image is BitmapImage) {
                            canvas.drawBitmap(image.bitmap, null, Rect(0, 0, 48, 48), Paint(Paint.FILTER_BITMAP_FLAG))
                        } else {
                            canvas.scale(48f / image.width, 48f / image.height)
                            image.draw(canvas)
                        }
                        val pixels = IntArray(sample.width * sample.height)
                        sample.getPixels(pixels, 0, sample.width, 0, 0, sample.width, sample.height)
                        featuredDominantColor(pixels)?.let(::Color)
                    } finally {
                        // This bitmap is always our own allocation; Coil retains its original.
                        sample.recycle()
                    }
                }.getOrNull()
            }
            color?.let(latestColor)
            decoded = null
        }
    }
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFB7CEC0), Color(0xFF2A5A49))))) {
        Icon(if (title.kind == MediaKind.SERIES) Icons.Outlined.LiveTv else Icons.Outlined.Movie,
            null, Modifier.align(Alignment.Center).size(36.dp), tint = Color.White.copy(alpha = .75f))
        if (!url.isNullOrBlank()) {
            val baseRequest = artworkRequest(url, title.artworkHeaders)
            val request = remember(baseRequest) { baseRequest.newBuilder().allowHardware(false).build() }
            AsyncImage(model = request, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                onSuccess = { if (sampleColor) decoded = it.result.image })
        }
    }
}

@Composable
private fun AllReleasesCard(height: Dp, enabled: Boolean, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(18.dp)).background(MojaLossColors.NavigationGlass)
        .clickable(enabled = enabled, onClickLabel = "Explore all new releases", onClick = onClick)
        .testTag("featured-all-releases"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(30.dp), tint = MojaLossColors.Forest)
        Spacer(Modifier.height(12.dp))
        Text("All new releases", style = MaterialTheme.typography.titleMedium, color = MojaLossColors.Ink)
    }
}

private fun heroMetadata(title: MediaTitle) = listOf(titleMetadata(title), durationLabel(title.runtimeMs)).filter(String::isNotBlank).joinToString(" · ")

/** This small in-memory cache is scoped to Home and cleared on account changes. */
private data class HeroArtworkIdentity(val titleId: String, val url: String?, val headers: Map<String, String>)
private fun heroArtworkIdentity(title: MediaTitle) = HeroArtworkIdentity(title.id, title.posterUrl ?: title.backdropUrl, title.artworkHeaders)

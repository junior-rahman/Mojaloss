package com.mojaloss.app.feature.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mojaloss.core.model.MediaTitle
import com.mojaloss.core.ui.motion.LocalMotionPolicy
import com.mojaloss.core.ui.motion.motionPressFeedback

/** Verified website rank or server collection membership; no invented popularity scores. */
@Composable
internal fun TrendingCard(title: MediaTitle, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val motion = LocalMotionPolicy.current
    val shape = RoundedCornerShape(18.dp)
    Box(modifier.aspectRatio(3f / 2f).motionPressFeedback(interaction, motion).clip(shape)
        .border(1.dp, Color.White.copy(alpha = .18f), shape)
        .clickable(interactionSource = interaction, indication = ripple(), onClickLabel = "Open ${title.title}", onClick = onClick)
        .testTag("trending-card-${title.id}").semantics(mergeDescendants = true) {
            contentDescription = "Trending · ${title.title} · ${titleMetadata(title)}"
        }) {
        TitleArtwork(title, Modifier.fillMaxSize(), backdrop = true)
        title.trendingRank?.let { rank ->
            Text("#$rank", Modifier.align(Alignment.TopStart).padding(10.dp)
                .background(Color.Black.copy(alpha = .78f), RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 5.dp),
                color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()) {
            Spacer(Modifier.fillMaxWidth().height(42.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .8f)))))
            Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = .8f)).padding(12.dp)
                .testTag("trending-caption-${title.id}"), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(titleMetadata(title), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = .93f),
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

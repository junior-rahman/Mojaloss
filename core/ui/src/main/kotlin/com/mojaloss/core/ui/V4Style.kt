package com.mojaloss.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Home v4 design tokens shared by every screen. */
object V4 {
    val Mint = Color(0xFFD5E8D4)
    val MintInk = Color(0xFF14301F)
}

/** v4 round glass control: 48 dp target, frosted fill, hairline rim. On artwork it turns dark/white. */
@Composable
fun Modifier.v4Round(onArt: Boolean = false): Modifier = this.size(48.dp).clip(CircleShape)
    .background(if (onArt) Color.Black.copy(alpha = .4f) else MojaLossColors.ControlGlass.copy(alpha = .6f))
    .border(.75.dp, if (onArt) Color.White.copy(alpha = .28f) else MojaLossColors.GlassRim.copy(alpha = .5f), CircleShape)

/** v4 screen title: 22 sp bold, single line with ellipsis (safe at 1.3x font). */
@Composable
fun V4Title(text: String, modifier: Modifier = Modifier) = Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold), color = MojaLossColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)

/** v4 uppercase section label. */
@Composable
fun V4SectionLabel(text: String, modifier: Modifier = Modifier) = Text(text.uppercase(), modifier.semantics { heading() }, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = .8.sp), color = MojaLossColors.SecondaryInk, maxLines = 2, overflow = TextOverflow.Ellipsis)

/** v4 pill chip colours: transparent with rim, Sage when selected. */
@Composable
fun v4ChipColors() = FilterChipDefaults.filterChipColors(containerColor = Color.Transparent, labelColor = MojaLossColors.Ink, iconColor = MojaLossColors.Ink,
    selectedContainerColor = MojaLossColors.Sage, selectedLabelColor = MojaLossColors.SelectedInk, selectedLeadingIconColor = MojaLossColors.SelectedInk)

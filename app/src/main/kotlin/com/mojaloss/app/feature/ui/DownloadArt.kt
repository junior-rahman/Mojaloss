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


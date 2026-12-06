package com.mojaloss.app.feature.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.mojaloss.core.model.ContentStatus
import com.mojaloss.core.model.ServerProfileState
import com.mojaloss.core.ui.GlassSurface
import com.mojaloss.core.ui.MojaLossColors
import java.text.DateFormat
import java.util.Date

/** Every displayed field comes from the current connected server's profile. */
@Composable
internal fun ServerProfileSection(state: ServerProfileState, onRetry: () -> Unit) {
    GlassSurface(Modifier.fillMaxWidth().testTag("server-profile")) {
        Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val profile = state.profile
            if (profile == null && state.status == ContentStatus.LOADING) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.semantics { contentDescription = "Loading profile" }) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    Text("Loading your profile…", color = MojaLossColors.SecondaryInk)
                }
            }
            if (profile != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(56.dp).clip(CircleShape).background(MojaLossColors.NavigationGlass), contentAlignment = Alignment.Center) {
                        Text(profileInitials(profile.displayName), style = MaterialTheme.typography.titleLarge, color = MojaLossColors.Forest)
                        profile.imageUrl?.takeIf(String::isNotBlank)?.let { image -> AsyncImage(artworkRequest(image, profile.artworkHeaders),
                            contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(profile.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 3,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("server-profile-name"))
                        profile.isAdministrator?.let { admin -> Text(if (admin) "Administrator" else "Member",
                            style = MaterialTheme.typography.labelMedium, color = MojaLossColors.SecondaryInk) }
                    }
                    IconButton(onClick = onRetry, enabled = !state.isRefreshing && state.status != ContentStatus.LOADING,
                        modifier = Modifier.size(48.dp).testTag("server-profile-refresh")) {
                        if (state.isRefreshing) CircularProgressIndicator(Modifier.size(20.dp).semantics { contentDescription = "Refreshing profile" }, strokeWidth = 2.dp)
                        else Icon(Icons.Outlined.Refresh, "Refresh profile", tint = MojaLossColors.Forest)
                    }
                }
                profile.lastLoginAtEpochMs?.takeIf { it > 0 }?.let { ProfileDate("Last sign-in", it) }
                profile.lastActiveAtEpochMs?.takeIf { it > 0 }?.let { ProfileDate("Last active", it) }
            }
            if (state.status in setOf(ContentStatus.ERROR, ContentStatus.OFFLINE)) {
                Text(state.message ?: "Your profile could not load.", style = MaterialTheme.typography.bodyMedium,
                    color = MojaLossColors.SecondaryInk, modifier = Modifier.testTag("server-profile-error"))
                TextButton(onClick = onRetry, enabled = !state.isRefreshing,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("server-profile-retry")) { Text("Retry profile") }
            } else if (profile == null && state.status == ContentStatus.READY) {
                Text("Profile information is not available from this server.", color = MojaLossColors.SecondaryInk)
                TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text("Refresh profile") }
            }
        }
    }
}

@Composable
private fun ProfileDate(label: String, epochMs: Long) {
    val display = remember(epochMs) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(epochMs)) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MojaLossColors.SecondaryInk)
        Text(display, style = MaterialTheme.typography.bodyMedium, color = MojaLossColors.Ink)
    }
}

internal fun profileInitials(name: String): String = name.trim().split(Regex("\\s+"))
    .filter(String::isNotBlank).take(2).joinToString("") { it.take(1).uppercase() }

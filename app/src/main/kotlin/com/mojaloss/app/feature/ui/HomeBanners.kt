package com.mojaloss.app.feature.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.mojaloss.app.update.AppUpdatePhase
import com.mojaloss.app.update.AppUpdateState
import com.mojaloss.core.ui.GlassSurface
import com.mojaloss.core.ui.MojaLossColors

/** Offline first (actionable now), then an available app update. Null = no banner. */
fun homeBanner(online: Boolean, update: AppUpdateState, onUpdate: () -> Unit, downloads: Int, onDownloads: () -> Unit): (@Composable () -> Unit)? = when {
    !online -> { { HomeBanner(Icons.Outlined.CloudOff, "You’re offline",
        if (downloads > 0) "Watch your $downloads downloaded ${if (downloads == 1) "title" else "titles"} while you’re away."
        else "Downloaded titles play without internet.", "Open Downloads", "home-offline-banner", onDownloads) } }
    update.phase in setOf(AppUpdatePhase.AVAILABLE, AppUpdatePhase.READY, AppUpdatePhase.DOWNLOADING) && update.release != null -> { {
        HomeBanner(Icons.Outlined.SystemUpdate, "Update available · ${update.release.versionName}",
            if (update.phase == AppUpdatePhase.READY) "Downloaded and verified. Tap to install." else "New version of MojaLoss is ready to download.",
            "View update", "home-update-banner", onUpdate) } }
    else -> null
}

@Composable
private fun HomeBanner(icon: ImageVector, title: String, body: String, action: String, tag: String, onClick: () -> Unit) {
    GlassSurface(Modifier.fillMaxWidth().testTag(tag), cornerRadius = 18.dp) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, Modifier.size(24.dp), tint = MojaLossColors.Forest)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MojaLossColors.Ink)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MojaLossColors.SecondaryInk)
            }
            TextButton(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) { Text(action) }
        }
    }
}

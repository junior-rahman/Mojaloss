package com.mojaloss.core.data

import com.mojaloss.core.model.ServerProfile
import com.mojaloss.core.model.SessionScope
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.imageApi
import org.jellyfin.sdk.api.client.extensions.userApi
import org.jellyfin.sdk.model.api.UserDto
import java.net.URI
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale
import java.util.UUID

internal suspend fun loadServerProfile(api: ApiClient, scope: SessionScope): ServerProfile =
    mapServerProfile(api.userApi.getCurrentUser().content, api, scope)

internal fun mapServerProfile(user: UserDto, api: ApiClient, scope: SessionScope): ServerProfile {
    require(user.id == UUID.fromString(scope.accountId)) { "The profile did not match the connected account." }
    val imageUrl = user.primaryImageTag?.takeIf { it.isNotBlank() }?.let { tag ->
        ServerUrls.sameOriginResource(scope.serverUrl, api.imageApi.getUserImageUrl(user.id, tag)).also { value ->
            require(URI(value).rawQuery.orEmpty().split('&').none {
                it.substringBefore('=').lowercase(Locale.ROOT) in setOf("api_key", "access_token", "token")
            }) { "The profile image address contained credentials." }
        }
    }
    return ServerProfile(
        accountId = user.id.toString(),
        displayName = user.name?.trim()?.takeIf { it.isNotEmpty() } ?: "Your profile",
        imageUrl = imageUrl,
        artworkHeaders = if (imageUrl == null) emptyMap() else mapOf("X-Emby-Token" to requireNotNull(api.accessToken)),
        lastLoginAtEpochMs = user.lastLoginDate.profileTimestamp(),
        lastActiveAtEpochMs = user.lastActivityDate.profileTimestamp(),
        isAdministrator = user.policy?.isAdministrator
    )
}

private fun LocalDateTime?.profileTimestamp(): Long? = this?.toInstant(ZoneOffset.UTC)?.toEpochMilli()

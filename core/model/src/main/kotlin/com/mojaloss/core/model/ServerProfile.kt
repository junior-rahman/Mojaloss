package com.mojaloss.core.model

// Reconstructed from the preserved 0.1.10 bytecode; not recovered original source.
data class ServerProfile(
    val accountId: String,
    val displayName: String,
    val imageUrl: String? = null,
    val artworkHeaders: Map<String, String> = emptyMap(),
    val lastLoginAtEpochMs: Long? = null,
    val lastActiveAtEpochMs: Long? = null,
    val isAdministrator: Boolean? = null
)

data class ServerProfileState(
    val status: ContentStatus = ContentStatus.LOADING,
    val profile: ServerProfile? = null,
    val message: String? = null,
    val isRefreshing: Boolean = false
)

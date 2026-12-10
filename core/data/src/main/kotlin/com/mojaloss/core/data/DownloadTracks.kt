package com.mojaloss.core.data

import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType

/** Optional unsupported tracks do not prevent playing the supported video/audio selection. */
internal fun hasPlayableDownloadTracks(streams: List<MediaStream>, supported: (MediaStream) -> Boolean): Boolean {
    val video = streams.filter { it.type == MediaStreamType.VIDEO }
    val audio = streams.filter { it.type == MediaStreamType.AUDIO }
    return video.any(supported) && (audio.isEmpty() || audio.any(supported))
}

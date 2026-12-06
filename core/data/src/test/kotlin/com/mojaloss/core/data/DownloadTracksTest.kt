package com.mojaloss.core.data

import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import org.junit.Assert.*
import org.junit.Test

class DownloadTracksTest {
    private val video = MediaStream(type = MediaStreamType.VIDEO, codec = "h264", isInterlaced = false,
        isDefault = true, isForced = false, isHearingImpaired = false, index = 0,
        isExternal = false, isTextSubtitleStream = false, supportsExternalStream = false)
    private val audio = video.copy(type = MediaStreamType.AUDIO, codec = "aac", index = 1)
    private val unsupported = audio.copy(codec = "truehd", index = 2)
    private fun supported(stream: MediaStream) = stream.codec in setOf("h264", "aac")
    @Test fun optionalUnsupportedAudioDoesNotRejectPlayableFile() {
        assertTrue(hasPlayableDownloadTracks(listOf(video, unsupported, audio), ::supported))
    }
    @Test fun noSupportedAudioStillRejectsFile() {
        assertFalse(hasPlayableDownloadTracks(listOf(video, unsupported), ::supported))
    }
    @Test fun silentVideoIsAllowedAndAudioOnlyIsRejected() {
        assertTrue(hasPlayableDownloadTracks(listOf(video), ::supported))
        assertFalse(hasPlayableDownloadTracks(listOf(audio), ::supported))
    }
    @Test fun unsupportedVideoCannotBeAdmittedBySupportedAudio() {
        assertFalse(hasPlayableDownloadTracks(listOf(video.copy(codec = "unknown"), audio), ::supported))
    }
}

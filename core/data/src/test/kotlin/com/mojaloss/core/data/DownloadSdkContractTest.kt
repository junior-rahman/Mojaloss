package com.mojaloss.core.data

import org.jellyfin.sdk.api.client.HttpClientOptions
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.okhttp.OkHttpFactory
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.DeviceInfo
import org.junit.Assert.*
import org.junit.Test
import java.net.URI
import java.util.UUID

class DownloadSdkContractTest {
    @Test fun authenticatedSdkBuildsTheExpectedCredentialFreeOriginalUrl() {
        val factory = OkHttpFactory()
        val base = ServerUrls.normalize("https://never-contact.example.test/jelly")
        val api = factory.create(base, "fixture-only-token", ClientInfo("download-test", "test"),
            DeviceInfo("test-device", "test"), HttpClientOptions(), factory)
        val item = UUID.fromString("00000000-0000-0000-0000-000000000001")
        val uri = URI(api.libraryApi.getDownloadUrl(item))
        assertNull(uri.rawQuery)
        assertEquals(URI(base).path + "Items/$item/Download", uri.path)
    }
}

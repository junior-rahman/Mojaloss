package com.mojaloss.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdatePolicyTest {
    private val release = AppUpdateRelease(12, "0.1.11", 26, "com.mojaloss.android.rebuild", "MojaLoss-Sage-0.1.11-debug.apk",
        38_000_000, "a".repeat(64), "Release notes", "https://github.com/JuelHossain/MojaLoss/releases/download/v0.1.11/MojaLoss-Sage-0.1.11-debug.apk", "")

    @Test fun exactAssetMustBelongToConfiguredRepositoryAndRelease() {
        assertTrue(AppUpdatePolicy.exactAssetUrl(release.downloadUrl, "JuelHossain", "MojaLoss", "v0.1.11", release.assetName))
        assertTrue(AppUpdatePolicy.exactAssetUrl(release.downloadUrl.replace("github.com/", "GITHUB.COM:443/"), "JuelHossain", "MojaLoss", "v0.1.11", release.assetName))
        listOf(
            release.downloadUrl.replace("https:", "http:"),
            release.downloadUrl.replace("github.com/", "github.com.evil.example/"),
            release.downloadUrl.replace("/MojaLoss/", "/AnotherApp/"),
            release.downloadUrl.replace("/v0.1.11/", "/v0.1.10/"),
            release.downloadUrl + "?target=another.apk",
            release.downloadUrl + "#fragment",
            release.downloadUrl.replace("github.com/", "github.com:8443/"),
            release.downloadUrl.replace("github.com/", "user@github.com/"),
        ).forEach { assertFalse(it, AppUpdatePolicy.exactAssetUrl(it, "JuelHossain", "MojaLoss", "v0.1.11", release.assetName)) }
    }

    @Test fun repositoryNameCaseFollowsGitHubButTagAndAssetStayExact() {
        val canonical = "https://github.com/junior-rahman/Mojaloss/releases/download/v0.1.9/MojaLoss-Sage-0.1.9-debug.apk"
        assertTrue(AppUpdatePolicy.exactAssetUrl(canonical, AppUpdateManager.DEFAULT_OWNER, AppUpdateManager.DEFAULT_REPO,
            "v0.1.9", "MojaLoss-Sage-0.1.9-debug.apk"))
        assertTrue(AppUpdatePolicy.exactAssetUrl(canonical, "Junior-Rahman", "MojaLoss", "v0.1.9", "MojaLoss-Sage-0.1.9-debug.apk"))
        listOf(
            canonical.replace("/v0.1.9/", "/V0.1.9/"),
            canonical.replace("/MojaLoss-Sage-0.1.9-debug.apk", "/mojaloss-sage-0.1.9-debug.apk"),
            canonical.replace("/junior-rahman/", "/another-owner/"),
            canonical.replace("/releases/download/", "/releases/download/extra/"),
        ).forEach {
            assertFalse(it, AppUpdatePolicy.exactAssetUrl(it, AppUpdateManager.DEFAULT_OWNER, AppUpdateManager.DEFAULT_REPO,
                "v0.1.9", "MojaLoss-Sage-0.1.9-debug.apk"))
        }
    }

    @Test fun redirectAdmissionRejectsHostSuffixTricksInsecureTransportAndCredentials() {
        assertTrue(AppUpdatePolicy.allowedTransferUrl("https://release-assets.githubusercontent.com/github-production-release-asset/1421546274/file?signature=temporary"))
        listOf("objects.githubusercontent.com", "github-releases.githubusercontent.com").forEach { host ->
            assertTrue(AppUpdatePolicy.allowedTransferUrl("https://$host/github-production-release-asset-2e65be/1421546274/file?signature=temporary"))
        }
        assertTrue(AppUpdatePolicy.allowedTransferUrl(release.downloadUrl))
        listOf("https://release-assets.githubusercontent.com.evil.example/file", "https://raw.githubusercontent.com/file",
            "http://github.com/file", "https://github.com:8443/file", "https://user:password@github.com/file",
            "file:///tmp/update.apk", "https://evil.example/update.apk", "https://github.com/file#other",
            "https://release-assets.githubusercontent.com/github-production-release-asset/1/file",
            "https://objects.githubusercontent.com/unexpected/file",
            release.downloadUrl.replace("/JuelHossain/", "/another-owner/"),
            release.downloadUrl.replace("/releases/download/", "/releases/download/../download/"),
            release.downloadUrl.replace("/v0.1.11/", "/v0.1.11%2F/"),
        ).forEach {
            assertFalse(it, AppUpdatePolicy.allowedTransferUrl(it))
        }
    }

    @Test fun metadataRejectsWrongAppDowngradeUnsupportedAndroidAndMissingHash() {
        AppUpdatePolicy.validate(release, release.applicationId, 11, 37)
        listOf(release.copy(applicationId = "com.other.app"), release.copy(applicationId = "com.mojaloss.android.debug"),
            release.copy(versionCode = 11), release.copy(versionCode = 10),
            release.copy(minSdk = 38), release.copy(minSdk = 0), release.copy(size = 0),
            release.copy(versionCode = Long.MAX_VALUE), release.copy(versionName = "preview"),
            release.copy(size = AppUpdatePolicy.MAX_APK_BYTES + 1), release.copy(sha256 = "abc"),
            release.copy(assetName = "../update.apk"), release.copy(assetName = "update.json"),
            release.copy(assetName = "MojaLoss-Sage-0.1.8-debug.apk"), release.copy(notes = "x".repeat(20_001))).forEach {
            expectRejected { AppUpdatePolicy.validate(it, release.applicationId, 11, 37) }
        }
    }

    @Test fun metadataAllowsOnlyPinnedRepositoryAliasesAndRepositoryId() {
        listOf("https://api.github.com/repos/junior-rahman/Mojaloss/releases/latest",
            "https://API.GITHUB.COM:443/repos/JuelHossain/MojaLoss/releases/latest",
            "https://api.github.com/repositories/1421546274/releases/latest").forEach {
            assertTrue(it, AppUpdatePolicy.allowedMetadataUrl(it))
        }
        listOf("https://api.github.com/repositories/123/releases/latest",
            "https://api.github.com/repos/other/Mojaloss/releases/latest",
            "https://api.github.com/repos/junior-rahman/Other/releases/latest",
            "https://api.github.com/repos/junior-rahman/Mojaloss/releases",
            "https://api.github.com/repos/junior-rahman/Mojaloss/releases/latest?token=secret",
            "https://api.github.com/repos/junior-rahman/Mojaloss/releases/../releases/latest").forEach {
            assertFalse(it, AppUpdatePolicy.allowedMetadataUrl(it))
        }
    }

    @Test fun renamedAssetRedirectMustKeepTagAndFilename() {
        val current = release.downloadUrl.replace("JuelHossain", "junior-rahman")
        assertTrue(AppUpdatePolicy.allowedTransferTarget(current, release.downloadUrl))
        assertFalse(AppUpdatePolicy.allowedTransferTarget(current.replace("v0.1.11", "v0.1.10"), release.downloadUrl))
        assertFalse(AppUpdatePolicy.allowedTransferTarget(current.replace(release.assetName, "other.apk"), release.downloadUrl))
        assertFalse(AppUpdatePolicy.allowedTransferTarget(current.replace("Mojaloss", "Other", true), release.downloadUrl))
    }

    @Test fun candidateMustMatchExactVersionPackageAndCurrentPinnedSigner() {
        val pin = setOf(AppUpdatePolicy.CERTIFICATE_SHA256)
        assertTrue(AppUpdatePolicy.validIdentity(release.applicationId, release.applicationId, 12, 12, pin, pin))
        assertFalse(AppUpdatePolicy.validIdentity("other", release.applicationId, 12, 12, pin, pin))
        assertFalse(AppUpdatePolicy.validIdentity("com.mojaloss.android.debug", release.applicationId, 12, 12, pin, pin))
        assertFalse(AppUpdatePolicy.validIdentity(release.applicationId, release.applicationId, 13, 12, pin, pin))
        assertFalse(AppUpdatePolicy.validIdentity(release.applicationId, release.applicationId, 12, 12, pin, setOf("wrong")))
        assertFalse(AppUpdatePolicy.validIdentity(release.applicationId, release.applicationId, 12, 12, setOf("wrong"), setOf("wrong")))
        assertFalse(AppUpdatePolicy.validIdentity(release.applicationId, release.applicationId, 12, 12, pin, pin + "another"))
        assertFalse(AppUpdatePolicy.validIdentity(release.applicationId, release.applicationId, 12, 12, emptySet(), emptySet()))
    }

    @Test fun originalLostSignerCannotUpdateTheSeparatelyPackagedRebuild() {
        assertEquals("3d7ae182c0cb3a7498fb654d3ac180fcd7b9c71742d0f22214bb521c36faeae6",
            AppUpdatePolicy.CERTIFICATE_SHA256)
        val rebuild = setOf(AppUpdatePolicy.CERTIFICATE_SHA256)
        val original = setOf("dd4c36aace6f8c030ea40a5783015040987c94e2353b7ea48ea8522d6152d9d1")
        assertFalse(AppUpdatePolicy.validIdentity(release.applicationId, release.applicationId, 12, 12, rebuild, original))
        assertFalse(AppUpdatePolicy.validIdentity(release.applicationId, release.applicationId, 12, 12, original, rebuild))
        assertFalse(AppUpdatePolicy.validIdentity(release.applicationId, release.applicationId, 12, 12, original, original))
    }

    @Test fun interimSignerUpdatesItselfButNotAcrossSigners() {
        val interim = setOf(AppUpdatePolicy.INTERIM_CERTIFICATE_SHA256)
        val pin = setOf(AppUpdatePolicy.CERTIFICATE_SHA256)
        assertTrue(AppUpdatePolicy.validIdentity(release.applicationId, release.applicationId, 12, 12, interim, interim))
        assertFalse(AppUpdatePolicy.validIdentity(release.applicationId, release.applicationId, 12, 12, interim, pin))
        assertFalse(AppUpdatePolicy.validIdentity(release.applicationId, release.applicationId, 12, 12, pin, interim))
    }

    @Test fun releaseAssetNamesAreAccepted() {
        AppUpdatePolicy.validate(release.copy(assetName = "MojaLoss-0.1.11-release.apk"), release.applicationId, 11, 36)
    }

    @Test fun storageKeepsReserveAndDoesNotOverflowOnLargeValues() {
        val needed = release.size + AppUpdatePolicy.DISK_RESERVE_BYTES
        assertTrue(AppUpdatePolicy.hasSpace(needed, release.size))
        assertFalse(AppUpdatePolicy.hasSpace(needed - 1, release.size))
        assertTrue(AppUpdatePolicy.hasSpace(Long.MAX_VALUE, release.size))
        assertFalse(AppUpdatePolicy.hasSpace(Long.MAX_VALUE, Long.MAX_VALUE))
        assertFalse(AppUpdatePolicy.hasSpace(-1, release.size))
    }

    @Test fun digestIsRealSha256AndUnsafePathComponentsAreRejected() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", AppUpdatePolicy.digest("abc".toByteArray()))
        listOf("..", ".", "../file", "owner/repo", "a?query", "a#hash", "", "name%2Fother").forEach {
            assertFalse(it, AppUpdatePolicy.validComponent(it))
        }
    }

    private fun expectRejected(block: () -> Unit) {
        try { block(); throw AssertionError("Expected update metadata to be rejected") }
        catch (_: IllegalArgumentException) { }
    }
}

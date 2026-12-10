package com.mojaloss.app.update

import java.net.URI
import java.security.MessageDigest
import java.util.Locale

enum class AppUpdatePhase {
    IDLE, CHECKING, NO_RELEASE, UP_TO_DATE, AVAILABLE, DOWNLOADING, VERIFYING, READY,
    INSTALL_PERMISSION, INSTALLER_OPENED, ERROR,
}

data class AppUpdateRelease(
    val versionCode: Long,
    val versionName: String,
    val minSdk: Int,
    val applicationId: String,
    val assetName: String,
    val size: Long,
    val sha256: String,
    val notes: String,
    val downloadUrl: String,
    val releaseUrl: String,
)

data class AppUpdateState(
    val phase: AppUpdatePhase = AppUpdatePhase.IDLE,
    val currentVersion: String = "",
    val release: AppUpdateRelease? = null,
    val downloadedBytes: Long = 0,
    val totalBytes: Long = 0,
    val message: String? = null,
)

/** Pure admission rules, kept separate from Android and network effects. */
internal object AppUpdatePolicy {
    const val MAX_APK_BYTES = 200L * 1024 * 1024
    const val DISK_RESERVE_BYTES = 64L * 1024 * 1024
    const val RELEASE_APPLICATION_ID = "com.mojaloss.android"
    // Active release signing key generated Dec 10, 2026 (PKCS12, alias mojaloss-release).
    const val RELEASE_CERTIFICATE_SHA256 = "ac00d76597b7b5b2d7d65e5dad514e0ae6355c8adf228a48f5e55b11981b7e3b"
    // ORIGINAL KEY (0.1.11-0.1.17), LOST on Dec 10, 2026 and never recoverable; retired from TRUSTED_SIGNERS.
    const val CERTIFICATE_SHA256 = "3d7ae182c0cb3a7498fb654d3ac180fcd7b9c71742d0f22214bb521c36faeae6"
    // 0.1.18+ interim box key. Android itself still refuses any update whose signer differs from
    // the installed one; this set only admits non-lost known signers.
    const val INTERIM_CERTIFICATE_SHA256 = "abe1e757e92aff257f4c545d18412e919ca13dc9347c30e5a35fc09398c5971a"
    val TRUSTED_SIGNERS = setOf(RELEASE_CERTIFICATE_SHA256, INTERIM_CERTIFICATE_SHA256)
    const val REPOSITORY_ID = 1421546274L
    const val REPOSITORY_OWNER = "junior-rahman"
    const val REPOSITORY_NAME = "Mojaloss"
    private val owners = setOf("juelhossain", REPOSITORY_OWNER)
    private val contentHosts = setOf("release-assets.githubusercontent.com", "objects.githubusercontent.com", "github-releases.githubusercontent.com")
    private val component = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,127}")
    private val hexDigest = Regex("[a-fA-F0-9]{64}")
    private val version = Regex("[0-9]+\\.[0-9]+\\.[0-9]+")
    private val contentPath = Regex("/github-production-release-asset(?:-[a-fA-F0-9]+)?/$REPOSITORY_ID/[A-Za-z0-9._-]+")

    fun validComponent(value: String): Boolean = component.matches(value) && value != "." && value != ".."

    /**
     * GitHub owner and repository names are case-insensitive, and release asset URLs use the
     * repository's own spelling. Tag and asset names must match exactly.
     */
    fun exactAssetUrl(url: String, owner: String, repo: String, tag: String, asset: String): Boolean =
        validComponent(owner) && validComponent(repo) && validComponent(tag) && validComponent(asset) &&
            runCatching {
                val uri = URI(url)
                val path = uri.rawPath.split('/')
                secureUri(uri) && uri.host.equals("github.com", true) && uri.rawQuery == null &&
                    path.size == 7 && path[0].isEmpty() && path[1].equals(owner, true) && path[2].equals(repo, true) &&
                    path.drop(3) == listOf("releases", "download", tag, asset)
            }.getOrDefault(false)

    fun knownRepository(owner: String, repo: String): Boolean =
        owner.lowercase(Locale.ROOT) in owners && repo.equals(REPOSITORY_NAME, true)

    fun exactRepositoryAssetUrl(url: String, tag: String, asset: String): Boolean =
        owners.any { exactAssetUrl(url, it, REPOSITORY_NAME, tag, asset) }

    /** The repository ID survives the verified account rename; no other API route is admitted. */
    fun allowedMetadataUrl(url: String, owner: String = REPOSITORY_OWNER, repo: String = REPOSITORY_NAME): Boolean = runCatching {
        val uri = URI(url)
        knownRepository(owner, repo) && secureUri(uri) && uri.host.equals("api.github.com", true) && uri.rawQuery == null &&
            (uri.rawPath == "/repositories/$REPOSITORY_ID/releases/latest" || owners.any {
                uri.rawPath.equals("/repos/$it/$REPOSITORY_NAME/releases/latest", true)
            })
    }.getOrDefault(false)

    /** Only the known repository's GitHub asset paths and release-asset CDN namespace. */
    fun allowedTransferUrl(url: String): Boolean = runCatching {
        val uri = URI(url)
        secureUri(uri) && when (uri.host.lowercase(Locale.ROOT)) {
            "github.com" -> {
                val path = uri.rawPath.split('/')
                uri.rawQuery == null && path.size == 7 && knownRepository(path[1], path[2]) &&
                    path[3] == "releases" && path[4] == "download" && validComponent(path[5]) && validComponent(path[6])
            }
            in contentHosts -> contentPath.matches(uri.rawPath) && (uri.rawQuery?.length ?: 0) <= 16_384
            else -> false
        }
    }.getOrDefault(false)

    /** A GitHub redirect must keep the exact tag and asset, including after an owner rename. */
    fun allowedTransferTarget(url: String, initial: String): Boolean = runCatching {
        val start = URI(initial)
        val target = URI(url)
        allowedTransferUrl(initial) && start.host.equals("github.com", true) && allowedTransferUrl(url) &&
            (!target.host.equals("github.com", true) || target.rawPath.split('/').drop(3) == start.rawPath.split('/').drop(3))
    }.getOrDefault(false)

    private fun secureUri(uri: URI): Boolean = uri.scheme.equals("https", true) && uri.host != null &&
        uri.port in setOf(-1, 443) && uri.rawUserInfo == null && uri.rawFragment == null &&
        uri.rawPath.isNotEmpty() && '%' !in uri.rawPath && '\\' !in uri.rawPath &&
        uri.rawPath == uri.normalize().rawPath

    fun validate(release: AppUpdateRelease, packageName: String, currentCode: Long, sdk: Int) {
        require(release.applicationId == RELEASE_APPLICATION_ID && release.applicationId == packageName) { "This update is for a different app." }
        require(release.versionCode in 1..Int.MAX_VALUE.toLong()) { "Invalid update version." }
        require(release.versionCode > currentCode) { "This update is already installed." }
        require(release.versionName.length <= 80 && version.matches(release.versionName)) { "Invalid update version." }
        require(release.minSdk in 26..sdk) { "This update needs a newer Android version." }
        require(release.size in 1..MAX_APK_BYTES) { "The update file size is not supported." }
        require(hexDigest.matches(release.sha256)) { "The update has no valid verification digest." }
        require(validComponent(release.assetName) && release.assetName.endsWith(".apk")) { "Invalid update file." }
        require(release.assetName in assetNames(release.versionName)) { "The update filename does not match its version." }
        require(release.notes.length <= 20_000) { "The update notes are too large." }
    }

    fun assetNames(version: String): Set<String> = setOf("MojaLoss-$version-release.apk")

    fun validIdentity(
        actualPackage: String, expectedPackage: String, actualCode: Long, expectedCode: Long,
        installedSigners: Set<String>, candidateSigners: Set<String>,
    ): Boolean = actualPackage == RELEASE_APPLICATION_ID && actualPackage == expectedPackage && actualCode == expectedCode &&
        installedSigners.size == 1 && installedSigners.single() in TRUSTED_SIGNERS && candidateSigners == installedSigners

    fun hasSpace(freeBytes: Long, expectedBytes: Long): Boolean = expectedBytes in 1..MAX_APK_BYTES &&
        freeBytes >= expectedBytes && freeBytes - expectedBytes >= DISK_RESERVE_BYTES

    fun digest(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }
}

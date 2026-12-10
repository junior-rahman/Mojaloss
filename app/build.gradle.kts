import org.gradle.api.GradleException
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Signing: read from a local, git-ignored keystore.properties or MOJALOSS_* env vars. Never commit secrets.
// Release builds require the dedicated PKCS12 release keystore (public cert ac00d765...; original rebuild key 3d7ae182... lost Dec 10, 2026).
// Final package (Juel, 2026-12-10 12:52 AM ET): com.mojaloss.android for release; debug uses .debug suffix for side-by-side installs.
val signingProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.isFile }?.inputStream()?.use(::load)
}
fun signingValue(key: String, env: String): String? =
    (signingProps.getProperty(key) ?: System.getenv(env))?.trim()?.takeIf { it.isNotEmpty() }

val signingStore = signingValue("storeFile", "MOJALOSS_STORE_FILE")
val signingStorePassword = signingValue("storePassword", "MOJALOSS_STORE_PASSWORD")
val signingKeyAlias = signingValue("keyAlias", "MOJALOSS_KEY_ALIAS")
val signingKeyPassword = signingValue("keyPassword", "MOJALOSS_KEY_PASSWORD")
val missingReleaseSigning = listOfNotNull(
    if (signingStore == null) "storeFile / MOJALOSS_STORE_FILE" else null,
    if (signingStorePassword == null) "storePassword / MOJALOSS_STORE_PASSWORD" else null,
    if (signingKeyAlias == null) "keyAlias / MOJALOSS_KEY_ALIAS" else null,
    if (signingKeyPassword == null) "keyPassword / MOJALOSS_KEY_PASSWORD" else null,
)
val hasReleaseSigning = missingReleaseSigning.isEmpty()

android {
    namespace = "com.mojaloss.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.mojaloss.android"
        minSdk = 26
        targetSdk = 36
        versionCode = 25
        versionName = "0.1.24"
        resValue("string", "app_name", "MojaLoss")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests.isIncludeAndroidResources = true; unitTests.all { it.systemProperty("design.out", System.getProperty("design.out") ?: layout.buildDirectory.dir("design").get().asFile.absolutePath) } }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    signingConfigs {
        if (hasReleaseSigning) create("release") {
            storeFile = file(signingStore!!)
            storePassword = signingStorePassword
            keyAlias = signingKeyAlias
            keyPassword = signingKeyPassword
        }
        if (signingStore != null) create("mojaloss") {
            storeFile = file(signingStore)
            storePassword = signingStorePassword
            keyAlias = signingKeyAlias
            keyPassword = signingKeyPassword
        }
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            resValue("string", "app_name", "MojaLoss Debug")
            signingConfigs.findByName("mojaloss")?.let { signingConfig = it }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Unsigned by default (never signed with a debug key); guarded below for release packaging tasks.
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
    packaging { resources.excludes += setOf("META-INF/AL2.0", "META-INF/LGPL2.1") }
}
kotlin { jvmToolchain(17) }
val robolectricSdks by configurations.creating { isTransitive = false }
val syncRobolectricSdks by tasks.registering(Sync::class) {
    from(robolectricSdks)
    into(layout.buildDirectory.dir("robolectric-sdks"))
}
dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:ui"))
    implementation(project(":core:data"))
    implementation(project(":core:player"))
    implementation(project(":core:downloads"))
    implementation(platform(libs.compose.bom))
    implementation(libs.androidx.core)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.window)
    implementation(libs.compose.material3)
    implementation(libs.compose.icons)
    implementation(libs.compose.preview)
    implementation(libs.navigation.runtime)
    implementation(libs.navigation.ui)
    implementation(libs.serialization.json)
    implementation(libs.coil.compose)
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    implementation(libs.coil.network)
    implementation(libs.coroutines.android)
    debugImplementation(libs.compose.tooling)
    testImplementation(libs.junit)
    testImplementation("org.robolectric:robolectric:4.17")
    robolectricSdks("org.robolectric:android-all-instrumented:15-robolectric-13954326-i7")
    testImplementation(libs.compose.ui.test)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.espresso)
    androidTestImplementation("androidx.test:runner:1.7.0")
    debugImplementation(libs.compose.test.manifest)
}

// Compose preview screenshots need the debug-only ui-test-manifest host activity.
tasks.withType<Test>().configureEach {
    dependsOn(syncRobolectricSdks)
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", layout.buildDirectory.dir("robolectric-sdks").get().asFile.absolutePath)
}
tasks.withType<Test>().matching { it.name.contains("Release") }.configureEach {
    filter.excludeTestsMatching("*DesignPreviewTest")
}

// Fail fast only when release packaging is requested without a complete release signing config.
gradle.taskGraph.whenReady {
    val releasePackagingRequested = allTasks.any { task ->
        task.project == project && (
            task.name == "assembleRelease" ||
            task.name == "bundleRelease" ||
            task.name == "packageRelease" ||
            task.name == "packageReleaseBundle"
        )
    }
    if (releasePackagingRequested) {
        if (missingReleaseSigning.isNotEmpty()) {
            throw GradleException(
                "Release signing configuration is incomplete. Missing: " +
                    missingReleaseSigning.joinToString(", ") +
                    ". Provide them via git-ignored keystore.properties or MOJALOSS_STORE_FILE, " +
                    "MOJALOSS_STORE_PASSWORD, MOJALOSS_KEY_ALIAS, and MOJALOSS_KEY_PASSWORD environment variables."
            )
        }
        if (!file(signingStore!!).isFile) {
            throw GradleException(
                "Release signing keystore file does not exist (configured via storeFile / MOJALOSS_STORE_FILE)."
            )
        }
    }
}

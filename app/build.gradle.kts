import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Signing: read from a local, git-ignored keystore.properties or MOJALOSS_* env vars. Never commit secrets.
// TODO(Juel): swap in the original rebuild key (cert 3d7ae182...) when recovered.
// Final package (Juel, 2026-12-10 12:52 AM ET): com.mojaloss.android for release; debug uses .debug suffix for side-by-side installs.
val signingProps = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.isFile }?.inputStream()?.use(::load)
}
fun signingValue(key: String, env: String): String? = signingProps.getProperty(key) ?: System.getenv(env)
val signingStore = signingValue("storeFile", "MOJALOSS_STORE_FILE")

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
        if (signingStore != null) create("mojaloss") {
            storeFile = file(signingStore)
            storePassword = signingValue("storePassword", "MOJALOSS_STORE_PASSWORD")
            keyAlias = signingValue("keyAlias", "MOJALOSS_KEY_ALIAS")
            keyPassword = signingValue("keyPassword", "MOJALOSS_KEY_PASSWORD")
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
            // Unsigned unless keystore.properties / env vars are present.
            signingConfigs.findByName("mojaloss")?.let { signingConfig = it }
        }
    }
    packaging { resources.excludes += setOf("META-INF/AL2.0", "META-INF/LGPL2.1") }
}
kotlin { jvmToolchain(17) }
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
    testImplementation(libs.compose.ui.test)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.espresso)
    androidTestImplementation("androidx.test:runner:1.7.0")
    debugImplementation(libs.compose.test.manifest)
}

// Compose preview screenshots need the debug-only ui-test-manifest host activity.
tasks.withType<Test>().matching { it.name.contains("Release") }.configureEach {
    filter.excludeTestsMatching("*DesignPreviewTest")
}

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}
android {
    namespace = "com.mojaloss.core.player"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    testOptions { unitTests.isIncludeAndroidResources = true }
}
kotlin { jvmToolchain(17) }
val robolectricSdk26 by configurations.creating { isTransitive = false; isCanBeConsumed = false }
val robolectricSdk28 by configurations.creating { isTransitive = false; isCanBeConsumed = false }
val syncRobolectricSdks by tasks.registering(Sync::class) {
    from(robolectricSdk26)
    from(robolectricSdk28)
    into(layout.buildDirectory.dir("robolectric-sdks"))
}
dependencies {
    implementation(project(":core:model"))
    implementation(libs.coroutines.android)
    api(libs.media3.exoplayer)
    api(libs.media3.ui)
    implementation(libs.media3.hls)
    implementation(libs.media3.dash)
    implementation(libs.media3.okhttp)
    api(libs.media3.session)
    testImplementation(libs.junit)
    testImplementation("org.robolectric:robolectric:4.17")
    robolectricSdk26("org.robolectric:android-all-instrumented:8.0.0_r4-robolectric-r1-i7")
    robolectricSdk28("org.robolectric:android-all-instrumented:9-robolectric-4913185-2-i7")
}
tasks.withType<Test>().configureEach {
    dependsOn(syncRobolectricSdks)
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", layout.buildDirectory.dir("robolectric-sdks").get().asFile.absolutePath)
}


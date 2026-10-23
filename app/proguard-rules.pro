# MojaLoss release keep rules (R8).
# kotlinx.serialization: keep generated serializers and companion lookups (nav routes, stored JSON).
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    static ** Companion;
    kotlinx.serialization.KSerializer serializer(...);
    *** $serializer;
}
-keepclasseswithmembers class **$$serializer { *; }
-dontnote kotlinx.serialization.**

# Jellyfin SDK models are (de)serialized reflectively by kotlinx/ktor.
-keep class org.jellyfin.sdk.model.** { *; }
-dontwarn org.jellyfin.sdk.**

# Components instantiated by the framework from the manifest are kept by AAPT; keep the
# application's provider interface used by the download service cast.
-keep class * implements com.mojaloss.core.downloads.DownloadRuntimeProvider

# OkHttp / Okio / jsoup / ktor platform warnings.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.slf4j.**
-dontwarn org.jspecify.annotations.**
-dontwarn java.lang.management.**
-dontwarn javax.annotation.**

# Keep line numbers so crash traces can be retraced with mapping.txt (source file name hidden).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

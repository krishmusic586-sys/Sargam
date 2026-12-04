# Sargam ProGuard / R8 Rules

# -------------------------------------------------------------------
# Line numbers and source attributes for crash reports
# -------------------------------------------------------------------
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# -------------------------------------------------------------------
# Manifest Components & Reflection Loading
# -------------------------------------------------------------------
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider
-keep class com.sargam.player.player.service.SargamMediaService { *; }
-keep class com.sargam.player.download.DownloadForegroundService { *; }

# -------------------------------------------------------------------
# AndroidX Media3 / ExoPlayer
# -------------------------------------------------------------------
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# -------------------------------------------------------------------
# Room Database
# -------------------------------------------------------------------
-keep class androidx.room.** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    public abstract <methods>;
}
-keep class com.sargam.player.data.local.entity.** { *; }
-keep class com.sargam.player.data.local.dao.** { *; }
-dontwarn androidx.room.paging.**

# -------------------------------------------------------------------
# Hilt / Dagger Dependency Injection
# -------------------------------------------------------------------
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keepclasseswithmembernames class * {
    @javax.inject.Inject <init>(...);
}
-keepclasseswithmembernames class * {
    @dagger.Provides <methods>;
}
-keep class * extends dagger.hilt.android.HiltAndroidApp
-keep @dagger.hilt.android.AndroidEntryPoint class * { *; }
-dontwarn dagger.hilt.**
-keep class hilt_aggregated_deps.** { *; }

# -------------------------------------------------------------------
# WorkManager Workers
# -------------------------------------------------------------------
-keep class * extends androidx.work.ListenableWorker {
    public <init>(...);
}
-keep class * extends androidx.work.Worker {
    public <init>(...);
}
-keep class androidx.work.** { *; }
-dontwarn androidx.work.**
-keep class com.sargam.player.download.DownloadWorker { *; }
-keep class com.sargam.player.download.** { *; }

# -------------------------------------------------------------------
# Kotlinx Serialization & JSON models
# -------------------------------------------------------------------
-keepattributes *Annotation*,InnerClasses,Signature
-dontnote kotlinx.serialization.SerializationKt
-keepclassmembers class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers @kotlinx.serialization.Serializable class * {
    *** Companion;
    public static *** serializer(...);
}
-keep @kotlinx.serialization.Serializable class * { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# -------------------------------------------------------------------
# Retrofit & OkHttp Networking
# -------------------------------------------------------------------
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }

# -------------------------------------------------------------------
# NewPipeExtractor & Downloader (YouTube Music Source)
# -------------------------------------------------------------------
-keep class org.schabi.newpipe.extractor.** { *; }
-keep interface org.schabi.newpipe.extractor.** { *; }
-dontwarn org.schabi.newpipe.extractor.**
-keep class org.mozilla.javascript.** { *; }
-dontwarn org.mozilla.javascript.**
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**
-keep class com.grack.nanojson.** { *; }
-dontwarn com.grack.nanojson.**
-dontwarn com.google.protobuf.**
-keep class com.google.protobuf.** { *; }

# -------------------------------------------------------------------
# Coil Image Loading
# -------------------------------------------------------------------
-keep class coil.** { *; }
-keep interface coil.** { *; }
-dontwarn coil.**

# -------------------------------------------------------------------
# AGSL Shader & Graphic Effects (Haze)
# -------------------------------------------------------------------
-keep class dev.chrisbanes.haze.** { *; }
-dontwarn dev.chrisbanes.haze.**
-keepclassmembers class * {
    @androidx.annotation.RequiresApi <methods>;
}

# -------------------------------------------------------------------
# Enums used by name (Download status, playback states, etc.)
# -------------------------------------------------------------------
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# -------------------------------------------------------------------
# DataStore Preferences
# -------------------------------------------------------------------
-keep class androidx.datastore.** { *; }
-dontwarn androidx.datastore.**

# -------------------------------------------------------------------
# JankStats Metrics
# -------------------------------------------------------------------
-keep class androidx.metrics.performance.** { *; }
-dontwarn androidx.metrics.performance.**

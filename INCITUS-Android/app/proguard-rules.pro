# INCITUS v3.0 - R8 rules

# Room entities / generated impls
-keep class com.incitus.data.db.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Media3 / ExoPlayer (consumer rules already shipped, keep for safety)
-dontwarn androidx.media3.**

# Kotlin metadata for reflection-free Compose is fine, but keep coroutines internals
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }
-dontwarn kotlinx.coroutines.**

# Keep FileProvider
-keep class androidx.core.content.FileProvider { *; }

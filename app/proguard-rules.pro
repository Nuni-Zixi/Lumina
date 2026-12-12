# Keep Room entities, enums, and settings models
-keep class com.lumina.downloader.data.** { *; }
-keep class com.lumina.downloader.proxy.ProxyNode { *; }
-keep class com.lumina.downloader.proxy.ProxyNode$* { *; }

# Keep libtorrent4j JNI & SWIG wrappers intact
-keep class org.libtorrent4j.** { *; }
-dontwarn org.libtorrent4j.**

# Keep Kyant Backdrop Liquid Glass shaders and modifiers
-keep class com.kyant.backdrop.** { *; }
-dontwarn com.kyant.backdrop.**

# OkHttp / Okio standard rules
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Keep Kotlin coroutines & serialization metadata needed at runtime
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class * extends androidx.room.RoomDatabase { *; }

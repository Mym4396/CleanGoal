# ==============================================================================
# CleanGoal (净球) Release R8 / ProGuard Rules
# ==============================================================================

# 1. Kotlinx Serialization (API DTOs & Type-Safe Navigation Routes)
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.cleangoal.app.**$$serializer { *; }
-keepclassmembers class com.cleangoal.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.cleangoal.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.cleangoal.app.data.remote.dto.** { *; }
-keep class com.cleangoal.app.core.navigation.Routes$** { *; }

# 2. Retrofit 2 & Service Interfaces
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep interface com.cleangoal.app.data.remote.FeedApiService { *; }
-keep interface com.cleangoal.app.data.remote.StatsApiService { *; }
-dontwarn retrofit2.**
-dontwarn kotlin.Unit

# 3. OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# 4. Room Database & Generated Implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.cleangoal.app.core.database.** { *; }

# 5. Media3 ExoPlayer
-dontwarn androidx.media3.**
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.ui.** { *; }

# 6. Haze Frosted-Glass Backdrop Blur
-dontwarn dev.chrisbanes.haze.**
-keep class dev.chrisbanes.haze.** { *; }

# 7. Coil Image Loader & GIF Decoders
-dontwarn coil.**
-keep class coil.decode.** { *; }

# 8. Jsoup HTML Cleaner
-keeppackagenames org.jsoup.nodes
-dontwarn org.jsoup.**

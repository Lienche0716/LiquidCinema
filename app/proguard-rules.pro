# LiquidCinema R8 / ProGuard keep rules

# Keep kotlinx.serialization annotations, serializers, and type-safe Navigation routes
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.liquidcinema.**$$serializer { *; }
-keepclassmembers class com.liquidcinema.** {
    *** Companion;
}
-keepclasseswithmembers class com.liquidcinema.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.liquidcinema.ui.navigation.** { *; }
-keep class com.liquidcinema.data.local.cache.** { *; }
-keep class com.liquidcinema.data.remote.**Dto { *; }

# Retrofit / OkHttp / Coroutines
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

# Kyant0 AndroidLiquidGlass Backdrop & Shapes (AGSL shaders + RenderEffect)
-keep class com.kyant.backdrop.** { *; }
-keep class com.kyant.shapes.** { *; }

# Media3 ExoPlayer & OkHttp DataSource
-dontwarn androidx.media3.**
-keep class androidx.media3.datasource.okhttp.** { *; }
-keep class androidx.media3.exoplayer.hls.** { *; }

# CameraX & ZXing
-dontwarn com.google.zxing.**
-keep class androidx.camera.** { *; }

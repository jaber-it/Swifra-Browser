# Swifra Browser ProGuard / R8 Rules

# Keep WebView JS Bridge methods annotated with @JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface
-keepattributes *Annotation*

# Room entities & DAOs
-keep class com.swifra.browser.core.data.** { *; }

# Media3 / ExoPlayer
-dontwarn androidx.media3.**
-keep class androidx.media3.** { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# Biometric
-keep class androidx.biometric.** { *; }

# Lottie
-keep class com.airbnb.lottie.** { *; }

# Retro-Amp R8 / ProGuard rules
# AndroidX, Jetpack Compose, and Media3 bundle their own consumer rules,
# which R8 merges automatically. These rules harden Retro-Amp's custom
# components, keep crash stack traces readable, and silence harmless
# compile-time annotation warnings from Guava / AndroidX / Play Core.

# Keep readable line numbers in release crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,Signature,InnerClasses,EnclosingMethod

# Keep BuildConfig version metadata used for HTTP User-Agent headers
-keep class com.retroamp.player.BuildConfig { *; }

# Keep Android entry points (belt-and-suspenders alongside AAPT2 manifest rules)
-keep class com.retroamp.player.MainActivity { *; }
-keep class com.retroamp.player.service.PlaybackService { *; }

# Keep custom Media3 AudioProcessors, DSP engines, and GLSurfaceView renderers
-keep class * implements androidx.media3.common.audio.AudioProcessor { *; }
-keep class * extends androidx.media3.common.audio.BaseAudioProcessor { *; }
-keep class * implements android.opengl.GLSurfaceView$Renderer { *; }

# Keep Kotlin coroutines internal debug/exception hooks intact
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# Silence harmless compile-time-only annotation warnings from Guava / Media3 / Play Core
-dontwarn com.google.errorprone.annotations.**
-dontwarn org.checkerframework.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn com.google.j2objc.annotations.**
-dontwarn com.google.android.play.core.**

# ==============================================================================
# 漫瓣 (Petalo) — R8 / ProGuard Optimization Rules
# ==============================================================================

# Preserve source file names and line numbers for readable crash stacktraces
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes *Annotation*

# ------------------------------------------------------------------------------
# 1. App Entrypoints & Reflection Call Sites
# ------------------------------------------------------------------------------
-keep class com.manbansanhe.app.ManbanApp { *; }
-keep class com.manbansanhe.app.MainActivity { *; }

# SourceExtrasService.kt accesses LibraryRepository.db via getDeclaredField("db")
-keepclassmembers class com.manbansanhe.app.data.repository.LibraryRepository {
    private com.manbansanhe.app.data.db.AppDatabase db;
}

# ------------------------------------------------------------------------------
# 2. App Enums (DataStore / SharedPreferences / Room Enum.valueOf & name)
# ------------------------------------------------------------------------------
-keepclassmembers enum com.manbansanhe.app.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ------------------------------------------------------------------------------
# 3. kotlinx.serialization (@Serializable models, companions, serializers)
# ------------------------------------------------------------------------------
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.manbansanhe.app.**$$serializer { *; }
-keepclassmembers class com.manbansanhe.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.manbansanhe.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.manbansanhe.app.** { *; }

# ------------------------------------------------------------------------------
# 4. Room Database & Entities
# ------------------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class com.manbansanhe.app.** { *; }
-keep @androidx.room.Dao interface com.manbansanhe.app.** { *; }

# ------------------------------------------------------------------------------
# 5. Third-Party Library Optional / Platform-Specific Class Warnings
# ------------------------------------------------------------------------------
# OkHttp optional platform engines (Conscrypt, BouncyCastle, OpenJSSE, PlayServices)
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Jsoup optional javax/org.w3c/org.xml helpers
-dontwarn org.jsoup.**

# Coil 3 / Coroutines / Biometric / Haze optional references
-dontwarn coil3.**
-dontwarn dev.chrisbanes.haze.**
-dontwarn kotlinx.coroutines.**
-dontwarn androidx.biometric.**

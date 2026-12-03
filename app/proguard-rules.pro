# Add project specific ProGuard rules here.

# Keep Kotlin metadata
-keepattributes *Annotation*, Signature, Exception

# OkHttp / Retrofit
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class retrofit2.** { *; }
-keepattributes Signature
-keepattributes Exceptions

# Kotlinx Serialization
-keepattributes *Annotation*
-keepclassmembers class kotlinx.serialization.json.** { *** *; }
-keep,includedescriptorclasses class com.hentaiverse.app.**$$serializer { *; }
-keepclassmembers class com.hentaiverse.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.hentaiverse.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Hilt
-keep class * extends dagger.hilt.android.internal.managers.ComponentSupplier
-keep class dagger.hilt.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *

# Coil
-dontwarn coil.**

# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.pitchpulse.**$$serializer { *; }
-keepclassmembers class com.pitchpulse.** {
    *** Companion;
}
-keepclasseswithmembers class com.pitchpulse.** {
    kotlinx.serialization.KSerializer serializer(...);
}
# Retrofit
-dontwarn retrofit2.**
-keepattributes Signature, Exceptions

# Tink / AndroidX Security Crypto compile-time annotations
-dontwarn com.google.errorprone.annotations.CanIgnoreReturnValue
-dontwarn com.google.errorprone.annotations.CheckReturnValue
-dontwarn com.google.errorprone.annotations.Immutable
-dontwarn com.google.errorprone.annotations.RestrictedApi

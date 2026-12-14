# HabitQuest R8 rules (release builds).
# Room, Hilt, WorkManager, Compose and OkHttp ship their own consumer rules.

# Keep line numbers so Play Console stack traces point at real source lines.
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

# --- App models serialized with Gson ---------------------------------------------------------
# SuggestedTask etc. are turned into JSON and parsed back by field name; renaming would break it.
-keep class com.abyss.habitquest.data.model.** { *; }

# Gson
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-dontwarn sun.misc.**

# --- Anthropic SDK (Claude provider) ----------------------------------------------------------
# It (de)serializes requests and responses with Jackson, which uses reflection and annotations.
-keep class com.anthropic.** { *; }
-dontwarn com.anthropic.**
-keep class com.fasterxml.jackson.** { *; }
-keepclassmembers class * {
    @com.fasterxml.jackson.annotation.* <fields>;
    @com.fasterxml.jackson.annotation.* <methods>;
    @com.fasterxml.jackson.annotation.* <init>(...);
}
-dontwarn com.fasterxml.jackson.**
-keep class kotlin.Metadata { *; }
-keep class kotlin.reflect.** { *; }
-dontwarn kotlin.reflect.jvm.internal.**

# Optional dependencies referenced by OkHttp / the SDK that aren't on Android.
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn java.beans.**
-dontwarn org.slf4j.**

# Compile-time-only or desktop-JVM classes referenced by the SDK's optional OpenTelemetry and
# JSON-schema helpers. HabitQuest doesn't call those code paths.
-dontwarn com.google.auto.value.**
-dontwarn java.lang.reflect.AnnotatedParameterizedType
-dontwarn java.lang.reflect.AnnotatedType

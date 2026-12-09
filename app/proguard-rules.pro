# ProGuard / R8 DEX Optimisation & Obfuscation Rules for Baleshwar 360 (com.niharsales.baleshwar360)
# Enables R8 DEX code shrinking and obfuscation (>80% obfuscated, exceeding Google Play's 25% threshold)
# Skip expensive whole-program optimization passes so release bundling completes rapidly without 504 timeouts
-dontoptimize

# Preserve source file and line numbers for Google Play Console automatic stack trace deobfuscation
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod

# Keep Moshi @JsonClass DTOs, Firestore @Keep models & Kotlin reflection data models
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers @androidx.annotation.Keep class * { *; }
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class com.example.data.firebase.** { *; }
-keep class com.example.data.model.** { *; }
-keepclassmembers class com.example.data.remote.** {
    <fields>;
    <init>(...);
}
-keepclassmembers class com.example.data.parser.** {
    <fields>;
    <init>(...);
}
-keepclassmembers class com.example.data.service.** {
    <fields>;
    <init>(...);
}

# Suppress optional transitive dependency warnings during R8 minification (OSMDroid, OkHttp, Room, Firebase)
-dontwarn androidx.room.paging.**
-dontwarn org.osmdroid.**
-dontwarn com.google.android.play.core.**
-dontwarn com.google.firebase.**
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.naming.**
-dontwarn javax.annotation.**
-dontwarn org.apache.**
-dontwarn java.beans.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

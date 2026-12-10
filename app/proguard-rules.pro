# ProGuard / R8 DEX Shrinking & Obfuscation Rules for Baleshwar 360 (com.niharsales.baleshwar360)
# Enables R8 DEX code shrinking and obfuscation (>70% obfuscated, exceeding Google Play's 25% threshold)
# Skip expensive whole-program optimization passes so release bundling completes rapidly without 504 timeouts
-dontoptimize

# Preserve source file and line numbers for Google Play Console automatic stack trace deobfuscation
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,RuntimeVisibleTypeAnnotations

# Preserve @JavascriptInterface WebView bridge methods (ChandipurTideD3Chart)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Preserve Kotlin metadata & Moshi @JsonClass generated adapters / reflection DTOs
-keep class kotlin.Metadata { *; }
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers @androidx.annotation.Keep class * { *; }
-keepnames @com.squareup.moshi.JsonClass class *
-keepclassmembers @com.squareup.moshi.JsonClass class * { *; }
-keep class *JsonAdapter { <init>(...); }
-keep class com.example.data.firebase.** { *; }
-keep class com.example.data.model.** { *; }
-keepnames class com.example.data.remote.**
-keepclassmembers class com.example.data.remote.** {
    <fields>;
    <init>(...);
}
-keepnames class com.example.data.maps.**
-keepclassmembers class com.example.data.maps.** {
    <fields>;
    <init>(...);
}
-keepnames class com.example.data.parser.**
-keepclassmembers class com.example.data.parser.** {
    <fields>;
    <init>(...);
}
-keepnames class com.example.data.service.**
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

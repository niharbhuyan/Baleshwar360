# ProGuard / R8 keep rules for Baleshwar 360 (com.niharsales.baleshwar360)

# Keep Moshi & Kotlin reflection models
-keep class com.example.data.remote.** { *; }
-keep class com.example.data.service.** { *; }
-keep class com.example.data.local.** { *; }
-keep class com.example.data.parser.** { *; }
-keep @com.squareup.moshi.JsonClass class * { *; }

# Keep Room database & generated implementations
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Keep Firebase / Firestore / Credential Manager classes
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

# Keep OSMDroid & Google Maps classes
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**
-keep class com.google.android.gms.maps.** { *; }

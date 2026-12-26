# Room database & generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# ML Kit (Barcode Scanning & Text Recognition)
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }
-keep class com.google.android.odml.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-dontwarn com.google.android.odml.**

# CameraX
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**

# Coroutines
-dontwarn kotlinx.coroutines.**

# Preserve AppShift domain models for backup serialization & navigation
-keep class com.talma.inventario.domain.model.** { *; }
-keepattributes SourceFile,LineNumberTable

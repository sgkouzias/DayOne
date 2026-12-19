# ProGuard / R8 rules for Μέρα Πρώτη (applicationId = gr.meraproti.app, namespace = com.dayone.app)

# Keep readable stack traces for release crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room databases, entities, DAOs, and KSP-generated *_Impl classes
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.dayone.app.data.local.** { *; }
-keep class * extends androidx.room.migration.Migration { *; }

# WorkManager workers and backup data classes
-keep class com.dayone.app.data.backup.** { *; }
-keep class * extends androidx.work.CoroutineWorker { *; }

# ViewModel subclasses and reflective constructors
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Kotlin metadata & coroutines safety
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class kotlin.Metadata { *; }
-dontwarn kotlinx.coroutines.**

# Jetpack Compose & AndroidX optional references
-dontwarn androidx.compose.**
-dontwarn org.w3c.dom.**
-dontwarn javax.xml.**

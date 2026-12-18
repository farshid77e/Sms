# Keep Room entities/DAOs/database
-keep class com.smsnova.messenger.data.db.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# WorkManager
-keep class * extends androidx.work.Worker { *; }
-keep class * extends androidx.work.ListenableWorker { *; }
-keepclassmembers class * extends androidx.work.Worker { *; }

# Glance
-keep class androidx.glance.** { *; }

# Keep readable names in release traces
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*
-renamesourcefileattribute SourceFile
-keepnames class androidx.compose.** { *; }
-keepnames class androidx.paging.** { *; }
-keepnames class androidx.room.** { *; }
-keepnames class androidx.navigation.** { *; }
-keepnames class androidx.lifecycle.** { *; }
-keepnames class kotlinx.coroutines.** { *; }
-keepnames class com.smsnova.messenger.** { *; }

# Compose / Kotlin metadata
-keepattributes *Annotation*, Signature, Exceptions, InnerClasses, EnclosingMethod
-keep class androidx.compose.runtime.changelist.** { *; }
-keep class androidx.compose.runtime.** { *; }
-dontwarn kotlinx.**
-keep class kotlin.Metadata { *; }

# Keep receivers/services
-keep class com.smsnova.messenger.**Receiver { *; }
-keep class com.smsnova.messenger.**Service { *; }

# Keep SmsManager etc (framework)
-dontwarn android.telephony.**

# Remove logging? no
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
}
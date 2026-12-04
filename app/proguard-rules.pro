-keep class com.maximasoft.onedrop.** { *; }

# WorkManager (pulled in by Google Mobile Ads) creates its Room database by reflection.
-keep class * extends androidx.room.RoomDatabase { <init>(...); }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class androidx.work.impl.** { *; }
-keep class androidx.startup.** { *; }
-keep class * implements androidx.startup.Initializer { <init>(); }

# The page calls these by name
-keepclassmembers class app.pocketbench.Native {
    @android.webkit.JavascriptInterface <methods>;
}
# Named in the manifest and in home-screen shortcuts, and kept the same in every version so placed widgets survive updates
-keepnames class app.pocketbench.MainActivity
-keepnames class app.pocketbench.BenchWidget
# Glance uses WorkManager, whose database class is created by name. Without this line the shrinker removes its constructor and the app closes at start.
-keep class * extends androidx.room.RoomDatabase { <init>(); }

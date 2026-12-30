# The page calls these by name
-keepclassmembers class app.pocketbench.Native {
    @android.webkit.JavascriptInterface <methods>;
}
# Named in the manifest and in home-screen shortcuts, and kept the same in every version so placed widgets survive updates
-keepnames class app.pocketbench.MainActivity
-keepnames class app.pocketbench.BenchWidget

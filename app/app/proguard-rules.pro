-keepattributes SourceFile,LineNumberTable
-optimizationpasses 5
-allowaccessmodification

# Keep JNI native bridge methods
-keep class de.mm20.launcher2.nativebridge.NativeAccel {
    native <methods>;
}

# Keep ViewModels instantiated via reflection by ViewModelProvider
-keep public class de.mm20.launcher2.ui.launcher.search.common.SearchableItemVM {
    public <init>();
}
-keep class * extends androidx.lifecycle.ViewModel {
    public <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}

# Keep WorkManager workers instantiated via reflection
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Preserve enum entry names for JSON / backup / preference serialization
-keepclassmembers enum de.mm20.launcher2.preferences.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    <fields>;
}
-keepclassmembers enum de.mm20.launcher2.themes.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    <fields>;
}

# Keep Mustache / Jackson reflection classes in address-formatter
-keep class de.westnordost.** { *; }
-keep class com.github.mustachejava.** { *; }

# Keep crash reporter
-keep class com.balsikandar.crashreporter.** { *; }

-dontwarn edu.umd.cs.findbugs.annotations.**

# Strip verbose and debug logging in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}

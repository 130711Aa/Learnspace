# Proguard rules for Lernspace

# Preserve WebView JavaScript interfaces (Math3DWebView & DocumentEditorViewport)
-keepattributes JavascriptInterface
-keepattributes *Annotation*
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.lernspace.app.ui.math3d.components.** { *; }
-keep class com.lernspace.app.ui.workspace.document.DocumentJsBridge { *; }
-keep class com.lernspace.app.ui.workspace.document.** {
    @android.webkit.JavascriptInterface <methods>;
}

# Preserve enum values()/valueOf() for Room/JSON deserialization
-keepclassmembers enum com.lernspace.app.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Preserve Room entities, DAOs, and generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep class com.lernspace.app.data.local.entity.** { *; }
-dontwarn androidx.room.paging.**

# Preserve AppWidgetProvider & BroadcastReceivers
-keep class com.lernspace.app.widget.** { *; }
-keep class com.lernspace.app.core.notifications.** { *; }

# Preserve Jetpack Ink native JNI bindings & low-latency prediction
-keep class androidx.ink.** { *; }
-dontwarn androidx.ink.**
-keep class androidx.input.motionprediction.** { *; }
-dontwarn androidx.input.motionprediction.**
-keep class androidx.graphics.lowlatency.** { *; }
-dontwarn androidx.graphics.lowlatency.**

# Preserve ML Kit Text Recognition & Digital Ink
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.flow.**

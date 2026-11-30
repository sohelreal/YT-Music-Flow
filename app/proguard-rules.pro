-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

-keep class com.musicflow.app.youtube.dto.** { *; }
-keepclassmembers class com.musicflow.app.youtube.dto.** { *; }

-keepclassmembers class com.musicflow.app.youtube.YouTubePlayerBridge {
    @android.webkit.JavascriptInterface <methods>;
}

-keep class com.musicflow.app.database.** { *; }

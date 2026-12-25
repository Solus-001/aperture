# LibVLC JNI callbacks and native bridge classes
-keep class org.videolan.libvlc.** { *; }
-dontwarn org.videolan.libvlc.**

# youtubedl-android & Jackson mapper classes for yt-dlp JSON info extraction
-keep class com.yausername.youtubedl_android.** { *; }
-keep class com.yausername.ffmpeg.** { *; }
-dontwarn com.yausername.youtubedl_android.**
-dontwarn com.yausername.ffmpeg.**
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Room entities and DAOs
-keep class dev.solus.aperture.domain.data.entity.** { *; }

# Keep Parcelable / Serializable domain models if any
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

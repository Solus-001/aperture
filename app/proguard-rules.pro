# LibVLC JNI callbacks and native bridge classes
-keep class org.videolan.libvlc.** { *; }
-dontwarn org.videolan.libvlc.**

# Room entities and DAOs
-keep class dev.solus.aperture.domain.data.entity.** { *; }

# Keep Parcelable / Serializable domain models if any
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

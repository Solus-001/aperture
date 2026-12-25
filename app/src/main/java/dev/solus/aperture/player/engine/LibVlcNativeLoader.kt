package dev.solus.aperture.player.engine

import android.util.Log
import org.videolan.libvlc.LibVLC

/**
 * Safe pre-flight native library loader for LibVLC.
 *
 * `LibVLC.loadLibraries()` inside `libvlc-all:3.6.5` catches `UnsatisfiedLinkError` /
 * `SecurityException` and invokes `System.exit(1)` directly, which kills the Android
 * process with no catchable Kotlin exception. Pre-loading `c++_shared`, `vlc`, and
 * `vlcjni` inside a guarded `try/catch (Throwable)` guarantees `LibVLC` is never called
 * if native library loading fails on a device, and caches the exact failure message for
 * graceful UI reporting.
 */
object LibVlcNativeLoader {

    private const val TAG = "LibVlcNativeLoader"

    @Volatile
    private var loaded: Boolean = false

    @Volatile
    private var attempted: Boolean = false

    @Volatile
    private var lastErrorMessage: String? = null

    val isLoaded: Boolean
        get() = loaded

    val errorMessage: String?
        get() = lastErrorMessage

    /**
     * Safely ensures native LibVLC shared libraries are loaded in this process.
     * Never calls `System.exit(1)`. Returns `true` if LibVLC native symbols are ready.
     */
    @Synchronized
    fun ensureLoaded(): Boolean {
        if (loaded) return true
        if (attempted && lastErrorMessage != null) return false

        attempted = true
        return try {
            // Load C++ runtime first (optional on some builds, required on others)
            try {
                System.loadLibrary("c++_shared")
            } catch (_: UnsatisfiedLinkError) {
                // Some environments link libc++_shared via DT_NEEDED automatically
            }
            System.loadLibrary("vlc")
            System.loadLibrary("vlcjni")
            // Now that native libs are guaranteed loaded, mark LibVLC's internal sLoaded flag
            LibVLC.loadLibraries()
            loaded = true
            lastErrorMessage = null
            true
        } catch (t: Throwable) {
            val detail = t.localizedMessage ?: t.javaClass.simpleName
            lastErrorMessage = "Native LibVLC library failed to load: $detail"
            Log.e(TAG, lastErrorMessage, t)
            false
        }
    }

    /**
     * Allows retrying native load after a transient failure (e.g., user taps Retry).
     */
    @Synchronized
    fun retryLoad(): Boolean {
        if (loaded) return true
        attempted = false
        lastErrorMessage = null
        return ensureLoaded()
    }
}

package dev.solus.aperture

import android.app.Application
import android.content.Context
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.annotation.ExperimentalCoilApi
import coil.decode.VideoFrameDecoder
import dev.solus.aperture.domain.data.ApertureDatabase
import dev.solus.aperture.domain.data.MediaLibraryScanner
import dev.solus.aperture.domain.data.MediaRepository
import dev.solus.aperture.domain.preferences.PreferencesRepository
import dev.solus.aperture.player.engine.PlayerController
import dev.solus.aperture.player.engine.VlcDiscoverer
import dev.solus.aperture.player.ytdlp.YtDlpManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ApertureApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        installCrashLogger()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader = container.imageLoader

    private fun installCrashLogger() {
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())
                val sw = StringWriter()
                PrintWriter(sw).use { pw ->
                    pw.println("Aperture ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    pw.println("Time: $timestamp")
                    pw.println("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT})")
                    pw.println("ABIs: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
                    pw.println("Thread: ${thread.name}")
                    pw.println()
                    throwable.printStackTrace(pw)
                }
                File(filesDir, LAST_CRASH_FILE).writeText(sw.toString())
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        const val LAST_CRASH_FILE = "last_crash.txt"

        fun readLastCrashLog(context: Context): String? = runCatching {
            val file = File(context.applicationContext.filesDir, LAST_CRASH_FILE)
            if (file.exists() && file.length() > 0L) file.readText() else null
        }.getOrNull()

        fun clearLastCrashLog(context: Context) {
            runCatching {
                File(context.applicationContext.filesDir, LAST_CRASH_FILE).delete()
            }
        }
    }
}

/**
 * Clean manual DI container providing singletons across the app lifecycle.
 * All heavy engines (LibVLC, yt-dlp/FFmpeg, Room, Coil) are strictly lazy so Application.onCreate()
 * never blocks the main thread or touches native libraries before first use.
 */
class AppContainer(
    appContext: Context,
) {
    val applicationContext: Context = appContext.applicationContext

    val preferencesRepository: PreferencesRepository by lazy {
        PreferencesRepository(applicationContext)
    }

    val database: ApertureDatabase by lazy {
        ApertureDatabase.create(applicationContext)
    }

    val mediaLibraryScanner: MediaLibraryScanner by lazy {
        MediaLibraryScanner(applicationContext)
    }

    val mediaRepository: MediaRepository by lazy {
        MediaRepository(
            scanner = mediaLibraryScanner,
            database = database,
            preferencesRepository = preferencesRepository,
        )
    }

    val imageLoader: ImageLoader by lazy {
        ImageLoader.Builder(applicationContext)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }

    val playerController: PlayerController by lazy {
        PlayerController(
            context = applicationContext,
            preferencesRepository = preferencesRepository,
            mediaRepository = mediaRepository,
        )
    }

    val vlcDiscoverer: VlcDiscoverer by lazy {
        VlcDiscoverer(context = applicationContext)
    }

    val ytDlpManager: YtDlpManager by lazy {
        YtDlpManager(
            context = applicationContext,
            preferencesRepository = preferencesRepository,
            mediaRepository = mediaRepository,
        )
    }

    @OptIn(ExperimentalCoilApi::class)
    suspend fun clearThumbnailCache() = withContext(Dispatchers.IO) {
        imageLoader.memoryCache?.clear()
        imageLoader.diskCache?.clear()
    }

    fun readLastCrashLog(): String? = ApertureApplication.readLastCrashLog(applicationContext)

    fun clearLastCrashLog() = ApertureApplication.clearLastCrashLog(applicationContext)
}

fun Context.apertureContainer(): AppContainer =
    (applicationContext as ApertureApplication).container

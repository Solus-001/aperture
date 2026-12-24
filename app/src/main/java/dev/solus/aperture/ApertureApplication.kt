package dev.solus.aperture

import android.app.Application
import android.content.Context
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ApertureApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader = container.imageLoader
}

/**
 * Clean manual DI container providing singletons across the app lifecycle.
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

    @OptIn(ExperimentalCoilApi::class)
    suspend fun clearThumbnailCache() = withContext(Dispatchers.IO) {
        imageLoader.memoryCache?.clear()
        imageLoader.diskCache?.clear()
    }
}

fun Context.apertureContainer(): AppContainer =
    (applicationContext as ApertureApplication).container

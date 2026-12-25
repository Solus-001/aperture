package dev.solus.aperture

import android.Manifest
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.solus.aperture.domain.model.MediaFormatUtils
import dev.solus.aperture.domain.model.MediaType
import dev.solus.aperture.domain.model.YtDlpUrlMatcher
import dev.solus.aperture.domain.preferences.UserPreferences
import dev.solus.aperture.theme.ApertureTheme
import dev.solus.aperture.ui.navigation.ApertureNavHost
import dev.solus.aperture.ui.navigation.ExternalPlaybackTarget
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private data class PipParamsSnapshot(
        val isPlaying: Boolean,
        val width: Int,
        val height: Int,
        val autoPip: Boolean,
    )

    private val container: AppContainer
        get() = apertureContainer()

    private var hasMediaPermissionState by mutableStateOf(false)
    private var isInPipModeState by mutableStateOf(false)
    private val isVideoPlayerActiveFlow = MutableStateFlow(false)
    private var didRequestInitialPermissions = false
    private var pipReceiverRegistered = false

    private val externalLaunchEvents = MutableSharedFlow<ExternalPlaybackTarget>(
        replay = 1,
        extraBufferCapacity = 4,
    )

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        updatePermissionStateAndScan()
    }

    private val pipActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val controller = container.playerController
            when (action) {
                ACTION_PIP_PLAY_PAUSE -> controller.togglePlayPause()
                ACTION_PIP_PREVIOUS -> controller.skipPrevious()
                ACTION_PIP_NEXT -> controller.skipNext()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        registerPipReceiver()
        updatePermissionStateAndScan()

        setContent {
            val preferences by container.preferencesRepository.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = UserPreferences())

            // Defer initial runtime permission prompt until after first composition / SplashScreen exit
            LaunchedEffect(Unit) {
                if (!hasMediaPermissionState && !didRequestInitialPermissions) {
                    didRequestInitialPermissions = true
                    requestRequiredPermissions()
                }
            }

            ApertureTheme(
                themeId = preferences.themeId,
                darkModeOption = preferences.darkModeOption,
                amoledBlack = preferences.amoledBlack,
                reduceMotion = preferences.reduceMotion,
                hapticsEnabled = preferences.hapticsEnabled,
                tactileClayEnabled = preferences.tactileClayEnabled,
            ) {
                ApertureNavHost(
                    container = container,
                    hasMediaPermission = hasMediaPermissionState,
                    isInPictureInPictureMode = isInPipModeState,
                    externalLaunchEvents = externalLaunchEvents,
                    onRequestMediaPermissions = { requestRequiredPermissions() },
                    onRequestEnterPip = { enterVideoPictureInPicture() },
                    onVideoPlayerActiveChanged = { active ->
                        isVideoPlayerActiveFlow.value = active
                    },
                )
            }
        }

        // Observe PiP params only after setContent and while Activity is STARTED
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(
                    container.playerController.uiState,
                    container.preferencesRepository.preferencesFlow,
                    isVideoPlayerActiveFlow,
                ) { playerState, prefs, videoActive ->
                    PipParamsSnapshot(
                        isPlaying = playerState.isPlaying,
                        width = playerState.codecMetadata.width,
                        height = playerState.codecMetadata.height,
                        autoPip = prefs.autoPipEnabled &&
                            videoActive &&
                            playerState.hasMedia &&
                            !playerState.isAudioOnlyMode &&
                            playerState.isPlaying,
                    )
                }
                    .distinctUntilChanged()
                    .collect { snapshot ->
                        updateSystemPipParams(
                            isPlaying = snapshot.isPlaying,
                            width = snapshot.width,
                            height = snapshot.height,
                            autoPip = snapshot.autoPip,
                        )
                    }
            }
        }

        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        val previouslyGranted = hasMediaPermissionState
        val nowGranted = checkMediaPermissionGranted()
        hasMediaPermissionState = nowGranted
        if (nowGranted && !previouslyGranted) {
            lifecycleScope.launch { container.mediaRepository.refreshAll() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val playerState = container.playerController.uiState.value
        val prefs = container.playerController.preferences.value
        val shouldAutoEnterPip = !isInPictureInPictureMode &&
            prefs.autoPipEnabled &&
            isVideoPlayerActiveFlow.value &&
            playerState.hasMedia &&
            !playerState.isAudioOnlyMode &&
            playerState.isPlaying

        if (shouldAutoEnterPip) {
            enterVideoPictureInPicture()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
        if (isInPictureInPictureMode) {
            syncPipParamsSnapshot()
        }
    }

    override fun onDestroy() {
        if (pipReceiverRegistered) {
            runCatching { unregisterReceiver(pipActionReceiver) }
            pipReceiverRegistered = false
        }
        super.onDestroy()
    }

    // --- Permissions (Android 8 – 16) ---

    private fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    private fun checkMediaPermissionGranted(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val video = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_VIDEO,
            ) == PackageManager.PERMISSION_GRANTED
            val audio = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_MEDIA_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            video || audio
        } else {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED
        }

    private fun requestRequiredPermissions() {
        runCatching { permissionLauncher.launch(requiredPermissions()) }
    }

    private fun updatePermissionStateAndScan() {
        val granted = checkMediaPermissionGranted()
        hasMediaPermissionState = granted
        if (granted) {
            lifecycleScope.launch {
                container.mediaRepository.refreshAll()
            }
        }
    }

    // --- Incoming Media & Share Intents (ACTION_VIEW / ACTION_SEND) ---

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val dataUri = intent.data ?: return
                launchPlaybackFromUri(dataUri, intent.type)
            }

            Intent.ACTION_SEND -> {
                val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (streamUri != null) {
                    launchPlaybackFromUri(streamUri, intent.type)
                    return
                }
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                val extractedUrl = YtDlpUrlMatcher.extractFirstUrl(sharedText)
                    ?: extractFallbackStreamUrl(sharedText)
                    ?: return

                if (YtDlpUrlMatcher.isSupportedWebMediaUrl(extractedUrl) ||
                    YtDlpUrlMatcher.isResolvableHttpUrl(extractedUrl)
                ) {
                    externalLaunchEvents.tryEmit(ExternalPlaybackTarget.BrowseYtDlpResolve(extractedUrl))
                } else {
                    container.playerController.playStreamUrl(extractedUrl)
                    externalLaunchEvents.tryEmit(ExternalPlaybackTarget.VideoPlayer)
                }
            }
        }
    }

    private fun launchPlaybackFromUri(uri: Uri, mimeType: String?) {
        val uriString = uri.toString()

        // Route web video links (YouTube, Vimeo, Twitch, etc.) straight into yt-dlp resolver
        if (YtDlpUrlMatcher.isSupportedWebMediaUrl(uriString)) {
            externalLaunchEvents.tryEmit(ExternalPlaybackTarget.BrowseYtDlpResolve(uriString))
            return
        }

        val scheme = uri.scheme?.lowercase()
        val isNetworkStream = scheme in setOf(
            "http", "https", "rtsp", "rtmp", "rtmps", "mms", "mmsh",
            "smb", "ftp", "ftps", "sftp", "udp", "rtp", "dav", "davs",
        )
        val inferredType = MediaFormatUtils.inferMediaType(uriString, mimeType.orEmpty())
        val isAudio = inferredType == MediaType.AUDIO

        if (isNetworkStream) {
            container.playerController.playStreamUrl(
                rawUrl = uriString,
                startAsAudioOnly = isAudio,
            )
        } else {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            container.playerController.playUri(
                uri = uri,
                startAsAudioOnly = isAudio,
            )
        }

        externalLaunchEvents.tryEmit(
            if (isAudio) ExternalPlaybackTarget.AudioSheet else ExternalPlaybackTarget.VideoPlayer,
        )
    }

    private fun extractFallbackStreamUrl(text: String): String? {
        if (text.isBlank()) return null
        val token = text.split(Regex("\\s+")).firstOrNull { candidate ->
            MediaFormatUtils.isValidStreamUrl(candidate)
        }
        return token ?: text.takeIf { MediaFormatUtils.isValidStreamUrl(it) }
    }

    // --- Picture-in-Picture (API 26+) ---

    private fun registerPipReceiver() {
        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_PLAY_PAUSE)
            addAction(ACTION_PIP_PREVIOUS)
            addAction(ACTION_PIP_NEXT)
        }
        pipReceiverRegistered = runCatching {
            ContextCompat.registerReceiver(
                this,
                pipActionReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            true
        }.getOrDefault(false)
    }

    private fun enterVideoPictureInPicture() {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        val playerState = container.playerController.uiState.value
        val params = buildPipParams(
            isPlaying = playerState.isPlaying,
            width = playerState.codecMetadata.width,
            height = playerState.codecMetadata.height,
            autoPip = container.playerController.preferences.value.autoPipEnabled,
        )
        runCatching { enterPictureInPictureMode(params) }
    }

    private fun syncPipParamsSnapshot() {
        val playerState = container.playerController.uiState.value
        val prefs = container.playerController.preferences.value
        updateSystemPipParams(
            isPlaying = playerState.isPlaying,
            width = playerState.codecMetadata.width,
            height = playerState.codecMetadata.height,
            autoPip = prefs.autoPipEnabled &&
                isVideoPlayerActiveFlow.value &&
                playerState.hasMedia &&
                !playerState.isAudioOnlyMode &&
                playerState.isPlaying,
        )
    }

    private fun updateSystemPipParams(
        isPlaying: Boolean,
        width: Int,
        height: Int,
        autoPip: Boolean,
    ) {
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        runCatching {
            setPictureInPictureParams(
                buildPipParams(
                    isPlaying = isPlaying,
                    width = width,
                    height = height,
                    autoPip = autoPip,
                ),
            )
        }
    }

    private fun buildPipParams(
        isPlaying: Boolean,
        width: Int,
        height: Int,
        autoPip: Boolean,
    ): PictureInPictureParams {
        val prevAction = createRemoteAction(
            iconRes = android.R.drawable.ic_media_previous,
            title = getString(R.string.pip_action_previous),
            action = ACTION_PIP_PREVIOUS,
            requestCode = REQ_PIP_PREVIOUS,
        )
        val playPauseAction = createRemoteAction(
            iconRes = if (isPlaying) {
                android.R.drawable.ic_media_pause
            } else {
                android.R.drawable.ic_media_play
            },
            title = getString(if (isPlaying) R.string.pip_action_pause else R.string.pip_action_play),
            action = ACTION_PIP_PLAY_PAUSE,
            requestCode = REQ_PIP_PLAY_PAUSE,
        )
        val nextAction = createRemoteAction(
            iconRes = android.R.drawable.ic_media_next,
            title = getString(R.string.pip_action_next),
            action = ACTION_PIP_NEXT,
            requestCode = REQ_PIP_NEXT,
        )

        val aspectRatio = computeSafePipRatio(width, height)
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(aspectRatio)
            .setActions(listOf(prevAction, playPauseAction, nextAction))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoPip)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    private fun createRemoteAction(
        iconRes: Int,
        title: String,
        action: String,
        requestCode: Int,
    ): RemoteAction {
        val intent = Intent(action).setPackage(packageName)
        val pendingIntent = PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return RemoteAction(
            Icon.createWithResource(this, iconRes),
            title,
            title,
            pendingIntent,
        )
    }

    private fun computeSafePipRatio(width: Int, height: Int): Rational {
        if (width <= 0 || height <= 0) return Rational(16, 9)
        val ratio = width.toFloat() / height.toFloat()
        return when {
            ratio > 2.35f -> Rational(235, 100)
            ratio < 0.45f -> Rational(45, 100)
            else -> Rational(width, height)
        }
    }

    companion object {
        private const val ACTION_PIP_PLAY_PAUSE = "dev.solus.aperture.action.PIP_PLAY_PAUSE"
        private const val ACTION_PIP_PREVIOUS = "dev.solus.aperture.action.PIP_PREVIOUS"
        private const val ACTION_PIP_NEXT = "dev.solus.aperture.action.PIP_NEXT"

        private const val REQ_PIP_PLAY_PAUSE = 1001
        private const val REQ_PIP_PREVIOUS = 1002
        private const val REQ_PIP_NEXT = 1003
    }
}

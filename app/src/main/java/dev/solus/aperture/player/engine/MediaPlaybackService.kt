package dev.solus.aperture.player.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media.session.MediaButtonReceiver
import coil.request.ImageRequest
import coil.request.SuccessResult
import dev.solus.aperture.R
import dev.solus.aperture.apertureContainer
import dev.solus.aperture.domain.model.PlayerUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Foreground media playback service managing [MediaSessionCompat], rich [MediaStyle] notifications,
 * Android [AudioManager] AudioFocus ducking/pause, and headset unplug/plug handling.
 */
class MediaPlaybackService : LifecycleService() {

    private lateinit var notificationManager: NotificationManager
    private lateinit var audioManager: AudioManager
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var playerController: PlayerController

    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus: Boolean = false
    private var resumeOnFocusGain: Boolean = false
    private var pausedByHeadsetUnplug: Boolean = false
    private var isForegroundActive: Boolean = false

    private var cachedArtworkUri: String? = null
    private var cachedArtworkBitmap: Bitmap? = null
    private var artworkLoadJob: Job? = null

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                playerController.setAudioDucking(false)
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    playerController.play()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                resumeOnFocusGain = false
                playerController.setAudioDucking(false)
                playerController.pause()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (playerController.uiState.value.isPlaying) {
                    resumeOnFocusGain = true
                    playerController.pause()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                playerController.setAudioDucking(true)
            }
        }
    }

    private val audioRouteReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val prefs = playerController.preferences.value
            when (intent?.action) {
                AudioManager.ACTION_AUDIO_BECOMING_NOISY -> {
                    if (prefs.pauseOnHeadsetDisconnect && playerController.uiState.value.isPlaying) {
                        pausedByHeadsetUnplug = true
                        playerController.pause()
                    }
                }
                Intent.ACTION_HEADSET_PLUG -> {
                    val pluggedState = intent.getIntExtra("state", -1)
                    if (pluggedState == 1 && pausedByHeadsetUnplug && prefs.resumeOnHeadsetConnect) {
                        pausedByHeadsetUnplug = false
                        playerController.play()
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NotificationManager::class.java)
        audioManager = getSystemService(AudioManager::class.java)
        playerController = applicationContext.apertureContainer().playerController

        ensureNotificationChannel()
        initMediaSession()
        registerAudioReceivers()
        observePlayerState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent != null) {
            MediaButtonReceiver.handleIntent(mediaSession, intent)
            when (intent.action) {
                ACTION_PLAY_PAUSE -> playerController.togglePlayPause()
                ACTION_NEXT -> playerController.skipNext()
                ACTION_PREVIOUS -> playerController.skipPrevious()
                ACTION_STOP -> {
                    val snapshot = playerController.uiState.value
                    ensureForegroundBeforeStop(snapshot)
                    playerController.stop()
                    stopForegroundAndSelf()
                    return START_NOT_STICKY
                }
            }
        }

        val currentState = playerController.uiState.value
        if (currentState.hasMedia) {
            updateNotification(
                state = currentState,
                promoteForeground = currentState.isPlaying || !isForegroundActive,
            )
        } else {
            ensureForegroundBeforeStop(currentState)
            stopForegroundAndSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        artworkLoadJob?.cancel()
        runCatching { unregisterReceiver(audioRouteReceiver) }
        abandonAudioFocus()
        runCatching {
            mediaSession.isActive = false
            mediaSession.release()
        }
        isForegroundActive = false
        super.onDestroy()
    }

    private fun initMediaSession() {
        mediaSession = MediaSessionCompat(this, "ApertureMediaSession").apply {
            setCallback(
                object : MediaSessionCompat.Callback() {
                    override fun onPlay() {
                        if (requestAudioFocus()) {
                            playerController.play()
                        }
                    }

                    override fun onPause() {
                        resumeOnFocusGain = false
                        playerController.pause()
                    }

                    override fun onSkipToNext() {
                        playerController.skipNext()
                    }

                    override fun onSkipToPrevious() {
                        playerController.skipPrevious()
                    }

                    override fun onFastForward() {
                        val jumpMs = playerController.preferences.value.doubleTapSeekSeconds * 1000L
                        playerController.seekBy(jumpMs)
                    }

                    override fun onRewind() {
                        val jumpMs = playerController.preferences.value.doubleTapSeekSeconds * 1000L
                        playerController.seekBy(-jumpMs)
                    }

                    override fun onSeekTo(pos: Long) {
                        playerController.seekTo(pos)
                        updateMediaSessionPlaybackState(playerController.uiState.value)
                    }

                    override fun onStop() {
                        playerController.stop()
                        stopForegroundAndSelf()
                    }
                },
            )
            isActive = true
        }
    }

    private fun registerAudioReceivers() {
        val filter = IntentFilter().apply {
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            addAction(Intent.ACTION_HEADSET_PLUG)
        }
        ContextCompat.registerReceiver(
            this,
            audioRouteReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    private data class NotificationStateKey(
        val hasMedia: Boolean,
        val uri: String?,
        val title: String?,
        val artist: String?,
        val album: String?,
        val artworkUri: String?,
        val codecHint: String?,
        val videoCodec: String,
        val isPlaying: Boolean,
        val isBuffering: Boolean,
        val durationMs: Long,
        val playbackSpeed: Float,
    )

    private fun observePlayerState() {
        lifecycleScope.launch {
            playerController.uiState
                .map { state ->
                    val item = state.currentItem
                    NotificationStateKey(
                        hasMedia = state.hasMedia,
                        uri = item?.uri,
                        title = item?.title,
                        artist = item?.artist,
                        album = item?.album,
                        artworkUri = item?.artworkUri,
                        codecHint = item?.codecHint,
                        videoCodec = state.codecMetadata.videoCodec,
                        isPlaying = state.isPlaying,
                        isBuffering = state.isBuffering,
                        durationMs = state.durationMs,
                        playbackSpeed = state.playbackSpeed,
                    )
                }
                .distinctUntilChanged()
                .collectLatest { key ->
                    val state = playerController.uiState.value
                    if (!key.hasMedia) {
                        abandonAudioFocus()
                        stopForegroundAndSelf()
                        return@collectLatest
                    }

                    if (key.isPlaying && !hasAudioFocus) {
                        requestAudioFocus()
                    }

                    val artUri = key.artworkUri ?: key.uri
                    if (artUri != cachedArtworkUri) {
                        cachedArtworkUri = artUri
                        cachedArtworkBitmap = null
                        loadArtworkAsync(artUri)
                    }

                    updateMediaSessionMetadata(state)
                    updateMediaSessionPlaybackState(state)
                    updateNotification(state, promoteForeground = key.isPlaying)
                }
        }
    }

    private fun loadArtworkAsync(uri: String?) {
        artworkLoadJob?.cancel()
        if (uri.isNullOrBlank()) return
        artworkLoadJob = lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val loader = applicationContext.apertureContainer().imageLoader
                    val request = ImageRequest.Builder(applicationContext)
                        .data(uri)
                        .size(256)
                        .allowHardware(false)
                        .build()
                    val result = loader.execute(request)
                    (result as? SuccessResult)?.drawable?.let { (it as? BitmapDrawable)?.bitmap }
                }.getOrNull()
            }
            if (bitmap != null && cachedArtworkUri == uri) {
                cachedArtworkBitmap = bitmap
                val state = playerController.uiState.value
                if (state.hasMedia) {
                    updateMediaSessionMetadata(state)
                    updateNotification(state, promoteForeground = state.isPlaying)
                }
            }
        }
    }

    private fun updateMediaSessionMetadata(state: PlayerUiState) {
        val item = state.currentItem ?: return
        val subtitle = item.artist?.takeIf { it.isNotBlank() }
            ?: item.album?.takeIf { it.isNotBlank() }
            ?: item.codecHint.ifBlank { getString(R.string.app_name) }

        val metadata = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_MEDIA_ID, item.uri)
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, item.title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, subtitle)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, item.album.orEmpty())
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, state.durationMs.coerceAtLeast(0L))
            .apply {
                cachedArtworkBitmap?.let {
                    putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it)
                }
            }
            .build()
        mediaSession.setMetadata(metadata)
    }

    private fun updateMediaSessionPlaybackState(state: PlayerUiState) {
        val pbState = when {
            state.isBuffering -> PlaybackStateCompat.STATE_BUFFERING
            state.isPlaying -> PlaybackStateCompat.STATE_PLAYING
            state.hasMedia -> PlaybackStateCompat.STATE_PAUSED
            else -> PlaybackStateCompat.STATE_STOPPED
        }
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_STOP or
            PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_FAST_FORWARD or
            PlaybackStateCompat.ACTION_REWIND or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS

        val playbackState = PlaybackStateCompat.Builder()
            .setActions(actions)
            .setState(pbState, state.positionMs.coerceAtLeast(0L), state.playbackSpeed)
            .build()
        mediaSession.setPlaybackState(playbackState)
    }

    private fun ensureForegroundBeforeStop(state: PlayerUiState) {
        if (!isForegroundActive) {
            promoteToForeground(buildNotification(state))
        }
    }

    private fun promoteToForeground(notification: Notification) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isForegroundActive = true
        }.onFailure {
            // Fallback if Android 12+ blocks foreground promotion from background
            runCatching { notificationManager.notify(NOTIFICATION_ID, notification) }
        }
    }

    private fun updateNotification(state: PlayerUiState, promoteForeground: Boolean) {
        val notification = buildNotification(state)
        if (promoteForeground) {
            promoteToForeground(notification)
        } else {
            runCatching {
                if (isForegroundActive) {
                    stopForeground(STOP_FOREGROUND_DETACH)
                    isForegroundActive = false
                }
                notificationManager.notify(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun buildNotification(state: PlayerUiState): Notification {
        val item = state.currentItem
        val title = item?.title ?: getString(R.string.app_name)
        val subtitle = item?.artist?.takeIf { it.isNotBlank() }
            ?: item?.album?.takeIf { it.isNotBlank() }
            ?: state.codecMetadata.videoCodec.ifBlank { item?.codecHint.orEmpty() }
                .ifBlank { getString(R.string.app_tagline) }

        val contentIntent = PendingIntent.getActivity(
            this,
            REQUEST_CONTENT,
            Intent().apply {
                setClassName(packageName, "dev.solus.aperture.MainActivity")
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val prevAction = NotificationCompat.Action(
            android.R.drawable.ic_media_previous,
            getString(R.string.pip_action_previous),
            serviceActionPendingIntent(ACTION_PREVIOUS, REQUEST_PREV),
        )
        val playPauseAction = NotificationCompat.Action(
            if (state.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            if (state.isPlaying) getString(R.string.pip_action_pause) else getString(R.string.pip_action_play),
            serviceActionPendingIntent(ACTION_PLAY_PAUSE, REQUEST_PLAY_PAUSE),
        )
        val nextAction = NotificationCompat.Action(
            android.R.drawable.ic_media_next,
            getString(R.string.pip_action_next),
            serviceActionPendingIntent(ACTION_NEXT, REQUEST_NEXT),
        )
        val stopAction = NotificationCompat.Action(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Stop",
            serviceActionPendingIntent(ACTION_STOP, REQUEST_STOP),
        )

        val mediaStyle = MediaStyle()
            .setMediaSession(mediaSession.sessionToken)
            .setShowActionsInCompactView(0, 1, 2)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_aperture)
            .setLargeIcon(cachedArtworkBitmap)
            .setContentTitle(title)
            .setContentText(subtitle)
            .setContentIntent(contentIntent)
            .setDeleteIntent(serviceActionPendingIntent(ACTION_STOP, REQUEST_STOP))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(state.isPlaying)
            .setShowWhen(false)
            .setOnlyAlertOnce(true)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(stopAction)
            .setStyle(mediaStyle)
            .build()
    }

    private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, MediaPlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun requestAudioFocus(): Boolean {
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attributes)
            .setAcceptsDelayedFocusGain(true)
            .setOnAudioFocusChangeListener(audioFocusListener)
            .build()
        audioFocusRequest = request
        val result = audioManager.requestAudioFocus(request)
        hasAudioFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasAudioFocus
    }

    private fun abandonAudioFocus() {
        audioFocusRequest?.let { req ->
            runCatching { audioManager.abandonAudioFocusRequest(req) }
        }
        audioFocusRequest = null
        hasAudioFocus = false
        resumeOnFocusGain = false
    }

    private fun stopForegroundAndSelf() {
        isForegroundActive = false
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        val existing = notificationManager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_playback_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_playback_desc)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        notificationManager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "aperture_media_playback"
        const val NOTIFICATION_ID = 1042

        const val ACTION_PLAY_PAUSE = "dev.solus.aperture.action.PLAY_PAUSE"
        const val ACTION_NEXT = "dev.solus.aperture.action.NEXT"
        const val ACTION_PREVIOUS = "dev.solus.aperture.action.PREVIOUS"
        const val ACTION_STOP = "dev.solus.aperture.action.STOP"

        private const val REQUEST_CONTENT = 100
        private const val REQUEST_PREV = 101
        private const val REQUEST_PLAY_PAUSE = 102
        private const val REQUEST_NEXT = 103
        private const val REQUEST_STOP = 104

        fun start(context: Context) {
            val intent = Intent(context.applicationContext, MediaPlaybackService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context.applicationContext, intent)
            }.onFailure {
                runCatching { context.applicationContext.startService(intent) }
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context.applicationContext, MediaPlaybackService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.applicationContext.stopService(intent) }
        }
    }
}

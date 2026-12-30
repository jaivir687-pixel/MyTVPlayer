@file:OptIn(androidx.media3.common.util.UnstableApi::class)
package com.example.mytvplayer.ui.components

import android.app.Activity
import android.net.Uri
import android.view.Gravity
import android.view.KeyEvent
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.AspectRatioFrameLayout
import com.example.mytvplayer.util.DeviceUtils
import com.example.mytvplayer.util.StreamResolver
import com.example.mytvplayer.util.VideoDownloadManager
import com.example.mytvplayer.util.WatchHistoryManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

private val NetflixRed = Color(0xFFE50914)
private val PlayerPillBg = Color(0xB80A0A0A)
private val PlayerPillBorder = Color(0x4DFFFFFF)
private const val STREAM_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayer(
    videoUrl: String,
    modifier: Modifier = Modifier,
    title: String = "",
    thumbnailUrl: String = "",
    isSeries: Boolean = false,
    episodeTitle: String? = null,
    onBackClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isTv = remember { DeviceUtils.isTv(context) }

    var resolvedUrl by remember(videoUrl) { mutableStateOf<String?>(null) }
    var isResolving by remember(videoUrl) { mutableStateOf(true) }
    var forceVlcFallback by remember(videoUrl) { mutableStateOf(false) }
    var resolveTrigger by remember(videoUrl) { mutableIntStateOf(0) }

    LaunchedEffect(videoUrl, resolveTrigger) {
        isResolving = true
        resolvedUrl = StreamResolver.resolveStreamUrl(videoUrl)
        isResolving = false
    }

    if (isResolving) {
        BackHandler(enabled = onBackClick != null) { onBackClick?.invoke() }
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
                .focusable(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = NetflixRed, strokeWidth = 3.dp)
                Spacer(modifier = Modifier.height(12.dp))
                Text("Loading stream...", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        return
    }

    val directUrl = resolvedUrl?.trim().orEmpty()
    if (directUrl.isEmpty()) {
        BackHandler(enabled = onBackClick != null) { onBackClick?.invoke() }
        val retryFocus = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            if (isTv) {
                delay(60)
                try { retryFocus.requestFocus() } catch (_: Exception) {}
            }
        }
        Box(
            modifier = modifier.fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF141414),
                border = BorderStroke(1.dp, PlayerPillBorder),
                modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(0.88f).padding(16.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = NetflixRed, modifier = Modifier.size(38.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Video Unavailable", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Video link is missing or empty.", color = Color.LightGray, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (onBackClick != null) {
                            var backFocused by remember { mutableStateOf(false) }
                            Surface(
                                onClick = onBackClick,
                                shape = RoundedCornerShape(8.dp),
                                color = if (backFocused) Color.White else Color(0xFF262626),
                                border = BorderStroke(1.5.dp, if (backFocused) NetflixRed else PlayerPillBorder),
                                modifier = Modifier.onFocusChanged { backFocused = it.isFocused }
                            ) {
                                Text(
                                    "Go Back",
                                    color = if (backFocused) Color.Black else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                )
                            }
                        }
                        var retryFocused by remember { mutableStateOf(false) }
                        Surface(
                            onClick = { resolveTrigger++ },
                            shape = RoundedCornerShape(8.dp),
                            color = if (retryFocused) Color.White else NetflixRed,
                            border = BorderStroke(2.dp, if (retryFocused) NetflixRed else Color.Transparent),
                            modifier = Modifier
                                .focusRequester(retryFocus)
                                .onFocusChanged { retryFocused = it.isFocused }
                        ) {
                            Text(
                                "Retry",
                                color = if (retryFocused) Color.Black else Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }
        return
    }

    val isMkv = directUrl.contains(".mkv", ignoreCase = true) ||
            directUrl.contains("matroska", ignoreCase = true) ||
            videoUrl.contains(".mkv", ignoreCase = true)

    if (isMkv || forceVlcFallback) {
        VlcVideoPlayer(
            rawVideoUrl = videoUrl,
            directPlayableUrl = directUrl,
            modifier = modifier,
            title = title,
            thumbnailUrl = thumbnailUrl,
            isSeries = isSeries,
            episodeTitle = episodeTitle,
            onBackClick = onBackClick
        )
    } else {
        ExoVideoPlayer(
            rawVideoUrl = videoUrl,
            directPlayableUrl = directUrl,
            modifier = modifier,
            title = title,
            thumbnailUrl = thumbnailUrl,
            isSeries = isSeries,
            episodeTitle = episodeTitle,
            onFallbackToVlc = { forceVlcFallback = true },
            onBackClick = onBackClick
        )
    }
}

@Composable
private fun VlcVideoPlayer(
    rawVideoUrl: String,
    directPlayableUrl: String,
    modifier: Modifier = Modifier,
    title: String = "",
    thumbnailUrl: String = "",
    isSeries: Boolean = false,
    episodeTitle: String? = null,
    onBackClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val isTv = remember { DeviceUtils.isTv(context) }
    val coroutineScope = rememberCoroutineScope()
    val vlcMutex = remember { Mutex() }

    val libVlc = remember {
        LibVLC(
            context,
            arrayListOf(
                "--network-caching=600",
                "--http-reconnect"
            )
        )
    }
    val mediaPlayer = remember(libVlc) { MediaPlayer(libVlc) }

    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockHint by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var needsRestart by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var bufferingPercent by remember { mutableIntStateOf(0) }
    var playbackProgress by remember { mutableFloatStateOf(0f) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var totalDurationMs by remember { mutableLongStateOf(0L) }
    var currentPosLabel by remember { mutableStateOf("00:00") }
    var totalPosLabel by remember { mutableStateOf("00:00") }
    var showSettings by remember { mutableStateOf(false) }
    var seekNotice by remember { mutableStateOf<String?>(null) }
    var seekAlignRight by remember { mutableStateOf<Boolean?>(null) }
    var currentSpeed by remember { mutableFloatStateOf(1.0f) }
    var subtitlesEnabled by remember { mutableStateOf(true) }
    var audioTracks by remember { mutableStateOf<List<MediaPlayer.TrackDescription>>(emptyList()) }
    var selectedAudioId by remember { mutableIntStateOf(-1) }
    var restoredHistory by remember(directPlayableUrl) { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryNonce by remember { mutableIntStateOf(0) }

    val scaleOptions = remember {
        listOf(
            MediaPlayer.ScaleType.SURFACE_BEST_FIT to "Fit",
            MediaPlayer.ScaleType.SURFACE_FIT_SCREEN to "Zoom",
            MediaPlayer.ScaleType.SURFACE_FILL to "Fill"
        )
    }
    var scaleIndex by remember { mutableIntStateOf(0) }

    fun runVlcAction(block: () -> Unit) {
        coroutineScope.launch(Dispatchers.IO) {
            vlcMutex.withLock {
                try { block() } catch (_: Exception) {}
            }
        }
    }

    fun startVlcMedia() {
        runVlcAction {
            val media = Media(libVlc, Uri.parse(directPlayableUrl)).apply {
                setHWDecoderEnabled(true, false)
                addOption(":network-caching=600")
                addOption(":avcodec-fast")
                addOption(":http-user-agent=$STREAM_USER_AGENT")
            }
            mediaPlayer.media = media
            media.release()
            mediaPlayer.play()
        }
    }

    LaunchedEffect(directPlayableUrl, retryNonce) {
        isBuffering = true
        isPlaying = true
        needsRestart = false
        bufferingPercent = 0
        restoredHistory = false
        audioTracks = emptyList()
        currentPosMs = 0L
        totalDurationMs = 0L
        errorMessage = null

        mediaPlayer.setEventListener { event ->
            when (event.type) {
                MediaPlayer.Event.Opening,
                MediaPlayer.Event.Buffering -> {
                    val pct = event.buffering.toInt().coerceIn(0, 100)
                    bufferingPercent = pct
                    isBuffering = pct < 100
                }
                MediaPlayer.Event.LengthChanged -> {
                    val len = event.lengthChanged
                    if (len > 0) {
                        totalDurationMs = len
                        totalPosLabel = formatTime(len)
                    }
                }
                MediaPlayer.Event.TimeChanged -> {
                    val pos = event.timeChanged
                    if (pos >= 0) {
                        currentPosMs = pos
                        if (pos > 0) {
                            isBuffering = false
                            needsRestart = false
                            errorMessage = null
                        }
                        if (!isDraggingSlider) {
                            currentPosLabel = formatTime(pos)
                            if (totalDurationMs > 0) {
                                playbackProgress = (pos.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
                            }
                        }
                    }
                }
                MediaPlayer.Event.Playing -> {
                    isPlaying = true
                    needsRestart = false
                    errorMessage = null
                    if (currentPosMs > 0) isBuffering = false
                }
                MediaPlayer.Event.Paused -> {
                    isPlaying = false
                    isBuffering = false
                }
                MediaPlayer.Event.Stopped,
                MediaPlayer.Event.EndReached -> {
                    isPlaying = false
                    isBuffering = false
                    needsRestart = true
                    if (currentPosMs == 0L && totalDurationMs == 0L) {
                        errorMessage = "Stream ended or could not be opened. Tap Retry."
                    }
                }
                MediaPlayer.Event.EncounteredError -> {
                    isPlaying = false
                    isBuffering = false
                    needsRestart = true
                    errorMessage = "Unable to play this stream. Check your connection or link."
                }
            }
        }

        withContext(Dispatchers.IO) {
            vlcMutex.withLock {
                try {
                    val media = Media(libVlc, Uri.parse(directPlayableUrl)).apply {
                        setHWDecoderEnabled(true, false)
                        addOption(":network-caching=600")
                        addOption(":avcodec-fast")
                        addOption(":http-user-agent=$STREAM_USER_AGENT")
                    }
                    mediaPlayer.media = media
                    media.release()
                    mediaPlayer.play()
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        isPlaying = false
                        isBuffering = false
                        errorMessage = e.localizedMessage ?: "Failed to load stream"
                    }
                }
            }
        }
    }

    // Watchdog: if stream is stuck buffering at 00:00 for 22 seconds, show Retry UI
    LaunchedEffect(directPlayableUrl, retryNonce) {
        delay(22_000)
        if (isBuffering && currentPosMs == 0L && errorMessage == null) {
            isBuffering = false
            isPlaying = false
            needsRestart = true
            errorMessage = "Stream took too long to respond. Tap Retry."
        }
    }

    LaunchedEffect(totalDurationMs) {
        if (totalDurationMs > 0 && !restoredHistory) {
            restoredHistory = true
            val savedPos = WatchHistoryManager.getSavedPosition(context, rawVideoUrl)
            if (savedPos in 3001L until (totalDurationMs - 5000L)) {
                currentPosMs = savedPos
                runVlcAction { mediaPlayer.time = savedPos }
            }
        }
    }

    LaunchedEffect(showSettings) {
        if (showSettings && audioTracks.isEmpty()) {
            withContext(Dispatchers.IO) {
                vlcMutex.withLock {
                    try {
                        val tracks = mediaPlayer.audioTracks?.filter { it.id >= 0 } ?: emptyList()
                        val activeId = mediaPlayer.audioTrack
                        withContext(Dispatchers.Main) {
                            audioTracks = tracks
                            selectedAudioId = activeId
                        }
                    } catch (_: Exception) {}
                }
            }
        }
    }

    LaunchedEffect(directPlayableUrl) {
        while (true) {
            delay(5000)
            if (totalDurationMs > 0 && currentPosMs > 3000) {
                WatchHistoryManager.saveProgress(
                    context = context,
                    videoUrl = rawVideoUrl,
                    title = title.ifEmpty { "Video" },
                    thumbnailUrl = thumbnailUrl,
                    position = currentPosMs,
                    duration = totalDurationMs,
                    isSeries = isSeries,
                    episodeTitle = episodeTitle
                )
            }
        }
    }

    DisposableEffect(mediaPlayer) {
        onDispose {
            if (totalDurationMs > 0 && currentPosMs > 0) {
                WatchHistoryManager.saveProgress(
                    context = context,
                    videoUrl = rawVideoUrl,
                    title = title.ifEmpty { "Video" },
                    thumbnailUrl = thumbnailUrl,
                    position = currentPosMs,
                    duration = totalDurationMs,
                    isSeries = isSeries,
                    episodeTitle = episodeTitle
                )
            }
            try {
                mediaPlayer.setEventListener(null)
                mediaPlayer.detachViews()
            } catch (_: Exception) {}

            CoroutineScope(Dispatchers.IO).launch {
                vlcMutex.withLock {
                    try {
                        mediaPlayer.stop()
                        mediaPlayer.release()
                        libVlc.release()
                    } catch (_: Exception) {}
                }
            }
        }
    }

    fun seekRelative(deltaMs: Long) {
        interactionTick++
        if (totalDurationMs > 0) {
            val target = (currentPosMs + deltaMs).coerceIn(0L, totalDurationMs)
            currentPosMs = target
            currentPosLabel = formatTime(target)
            playbackProgress = (target.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
            isBuffering = true
            runVlcAction { mediaPlayer.time = target }
            seekAlignRight = deltaMs >= 0
            val sec = kotlin.math.abs(deltaMs / 1000)
            seekNotice = if (deltaMs >= 0) "+${sec}s" else "-${sec}s"
        }
    }

    NetflixPlayerShell(
        modifier = modifier,
        activity = activity,
        isTv = isTv,
        title = title,
        episodeTitle = episodeTitle,
        badgeText = "VLC",
        isLiveStream = false,
        canDownload = !directPlayableUrl.startsWith("file:", ignoreCase = true),
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        bufferingPercent = bufferingPercent,
        errorMessage = errorMessage,
        isLocked = isLocked,
        showUnlockHint = showUnlockHint,
        showControls = showControls,
        showSettings = showSettings,
        isDraggingSlider = isDraggingSlider,
        interactionTick = interactionTick,
        currentPosLabel = currentPosLabel,
        totalPosLabel = totalPosLabel,
        playbackProgress = playbackProgress,
        seekNotice = seekNotice,
        seekAlignRight = seekAlignRight,
        aspectLabel = scaleOptions[scaleIndex].second,
        currentSpeed = currentSpeed,
        captionsOn = subtitlesEnabled,
        audioItems = audioTracks.map { (it.name ?: "Audio ${it.id}") to (it.id == selectedAudioId) },
        onShowControlsChange = { showControls = it },
        onShowSettingsChange = { showSettings = it },
        onLockToggle = {
            isLocked = !isLocked
            showControls = !isLocked
            showUnlockHint = isLocked
        },
        onShowUnlockHintChange = { showUnlockHint = it },
        onSeekNoticeClear = {
            seekNotice = null
            seekAlignRight = null
        },
        onUserInteract = { interactionTick++ },
        onRetry = {
            errorMessage = null
            retryNonce++
        },
        onBackClick = onBackClick,
        onPlayPause = {
            interactionTick++
            if (needsRestart) {
                needsRestart = false
                isBuffering = true
                isPlaying = true
                currentPosMs = 0L
                startVlcMedia()
            } else if (isPlaying) {
                isPlaying = false
                isBuffering = false
                runVlcAction { mediaPlayer.pause() }
            } else {
                isPlaying = true
                runVlcAction { mediaPlayer.play() }
            }
        },
        onRewind10 = { seekRelative(-10_000L) },
        onForward10 = { seekRelative(10_000L) },
        onStepSeek = { deltaMs -> seekRelative(deltaMs) },
        onSliderChange = { progress ->
            isDraggingSlider = true
            interactionTick++
            playbackProgress = progress
            if (totalDurationMs > 0) {
                currentPosLabel = formatTime((progress * totalDurationMs).toLong())
            }
        },
        onSliderChangeFinished = {
            interactionTick++
            if (totalDurationMs > 0) {
                val target = (playbackProgress * totalDurationMs).toLong()
                currentPosMs = target
                isBuffering = true
                runVlcAction { mediaPlayer.time = target }
            }
            isDraggingSlider = false
        },
        onToggleCaptions = {
            interactionTick++
            val nextState = !subtitlesEnabled
            subtitlesEnabled = nextState
            runVlcAction {
                val spuTracks = mediaPlayer.spuTracks?.filter { it.id >= 0 } ?: emptyList()
                if (nextState && spuTracks.isNotEmpty()) {
                    mediaPlayer.setSpuTrack(spuTracks.first().id)
                } else {
                    mediaPlayer.setSpuTrack(-1)
                }
            }
        },
        onSelectAudio = { idx ->
            interactionTick++
            audioTracks.getOrNull(idx)?.let { track ->
                selectedAudioId = track.id
                runVlcAction { mediaPlayer.setAudioTrack(track.id) }
            }
        },
        onSelectSpeed = { speed ->
            interactionTick++
            currentSpeed = speed
            runVlcAction { mediaPlayer.setRate(speed) }
        },
        onCycleAspect = {
            interactionTick++
            scaleIndex = (scaleIndex + 1) % scaleOptions.size
            try { mediaPlayer.setVideoScale(scaleOptions[scaleIndex].first) } catch (_: Exception) {}
        },
        onDownloadClick = {
            interactionTick++
            VideoDownloadManager.startDownload(
                context = context,
                videoUrl = directPlayableUrl,
                title = title.ifEmpty { "Movie_${System.currentTimeMillis()}" },
                thumbnailUrl = thumbnailUrl
            )
        },
        videoSurface = {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    VLCVideoLayout(ctx).apply {
                        keepScreenOn = true
                        isFocusable = false
                        isFocusableInTouchMode = false
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        mediaPlayer.attachViews(this, null, false, false)
                    }
                }
            )
        }
    )
}

@OptIn(UnstableApi::class)
@Composable
private fun ExoVideoPlayer(
    rawVideoUrl: String,
    directPlayableUrl: String,
    modifier: Modifier = Modifier,
    title: String = "",
    thumbnailUrl: String = "",
    isSeries: Boolean = false,
    episodeTitle: String? = null,
    onFallbackToVlc: () -> Unit = {},
    onBackClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val isTv = remember { DeviceUtils.isTv(context) }

    val okHttpClient = remember {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val exoPlayer = remember {
        val httpDataSourceFactory = androidx.media3.datasource.okhttp.OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent(STREAM_USER_AGENT)

        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)

        val mediaSourceFactory = DefaultMediaSourceFactory(context, extractorsFactory)
            .setDataSourceFactory(DefaultDataSource.Factory(context, httpDataSourceFactory))

        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .build().apply {
                playWhenReady = true
            }
    }

    var showControls by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showUnlockHint by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var isLiveStream by remember { mutableStateOf(false) }
    var playbackProgress by remember { mutableFloatStateOf(0f) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    var currentPosLabel by remember { mutableStateOf("00:00") }
    var totalPosLabel by remember { mutableStateOf("00:00") }
    var showSettings by remember { mutableStateOf(false) }
    var aspectFrameLayout by remember { mutableStateOf<AspectRatioFrameLayout?>(null) }
    var seekNotice by remember { mutableStateOf<String?>(null) }
    var seekAlignRight by remember { mutableStateOf<Boolean?>(null) }
    var tracks by remember { mutableStateOf<Tracks?>(null) }
    var currentSpeed by remember { mutableFloatStateOf(1.0f) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryNonce by remember { mutableIntStateOf(0) }

    val resizeOptions = remember {
        listOf(
            AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Zoom",
            AspectRatioFrameLayout.RESIZE_MODE_FILL to "Fill"
        )
    }
    var resizeIndex by remember { mutableIntStateOf(0) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (exoPlayer.playbackState != Player.STATE_ENDED) {
                    isPlaying = playWhenReady
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                if (playing) {
                    isPlaying = true
                    isBuffering = false
                }
            }

            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_BUFFERING -> {
                        isBuffering = true
                        isPlaying = exoPlayer.playWhenReady
                    }
                    Player.STATE_READY -> {
                        isBuffering = false
                        errorMessage = null
                        isPlaying = exoPlayer.playWhenReady
                        val live = exoPlayer.isCurrentMediaItemLive
                        isLiveStream = live
                        totalPosLabel = if (isLiveStream) "LIVE" else if (exoPlayer.duration > 0) formatTime(exoPlayer.duration) else "00:00"
                    }
                    Player.STATE_ENDED -> {
                        isBuffering = false
                        isPlaying = false
                    }
                    Player.STATE_IDLE -> {
                        isBuffering = false
                        if (errorMessage != null) isPlaying = false
                    }
                }
            }

            override fun onTracksChanged(newTracks: Tracks) { tracks = newTracks }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    aspectFrameLayout?.setAspectRatio(ratio)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                isPlaying = false
                android.util.Log.e("VideoPlayer", "ExoPlayer Error: ${error.message}", error)
                if (!directPlayableUrl.contains(".m3u8", ignoreCase = true)) {
                    onFallbackToVlc()
                } else {
                    errorMessage = error.localizedMessage ?: "Playback failed"
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    LaunchedEffect(directPlayableUrl, retryNonce) {
        isBuffering = true
        isPlaying = true
        errorMessage = null
        val isHls = directPlayableUrl.contains(".m3u8", ignoreCase = true)
        val mediaItem = MediaItem.Builder()
            .setUri(directPlayableUrl)
            .apply { if (isHls) setMimeType(MimeTypes.APPLICATION_M3U8) }
            .build()

        val savedPosition = WatchHistoryManager.getSavedPosition(context, rawVideoUrl)
        isLiveStream = false

        exoPlayer.setMediaItem(mediaItem)
        if (!isLiveStream && savedPosition > 3000) {
            exoPlayer.seekTo(savedPosition)
        }
        exoPlayer.playWhenReady = true
        exoPlayer.prepare()
        exoPlayer.play()
    }

    // Watchdog: if stuck buffering at 00:00 for 18s on a non-HLS link, fallback to LibVLC
    LaunchedEffect(directPlayableUrl, retryNonce) {
        delay(18_000)
        if (isBuffering && exoPlayer.currentPosition == 0L && errorMessage == null) {
            if (!directPlayableUrl.contains(".m3u8", ignoreCase = true)) {
                onFallbackToVlc()
            } else {
                isBuffering = false
                isPlaying = false
                errorMessage = "Live stream took too long to load. Tap Retry."
            }
        }
    }

    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            if (!isLiveStream) {
                if (!isDraggingSlider) {
                    currentPosLabel = formatTime(exoPlayer.currentPosition)
                    if (exoPlayer.duration > 0) {
                        playbackProgress = (exoPlayer.currentPosition.toFloat() / exoPlayer.duration).coerceIn(0f, 1f)
                    }
                }
            } else {
                currentPosLabel = "● LIVE"
                totalPosLabel = "LIVE"
                playbackProgress = 1f
            }

            tick++
            if (!isLiveStream && tick % 10 == 0 && exoPlayer.duration > 0 && exoPlayer.currentPosition > 0) {
                WatchHistoryManager.saveProgress(
                    context = context,
                    videoUrl = rawVideoUrl,
                    title = title.ifEmpty { "Video" },
                    thumbnailUrl = thumbnailUrl,
                    position = exoPlayer.currentPosition,
                    duration = exoPlayer.duration,
                    isSeries = isSeries,
                    episodeTitle = episodeTitle
                )
            }
            delay(500)
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            if (!isLiveStream && exoPlayer.duration > 0 && exoPlayer.currentPosition > 0) {
                WatchHistoryManager.saveProgress(
                    context = context,
                    videoUrl = rawVideoUrl,
                    title = title.ifEmpty { "Video" },
                    thumbnailUrl = thumbnailUrl,
                    position = exoPlayer.currentPosition,
                    duration = exoPlayer.duration,
                    isSeries = isSeries,
                    episodeTitle = episodeTitle
                )
            }
            exoPlayer.clearVideoTextureView(null)
            exoPlayer.stop()
            exoPlayer.release()
        }
    }

    val flatAudioTracks = remember(tracks) {
        val list = mutableListOf<Triple<Tracks.Group, Int, Pair<String, Boolean>>>()
        tracks?.groups?.filter { it.type == C.TRACK_TYPE_AUDIO }?.forEach { group ->
            for (i in 0 until group.length) {
                val lang = group.getTrackFormat(i).language?.uppercase() ?: "Track ${list.size + 1}"
                list.add(Triple(group, i, lang to group.isTrackSelected(i)))
            }
        }
        list
    }

    val captionsOn = !exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)

    fun seekRelative(deltaMs: Long) {
        interactionTick++
        if (!isLiveStream && exoPlayer.duration > 0) {
            val target = (exoPlayer.currentPosition + deltaMs).coerceIn(0L, exoPlayer.duration)
            exoPlayer.seekTo(target)
            currentPosLabel = formatTime(target)
            playbackProgress = (target.toFloat() / exoPlayer.duration.toFloat()).coerceIn(0f, 1f)
            seekAlignRight = deltaMs >= 0
            val sec = kotlin.math.abs(deltaMs / 1000)
            seekNotice = if (deltaMs >= 0) "+${sec}s" else "-${sec}s"
        }
    }

    NetflixPlayerShell(
        modifier = modifier,
        activity = activity,
        isTv = isTv,
        title = title,
        episodeTitle = episodeTitle,
        badgeText = if (isLiveStream) "LIVE" else "HD",
        isLiveStream = isLiveStream,
        canDownload = !directPlayableUrl.startsWith("file:", ignoreCase = true),
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        bufferingPercent = 0,
        errorMessage = errorMessage,
        isLocked = isLocked,
        showUnlockHint = showUnlockHint,
        showControls = showControls,
        showSettings = showSettings,
        isDraggingSlider = isDraggingSlider,
        interactionTick = interactionTick,
        currentPosLabel = currentPosLabel,
        totalPosLabel = totalPosLabel,
        playbackProgress = playbackProgress,
        seekNotice = seekNotice,
        seekAlignRight = seekAlignRight,
        aspectLabel = resizeOptions[resizeIndex].second,
        currentSpeed = currentSpeed,
        captionsOn = captionsOn,
        audioItems = flatAudioTracks.map { it.third },
        onShowControlsChange = { showControls = it },
        onShowSettingsChange = { showSettings = it },
        onLockToggle = {
            isLocked = !isLocked
            showControls = !isLocked
            showUnlockHint = isLocked
        },
        onShowUnlockHintChange = { showUnlockHint = it },
        onSeekNoticeClear = {
            seekNotice = null
            seekAlignRight = null
        },
        onUserInteract = { interactionTick++ },
        onRetry = {
            errorMessage = null
            retryNonce++
        },
        onBackClick = onBackClick,
        onPlayPause = {
            interactionTick++
            when {
                exoPlayer.playbackState == Player.STATE_ENDED -> {
                    exoPlayer.seekTo(0L)
                    exoPlayer.playWhenReady = true
                    exoPlayer.play()
                    isPlaying = true
                }
                exoPlayer.playbackState == Player.STATE_IDLE -> {
                    isBuffering = true
                    exoPlayer.playWhenReady = true
                    exoPlayer.prepare()
                    exoPlayer.play()
                    isPlaying = true
                }
                exoPlayer.playWhenReady -> {
                    exoPlayer.pause()
                    isPlaying = false
                }
                else -> {
                    exoPlayer.play()
                    isPlaying = true
                }
            }
        },
        onRewind10 = { seekRelative(-10_000L) },
        onForward10 = { seekRelative(10_000L) },
        onStepSeek = { deltaMs -> seekRelative(deltaMs) },
        onSliderChange = { progress ->
            isDraggingSlider = true
            interactionTick++
            playbackProgress = progress
            if (exoPlayer.duration > 0) {
                currentPosLabel = formatTime((progress * exoPlayer.duration).toLong())
            }
        },
        onSliderChangeFinished = {
            interactionTick++
            if (exoPlayer.duration > 0) {
                exoPlayer.seekTo((playbackProgress * exoPlayer.duration).toLong())
            }
            isDraggingSlider = false
        },
        onToggleCaptions = {
            interactionTick++
            val newState = !captionsOn
            exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !newState)
                .build()
        },
        onSelectAudio = { idx ->
            interactionTick++
            flatAudioTracks.getOrNull(idx)?.let { (group, trackIndex, _) ->
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                    .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
                    .build()
            }
        },
        onSelectSpeed = { speed ->
            interactionTick++
            currentSpeed = speed
            exoPlayer.setPlaybackSpeed(speed)
        },
        onCycleAspect = {
            interactionTick++
            resizeIndex = (resizeIndex + 1) % resizeOptions.size
            aspectFrameLayout?.resizeMode = resizeOptions[resizeIndex].first
        },
        onDownloadClick = {
            interactionTick++
            VideoDownloadManager.startDownload(
                context = context,
                videoUrl = directPlayableUrl,
                title = title.ifEmpty { "Movie_${System.currentTimeMillis()}" },
                thumbnailUrl = thumbnailUrl
            )
        },
        videoSurface = {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    AspectRatioFrameLayout(ctx).apply {
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        isFocusable = false
                        isFocusableInTouchMode = false
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            Gravity.CENTER
                        )
                        val textureView = TextureView(ctx).apply {
                            keepScreenOn = true
                            isFocusable = false
                            isFocusableInTouchMode = false
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                        addView(textureView)
                        exoPlayer.setVideoTextureView(textureView)
                        aspectFrameLayout = this
                    }
                },
                update = { frameLayout -> aspectFrameLayout = frameLayout }
            )
        }
    )
}

@Composable
private fun NetflixPlayerShell(
    modifier: Modifier,
    activity: Activity?,
    isTv: Boolean,
    title: String,
    episodeTitle: String?,
    badgeText: String,
    isLiveStream: Boolean,
    canDownload: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    bufferingPercent: Int,
    errorMessage: String?,
    isLocked: Boolean,
    showUnlockHint: Boolean,
    showControls: Boolean,
    showSettings: Boolean,
    isDraggingSlider: Boolean,
    interactionTick: Int,
    currentPosLabel: String,
    totalPosLabel: String,
    playbackProgress: Float,
    seekNotice: String?,
    seekAlignRight: Boolean?,
    aspectLabel: String,
    currentSpeed: Float,
    captionsOn: Boolean,
    audioItems: List<Pair<String, Boolean>>,
    onShowControlsChange: (Boolean) -> Unit,
    onShowSettingsChange: (Boolean) -> Unit,
    onLockToggle: () -> Unit,
    onShowUnlockHintChange: (Boolean) -> Unit,
    onSeekNoticeClear: () -> Unit,
    onUserInteract: () -> Unit,
    onRetry: () -> Unit,
    onBackClick: (() -> Unit)?,
    onPlayPause: () -> Unit,
    onRewind10: () -> Unit,
    onForward10: () -> Unit,
    onStepSeek: (Long) -> Unit,
    onSliderChange: (Float) -> Unit,
    onSliderChangeFinished: () -> Unit,
    onToggleCaptions: () -> Unit,
    onSelectAudio: (Int) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onCycleAspect: () -> Unit,
    onDownloadClick: () -> Unit,
    videoSurface: @Composable () -> Unit
) {
    val backButtonFocus = remember { FocusRequester() }
    val rewindFocus = remember { FocusRequester() }
    val playButtonFocus = remember { FocusRequester() }
    val forwardFocus = remember { FocusRequester() }
    val sliderFocus = remember { FocusRequester() }
    val bottomFirstFocus = remember { FocusRequester() }
    val menuFirstFocus = remember { FocusRequester() }
    val retryButtonFocus = remember { FocusRequester() }
    val playerContainerFocus = remember { FocusRequester() }

    val controlsVisible = errorMessage == null && !isLocked && !showSettings && (showControls || !isPlaying)

    BackHandler(enabled = true) {
        when {
            errorMessage != null -> onBackClick?.invoke()
            showSettings -> onShowSettingsChange(false)
            isLocked -> onLockToggle()
            showControls -> onShowControlsChange(false)
            else -> onBackClick?.invoke()
        }
    }

    DisposableEffect(showControls, isLocked) {
        if (activity != null) {
            val window = activity.window
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (!showControls || isLocked) {
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null) {
                val insetsController = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(showControls, isPlaying, showSettings, isDraggingSlider, interactionTick, errorMessage) {
        if (errorMessage == null && showControls && isPlaying && !showSettings && !isDraggingSlider) {
            delay(5000)
            onShowControlsChange(false)
        }
    }

    LaunchedEffect(showUnlockHint) {
        if (showUnlockHint) {
            delay(2500)
            onShowUnlockHintChange(false)
        }
    }

    LaunchedEffect(controlsVisible, showSettings, errorMessage) {
        if (isTv && errorMessage == null && !isLocked && !showSettings) {
            if (controlsVisible) {
                delay(50)
                try { playButtonFocus.requestFocus() } catch (_: Exception) {}
            } else {
                delay(50)
                try { playerContainerFocus.requestFocus() } catch (_: Exception) {}
            }
        }
    }

    LaunchedEffect(errorMessage) {
        if (isTv && errorMessage != null) {
            delay(60)
            try { retryButtonFocus.requestFocus() } catch (_: Exception) {}
        }
    }

    LaunchedEffect(seekNotice) {
        if (seekNotice != null) {
            delay(700)
            onSeekNoticeClear()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(playerContainerFocus)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown && errorMessage == null && !isLocked && !showSettings) {
                    val code = keyEvent.nativeKeyEvent.keyCode
                    if (code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
                        code == KeyEvent.KEYCODE_MEDIA_PLAY ||
                        code == KeyEvent.KEYCODE_MEDIA_PAUSE
                    ) {
                        onShowControlsChange(true)
                        onPlayPause()
                        return@onPreviewKeyEvent true
                    }

                    if (!controlsVisible) {
                        when (code) {
                            KeyEvent.KEYCODE_DPAD_CENTER,
                            KeyEvent.KEYCODE_ENTER,
                            KeyEvent.KEYCODE_DPAD_UP,
                            KeyEvent.KEYCODE_DPAD_DOWN,
                            KeyEvent.KEYCODE_DPAD_LEFT,
                            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                onShowControlsChange(true)
                                return@onPreviewKeyEvent true
                            }
                        }
                    }
                }
                false
            }
    ) {
        videoSurface()

        // Non-focusable Touch Surface
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLocked, showUnlockHint, showControls, showSettings, errorMessage) {
                    detectTapGestures(
                        onTap = {
                            if (errorMessage != null) return@detectTapGestures
                            if (showSettings) {
                                onShowSettingsChange(false)
                            } else if (isLocked) {
                                onShowUnlockHintChange(!showUnlockHint)
                            } else {
                                onShowControlsChange(!showControls)
                            }
                        }
                    )
                }
        )

        // Buffering Spinner (Center when controls hidden, compact top-center pill when controls visible)
        if (isBuffering && errorMessage == null) {
            if (!controlsVisible) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.78f))
                            .border(1.dp, PlayerPillBorder, RoundedCornerShape(16.dp))
                            .padding(horizontal = 24.dp, vertical = 16.dp)
                    ) {
                        CircularProgressIndicator(color = NetflixRed, modifier = Modifier.size(36.dp), strokeWidth = 3.5.dp)
                        if (bufferingPercent in 1..99) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Loading $bufferingPercent%",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 70.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black.copy(alpha = 0.80f))
                        .border(1.dp, PlayerPillBorder, RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = NetflixRed, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (bufferingPercent in 1..99) "Buffering $bufferingPercent%" else "Buffering...",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        if (seekNotice != null && errorMessage == null) {
            val align = when (seekAlignRight) {
                false -> Alignment.CenterStart
                true -> Alignment.CenterEnd
                null -> Alignment.Center
            }
            Box(
                modifier = Modifier.fillMaxSize().padding(horizontal = 40.dp),
                contentAlignment = align
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black.copy(alpha = 0.85f))
                        .border(1.dp, NetflixRed, RoundedCornerShape(24.dp))
                        .padding(horizontal = 16.dp, vertical = 9.dp)
                ) {
                    Icon(
                        imageVector = if (seekAlignRight == true) Icons.Default.Forward10 else Icons.Default.Replay10,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(seekNotice, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        AnimatedVisibility(
            visible = isLocked && showUnlockHint && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp)
        ) {
            Surface(
                onClick = onLockToggle,
                shape = RoundedCornerShape(28.dp),
                color = Color.Black.copy(alpha = 0.88f),
                border = BorderStroke(1.5.dp, Color.White)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.LockOpen, contentDescription = "Unlock", tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Tap to Unlock Screen", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (controlsVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent)))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f))))
                )

                // TOP BAR
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).padding(end = 12.dp)
                    ) {
                        if (onBackClick != null) {
                            var isBackFocused by remember { mutableStateOf(false) }
                            Surface(
                                onClick = onBackClick,
                                shape = CircleShape,
                                color = if (isBackFocused) NetflixRed else PlayerPillBg,
                                border = BorderStroke(if (isBackFocused) 2.dp else 1.dp, if (isBackFocused) Color.White else PlayerPillBorder),
                                modifier = Modifier
                                    .size(42.dp)
                                    .focusRequester(backButtonFocus)
                                    .focusProperties { down = playButtonFocus }
                                    .onFocusChanged {
                                        isBackFocused = it.isFocused
                                        if (it.isFocused) onUserInteract()
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (title.isNotEmpty()) {
                                    Text(
                                        text = title,
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (isLiveStream) NetflixRed else PlayerPillBg)
                                        .border(1.dp, if (isLiveStream) NetflixRed else PlayerPillBorder, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isLiveStream) "● LIVE" else badgeText,
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            if (!episodeTitle.isNullOrBlank()) {
                                Text(
                                    text = episodeTitle,
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (!isTv && !isLiveStream && canDownload) {
                        Surface(
                            onClick = onDownloadClick,
                            shape = CircleShape,
                            color = PlayerPillBg,
                            border = BorderStroke(1.dp, PlayerPillBorder),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Download, contentDescription = "Download", tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }

                // CENTER TRANSPORT CONTROLS
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(42.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isLiveStream) {
                        var isRewindFocused by remember { mutableStateOf(false) }
                        Surface(
                            onClick = onRewind10,
                            shape = CircleShape,
                            color = if (isRewindFocused) NetflixRed else PlayerPillBg,
                            border = BorderStroke(if (isRewindFocused) 2.dp else 1.5.dp, if (isRewindFocused) Color.White else PlayerPillBorder),
                            modifier = Modifier
                                .size(56.dp)
                                .focusRequester(rewindFocus)
                                .focusProperties {
                                    right = playButtonFocus
                                    if (onBackClick != null) up = backButtonFocus
                                    down = sliderFocus
                                }
                                .onFocusChanged {
                                    isRewindFocused = it.isFocused
                                    if (it.isFocused) onUserInteract()
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Replay10, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(30.dp))
                            }
                        }
                    }

                    var isPlayFocused by remember { mutableStateOf(false) }
                    Surface(
                        onClick = onPlayPause,
                        shape = CircleShape,
                        color = if (isPlayFocused) NetflixRed else Color.White,
                        border = BorderStroke(2.dp, if (isPlayFocused) Color.White else Color.Black.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .size(72.dp)
                            .focusRequester(playButtonFocus)
                            .focusProperties {
                                if (!isLiveStream) {
                                    left = rewindFocus
                                    right = forwardFocus
                                    down = sliderFocus
                                } else {
                                    down = bottomFirstFocus
                                }
                                if (onBackClick != null) up = backButtonFocus
                            }
                            .onFocusChanged {
                                isPlayFocused = it.isFocused
                                if (it.isFocused) onUserInteract()
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = if (isPlayFocused) Color.White else Color.Black,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }

                    if (!isLiveStream) {
                        var isForwardFocused by remember { mutableStateOf(false) }
                        Surface(
                            onClick = onForward10,
                            shape = CircleShape,
                            color = if (isForwardFocused) NetflixRed else PlayerPillBg,
                            border = BorderStroke(if (isForwardFocused) 2.dp else 1.5.dp, if (isForwardFocused) Color.White else PlayerPillBorder),
                            modifier = Modifier
                                .size(56.dp)
                                .focusRequester(forwardFocus)
                                .focusProperties {
                                    left = playButtonFocus
                                    if (onBackClick != null) up = backButtonFocus
                                    down = sliderFocus
                                }
                                .onFocusChanged {
                                    isForwardFocused = it.isFocused
                                    if (it.isFocused) onUserInteract()
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Forward10, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(30.dp))
                            }
                        }
                    }
                }

                // BOTTOM SEEKBAR + ACTION ROW
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    if (!isLiveStream) {
                        var isSliderFocused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = currentPosLabel,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .then(
                                        if (isSliderFocused) Modifier
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .border(1.5.dp, Color.White, RoundedCornerShape(14.dp))
                                        else Modifier
                                    )
                                    .padding(horizontal = 8.dp)
                            ) {
                                Slider(
                                    value = playbackProgress,
                                    onValueChange = onSliderChange,
                                    onValueChangeFinished = onSliderChangeFinished,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(sliderFocus)
                                        .focusProperties {
                                            up = playButtonFocus
                                            down = bottomFirstFocus
                                        }
                                        .onFocusChanged {
                                            isSliderFocused = it.isFocused
                                            if (it.isFocused) onUserInteract()
                                        }
                                        .onPreviewKeyEvent { keyEvent ->
                                            if (isTv && keyEvent.type == KeyEventType.KeyDown) {
                                                when (keyEvent.nativeKeyEvent.keyCode) {
                                                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                                                        onStepSeek(-15_000L)
                                                        return@onPreviewKeyEvent true
                                                    }
                                                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                                                        onStepSeek(15_000L)
                                                        return@onPreviewKeyEvent true
                                                    }
                                                }
                                            }
                                            false
                                        },
                                    colors = SliderDefaults.colors(
                                        thumbColor = if (isSliderFocused) Color.White else NetflixRed,
                                        activeTrackColor = NetflixRed,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                                    )
                                )
                            }
                            Text(
                                text = totalPosLabel,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Text(
                            text = "● LIVE BROADCAST",
                            color = NetflixRed,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val upTarget = if (isLiveStream) playButtonFocus else sliderFocus

                        if (!isLiveStream) {
                            NetflixBottomAction(
                                icon = Icons.Default.Speed,
                                label = "Speed (${currentSpeed}x)",
                                modifier = Modifier
                                    .focusRequester(bottomFirstFocus)
                                    .focusProperties { up = upTarget },
                                onFocus = onUserInteract,
                                onClick = {
                                    onUserInteract()
                                    onShowSettingsChange(true)
                                }
                            )
                        }

                        if (!isTv) {
                            NetflixBottomAction(
                                icon = Icons.Default.Lock,
                                label = "Lock",
                                onFocus = onUserInteract,
                                onClick = onLockToggle
                            )
                        }

                        NetflixBottomAction(
                            icon = Icons.Default.Subtitles,
                            label = "Audio & CC",
                            modifier = (if (isLiveStream) Modifier.focusRequester(bottomFirstFocus) else Modifier)
                                .focusProperties { up = upTarget },
                            onFocus = onUserInteract,
                            onClick = {
                                onUserInteract()
                                onShowSettingsChange(true)
                            }
                        )

                        NetflixBottomAction(
                            icon = Icons.Default.AspectRatio,
                            label = aspectLabel,
                            modifier = Modifier.focusProperties { up = upTarget },
                            onFocus = onUserInteract,
                            onClick = onCycleAspect
                        )
                    }
                }
            }
        }

        // Settings Modal
        if (showSettings && errorMessage == null) {
            BackHandler { onShowSettingsChange(false) }

            LaunchedEffect(Unit) {
                if (isTv) {
                    delay(60)
                    try { menuFirstFocus.requestFocus() } catch (_: Exception) {}
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .pointerInput(Unit) {
                        detectTapGestures { onShowSettingsChange(false) }
                    },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF141414),
                    border = BorderStroke(1.dp, PlayerPillBorder),
                    modifier = Modifier
                        .widthIn(max = 400.dp)
                        .fillMaxWidth(0.90f)
                        .padding(16.dp)
                        .pointerInput(Unit) {
                            detectTapGestures {}
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Audio, Subtitles & Speed", fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = 17.sp)

                            var isCloseIconFocused by remember { mutableStateOf(false) }
                            Surface(
                                onClick = { onShowSettingsChange(false) },
                                shape = CircleShape,
                                color = if (isCloseIconFocused) NetflixRed else Color(0xFF262626),
                                border = BorderStroke(1.dp, if (isCloseIconFocused) Color.White else PlayerPillBorder),
                                modifier = Modifier
                                    .size(34.dp)
                                    .onFocusChanged { isCloseIconFocused = it.isFocused }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        var isSubFocused by remember { mutableStateOf(false) }
                        Surface(
                            onClick = onToggleCaptions,
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSubFocused) NetflixRed else Color(0xFF222222),
                            border = BorderStroke(if (isSubFocused) 2.dp else 1.dp, if (isSubFocused) Color.White else PlayerPillBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(menuFirstFocus)
                                .onFocusChanged { isSubFocused = it.isFocused }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Subtitles / CC", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(
                                    text = if (captionsOn) "ON" else "OFF",
                                    color = if (isSubFocused) Color.White else if (captionsOn) NetflixRed else Color.Gray,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        if (audioItems.isNotEmpty()) {
                            Text("Audio Track", color = Color.LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                audioItems.forEachIndexed { idx, (label, isSelected) ->
                                    var isAudioFocused by remember { mutableStateOf(false) }
                                    Surface(
                                        onClick = {
                                            onSelectAudio(idx)
                                            onShowSettingsChange(false)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isAudioFocused) NetflixRed else if (isSelected) NetflixRed.copy(alpha = 0.22f) else Color(0xFF222222),
                                        border = BorderStroke(
                                            if (isAudioFocused) 2.dp else 1.dp,
                                            if (isAudioFocused) Color.White else if (isSelected) NetflixRed else PlayerPillBorder
                                        ),
                                        modifier = Modifier.fillMaxWidth().onFocusChanged { isAudioFocused = it.isFocused }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = label,
                                                color = Color.White,
                                                fontSize = 13.sp,
                                                fontWeight = if (isSelected || isAudioFocused) FontWeight.Bold else FontWeight.Medium
                                            )
                                            if (isSelected) {
                                                Text(
                                                    "ACTIVE",
                                                    color = if (isAudioFocused) Color.White else NetflixRed,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!isLiveStream) {
                            Text("Playback Speed", color = Color.LightGray, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (speed in listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)) {
                                    val isCurrent = currentSpeed == speed
                                    var isSpeedFocused by remember { mutableStateOf(false) }
                                    Surface(
                                        onClick = { onSelectSpeed(speed) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSpeedFocused || isCurrent) NetflixRed else Color(0xFF222222),
                                        border = BorderStroke(
                                            if (isSpeedFocused) 2.dp else 1.dp,
                                            if (isSpeedFocused) Color.White else if (isCurrent) NetflixRed else PlayerPillBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .onFocusChanged { isSpeedFocused = it.isFocused }
                                    ) {
                                        Box(modifier = Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${speed}x",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        var isApplyFocused by remember { mutableStateOf(false) }
                        Surface(
                            onClick = { onShowSettingsChange(false) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isApplyFocused) Color.White else NetflixRed,
                            border = BorderStroke(2.dp, if (isApplyFocused) NetflixRed else Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isApplyFocused = it.isFocused }
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Apply & Close",
                                    color = if (isApplyFocused) Color.Black else Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Playback Error Overlay
        if (errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.88f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF141414),
                    border = BorderStroke(1.dp, PlayerPillBorder),
                    modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth(0.88f).padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = NetflixRed, modifier = Modifier.size(38.dp))
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Playback Error", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = errorMessage,
                            color = Color.LightGray,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (onBackClick != null) {
                                var isBackErrFocused by remember { mutableStateOf(false) }
                                Surface(
                                    onClick = onBackClick,
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isBackErrFocused) Color.White else Color(0xFF262626),
                                    border = BorderStroke(1.5.dp, if (isBackErrFocused) NetflixRed else PlayerPillBorder),
                                    modifier = Modifier.onFocusChanged { isBackErrFocused = it.isFocused }
                                ) {
                                    Text(
                                        "Go Back",
                                        color = if (isBackErrFocused) Color.Black else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                                    )
                                }
                            }

                            var isRetryFocused by remember { mutableStateOf(false) }
                            Surface(
                                onClick = onRetry,
                                shape = RoundedCornerShape(8.dp),
                                color = if (isRetryFocused) Color.White else NetflixRed,
                                border = BorderStroke(2.dp, if (isRetryFocused) NetflixRed else Color.Transparent),
                                modifier = Modifier
                                    .focusRequester(retryButtonFocus)
                                    .onFocusChanged { isRetryFocused = it.isFocused }
                            ) {
                                Text(
                                    "Retry",
                                    color = if (isRetryFocused) Color.Black else Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetflixBottomAction(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onFocus: () -> Unit = {},
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isFocused) NetflixRed else PlayerPillBg,
        border = BorderStroke(if (isFocused) 2.dp else 1.dp, if (isFocused) Color.White else PlayerPillBorder),
        modifier = modifier.onFocusChanged {
            isFocused = it.isFocused
            if (it.isFocused) onFocus()
        }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "00:00"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%02d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
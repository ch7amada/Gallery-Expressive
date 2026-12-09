package org.fossify.gallery.immich.ui

import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.bumptech.glide.Glide
import com.bumptech.glide.Priority
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.bumptech.glide.signature.ObjectKey
import kotlinx.coroutines.delay
import org.fossify.commons.extensions.areSystemAnimationsEnabled
import org.fossify.gallery.R
import org.fossify.gallery.extensions.getFormattedDuration
import org.fossify.gallery.immich.ImmichAsset
import org.fossify.gallery.immich.ImmichImageRequest
import org.fossify.gallery.immich.ImmichImageSize
import org.fossify.gallery.immich.ImmichRepository
import kotlin.math.abs
import kotlin.math.roundToInt

private const val DEFAULT_VIDEO_ASPECT_RATIO = 16f / 9f
private const val MIN_ASPECT_RATIO = 0.2f
private const val MAX_ASPECT_RATIO = 5f
private const val POSITION_POLL_INTERVAL_MS = 250L
private const val MILLIS_PER_SECOND = 1000L
private const val VERTICAL_DISMISS_RATIO = 1.25f
private const val DISMISS_THRESHOLD_DP = 120f
private const val POSTER_MAX_SIDE_PX = 1920

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ImmichVideoPage(
    asset: ImmichAsset,
    repository: ImmichRepository,
    isCurrentPage: Boolean,
    chromeVisible: Boolean,
    onToggleChrome: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val animationsEnabled = remember(context) { context.areSystemAnimationsEnabled }
    val dismissThresholdPx = remember(density) { with(density) { DISMISS_THRESHOLD_DP.dp.toPx() } }

    val initialAspectRatio = remember(asset.id) {
        val width = asset.exifInfo?.exifImageWidth ?: 0
        val height = asset.exifInfo?.exifImageHeight ?: 0
        if (width > 0 && height > 0) {
            (width.toFloat() / height.toFloat()).coerceIn(MIN_ASPECT_RATIO, MAX_ASPECT_RATIO)
        } else {
            DEFAULT_VIDEO_ASPECT_RATIO
        }
    }

    var player by remember(asset.id) { mutableStateOf<ExoPlayer?>(null) }
    var textureViewRef by remember(asset.id) { mutableStateOf<TextureView?>(null) }
    var retryToken by remember(asset.id) { mutableIntStateOf(0) }
    var videoAspectRatio by remember(asset.id) { mutableFloatStateOf(initialAspectRatio) }
    var isPlaying by remember(asset.id) { mutableStateOf(false) }
    var isBuffering by remember(asset.id) { mutableStateOf(false) }
    var playbackEnded by remember(asset.id) { mutableStateOf(false) }
    var hasRenderedFirstFrame by remember(asset.id) { mutableStateOf(false) }
    var isMuted by remember(asset.id) { mutableStateOf(false) }
    var positionMs by remember(asset.id) { mutableLongStateOf(0L) }
    var durationMs by remember(asset.id) { mutableLongStateOf(asset.durationSeconds * MILLIS_PER_SECOND) }
    var isScrubbing by remember(asset.id) { mutableStateOf(false) }
    var scrubFraction by remember(asset.id) { mutableFloatStateOf(0f) }
    var playbackError by remember(asset.id) { mutableStateOf<String?>(null) }
    var dismissOffsetY by remember(asset.id) { mutableFloatStateOf(0f) }

    val posterDrawable = rememberVideoPosterDrawable(asset)

    DisposableEffect(asset.id, isCurrentPage, retryToken) {
        if (!isCurrentPage) {
            isPlaying = false
            isBuffering = false
            hasRenderedFirstFrame = false
            playbackEnded = false
            playbackError = null
            positionMs = 0L
            return@DisposableEffect onDispose {}
        }

        val videoUrl = repository.videoPlaybackUrl(asset.id)
        if (videoUrl == null) {
            playbackError = context.getString(R.string.immich_load_error_title)
            isBuffering = false
            return@DisposableEffect onDispose {}
        }

        playbackError = null
        playbackEnded = false
        hasRenderedFirstFrame = false
        isBuffering = true

        val exoPlayer = ExoPlayer.Builder(context.applicationContext).build()
        val dataSourceFactory = OkHttpDataSource.Factory(repository.authenticatedHttpClient)
        val mediaSource = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(videoUrl))

        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                playbackEnded = playbackState == Player.STATE_ENDED
                if (playbackState == Player.STATE_READY) {
                    val reportedDuration = exoPlayer.duration
                    if (reportedDuration > 0L) {
                        durationMs = reportedDuration
                    }
                    hasRenderedFirstFrame = true
                }
            }

            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val ratio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
                    if (ratio.isFinite() && ratio > 0f) {
                        videoAspectRatio = ratio.coerceIn(MIN_ASPECT_RATIO, MAX_ASPECT_RATIO)
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                isPlaying = false
                playbackError = error.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.immich_load_error_title)
            }
        }

        exoPlayer.addListener(listener)
        exoPlayer.volume = if (isMuted) 0f else 1f
        textureViewRef?.let { exoPlayer.setVideoTextureView(it) }
        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.playWhenReady = true
        exoPlayer.prepare()
        player = exoPlayer

        onDispose {
            exoPlayer.removeListener(listener)
            textureViewRef?.let { exoPlayer.clearVideoTextureView(it) }
            exoPlayer.release()
            if (player === exoPlayer) {
                player = null
            }
            isPlaying = false
            isBuffering = false
            hasRenderedFirstFrame = false
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        player?.pause()
    }

    LaunchedEffect(player, isPlaying, isScrubbing) {
        val activePlayer = player ?: return@LaunchedEffect
        while (true) {
            if (!isScrubbing) {
                positionMs = activePlayer.currentPosition.coerceAtLeast(0L)
                val reported = activePlayer.duration
                if (reported > 0L) {
                    durationMs = reported
                }
            }
            if (!isPlaying) break
            delay(POSITION_POLL_INTERVAL_MS)
        }
    }

    val togglePlayPause = {
        val activePlayer = player
        if (activePlayer != null) {
            if (activePlayer.isPlaying) {
                activePlayer.pause()
            } else {
                if (playbackEnded || activePlayer.playbackState == Player.STATE_ENDED) {
                    activePlayer.seekTo(0L)
                    positionMs = 0L
                }
                activePlayer.play()
            }
        }
    }

    val toggleMute = {
        val nextMuted = !isMuted
        isMuted = nextMuted
        player?.volume = if (nextMuted) 0f else 1f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(asset.id) {
                detectTapGestures(onTap = { onToggleChrome() })
            }
            .pointerInput(asset.id, dismissThresholdPx) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var dragX = 0f
                    var dragY = 0f
                    var dismissing = false

                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.count { it.pressed }
                        if (pressed != 1) {
                            dismissing = false
                            dismissOffsetY = 0f
                            continue
                        }
                        val pan = event.calculatePan()
                        dragX += pan.x
                        dragY += pan.y
                        if (!dismissing && dragY > touchSlop && abs(dragY) > abs(dragX) * VERTICAL_DISMISS_RATIO) {
                            dismissing = true
                        }
                        if (dismissing) {
                            dismissOffsetY = (dismissOffsetY + pan.y).coerceAtLeast(0f)
                            event.changes.forEach { change ->
                                if (change.positionChange() != androidx.compose.ui.geometry.Offset.Zero) {
                                    change.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (dismissing && dismissOffsetY >= dismissThresholdPx) {
                        onDismiss()
                    }
                    dismissOffsetY = 0f
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (isCurrentPage && playbackError == null) {
            AndroidView(
                factory = { ctx ->
                    TextureView(ctx).also { view ->
                        textureViewRef = view
                        player?.setVideoTextureView(view)
                    }
                },
                update = { view ->
                    textureViewRef = view
                    player?.setVideoTextureView(view)
                },
                onRelease = { view ->
                    player?.clearVideoTextureView(view)
                    if (textureViewRef === view) {
                        textureViewRef = null
                    }
                },
                modifier = Modifier
                    .aspectRatio(videoAspectRatio)
                    .graphicsLayer { translationY = dismissOffsetY },
            )
        }

        if (!hasRenderedFirstFrame || !isCurrentPage || playbackError != null) {
            VideoPosterCanvas(
                drawable = posterDrawable,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = dismissOffsetY },
            )
        }

        when {
            playbackError != null -> {
                VideoPlaybackErrorPill(
                    message = playbackError.orEmpty(),
                    onRetry = { retryToken++ },
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }

            isBuffering && isCurrentPage -> {
                ContainedLoadingIndicator()
            }

            isCurrentPage && (!isPlaying || chromeVisible) -> {
                FilledTonalIconButton(
                    onClick = togglePlayPause,
                    modifier = Modifier.size(64.dp),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlaying) R.string.immich_video_pause else R.string.immich_video_play,
                        ),
                        modifier = Modifier.size(34.dp),
                    )
                }
            }
        }

        val motion = MaterialTheme.motionScheme
        val enterTransition = if (animationsEnabled) {
            fadeIn(motion.fastEffectsSpec()) + slideInVertically(motion.fastSpatialSpec()) { it / 2 }
        } else {
            fadeIn()
        }
        val exitTransition = if (animationsEnabled) {
            fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.fastSpatialSpec()) { it / 2 }
        } else {
            fadeOut()
        }

        AnimatedVisibility(
            visible = chromeVisible && isCurrentPage && playbackError == null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 86.dp),
            enter = enterTransition,
            exit = exitTransition,
        ) {
            val effectiveDuration = durationMs.coerceAtLeast(0L)
            val displayedPosition = if (isScrubbing && effectiveDuration > 0L) {
                (scrubFraction * effectiveDuration).toLong()
            } else {
                positionMs.coerceIn(0L, effectiveDuration.coerceAtLeast(positionMs))
            }
            val sliderValue = when {
                isScrubbing -> scrubFraction
                effectiveDuration > 0L -> (positionMs.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
                else -> 0f
            }

            VideoTransportBar(
                isPlaying = isPlaying,
                isMuted = isMuted,
                positionMs = displayedPosition,
                durationMs = effectiveDuration,
                sliderValue = sliderValue,
                onTogglePlayPause = togglePlayPause,
                onToggleMute = toggleMute,
                onScrubChange = { fraction ->
                    isScrubbing = true
                    scrubFraction = fraction.coerceIn(0f, 1f)
                },
                onScrubFinished = {
                    val targetMs = (scrubFraction * effectiveDuration).toLong().coerceAtLeast(0L)
                    positionMs = targetMs
                    player?.seekTo(targetMs)
                    isScrubbing = false
                },
            )
        }
    }
}

@Composable
private fun VideoTransportBar(
    isPlaying: Boolean,
    isMuted: Boolean,
    positionMs: Long,
    durationMs: Long,
    sliderValue: Float,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 560.dp),
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainerHigh.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.28f)),
        tonalElevation = 6.dp,
        shadowElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onTogglePlayPause) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.immich_video_pause else R.string.immich_video_play,
                    ),
                    tint = colors.onSurface,
                )
            }
            Text(
                text = positionMs.getFormattedDuration(),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            Slider(
                value = sliderValue,
                onValueChange = onScrubChange,
                onValueChangeFinished = onScrubFinished,
                enabled = durationMs > 0L,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
            )
            Text(
                text = durationMs.getFormattedDuration(),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
            IconButton(onClick = onToggleMute) {
                Icon(
                    imageVector = if (isMuted) {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = stringResource(
                        if (isMuted) R.string.immich_video_unmute else R.string.immich_video_mute,
                    ),
                    tint = colors.onSurface,
                )
            }
        }
    }
}

@Composable
private fun VideoPlaybackErrorPill(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = colors.errorContainer,
        contentColor = colors.onErrorContainer,
        tonalElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(8.dp))
            TextButton(
                onClick = onRetry,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onErrorContainer),
            ) {
                Text(stringResource(R.string.immich_retry))
            }
        }
    }
}

@Composable
private fun VideoPosterCanvas(
    drawable: Drawable?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.drawBehind {
            val current = drawable ?: return@drawBehind
            val bitmap = (current as? BitmapDrawable)?.bitmap
            if (bitmap != null && bitmap.isRecycled) return@drawBehind
            drawIntoCanvas { canvas ->
                drawFittedDrawable(
                    canvas = canvas.nativeCanvas,
                    drawable = current,
                    canvasWidth = size.width,
                    canvasHeight = size.height,
                )
            }
        },
    )
}

@Composable
private fun rememberVideoPosterDrawable(asset: ImmichAsset): Drawable? {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val requestManager = remember(appContext) { Glide.with(appContext) }
    var drawable by remember(asset.id) { mutableStateOf<Drawable?>(null) }

    DisposableEffect(asset.id, asset.cacheSignature) {
        var active = true
        var activeTarget: CustomTarget<Drawable>? = null
        var hasPreview = false

        val thumbRequest = ImmichImageRequest(asset.id, ImmichImageSize.THUMBNAIL, asset.cacheSignature)
        val previewRequest = ImmichImageRequest(asset.id, ImmichImageSize.PREVIEW, asset.cacheSignature)

        val thumbTarget = object : CustomTarget<Drawable>() {
            override fun onResourceReady(resource: Drawable, transition: Transition<in Drawable>?) {
                if (!active || hasPreview) return
                activeTarget = this
                drawable = resource
            }

            override fun onLoadCleared(placeholder: Drawable?) {
                if (activeTarget === this) {
                    drawable = null
                    activeTarget = null
                }
            }
        }

        val previewTarget = object : CustomTarget<Drawable>(POSTER_MAX_SIDE_PX, POSTER_MAX_SIDE_PX) {
            override fun onResourceReady(resource: Drawable, transition: Transition<in Drawable>?) {
                if (!active) return
                hasPreview = true
                activeTarget = this
                drawable = resource
            }

            override fun onLoadCleared(placeholder: Drawable?) {
                if (activeTarget === this) {
                    drawable = null
                    activeTarget = null
                }
            }
        }

        val baseOptions = RequestOptions()
            .diskCacheStrategy(DiskCacheStrategy.DATA)
            .format(DecodeFormat.PREFER_ARGB_8888)
            .dontAnimate()

        requestManager
            .load(thumbRequest)
            .apply(baseOptions.clone().signature(ObjectKey("${asset.cacheSignature}:thumb")).priority(Priority.HIGH))
            .into(thumbTarget)

        requestManager
            .load(previewRequest)
            .apply(
                baseOptions.clone()
                    .signature(ObjectKey("${asset.cacheSignature}:preview"))
                    .override(POSTER_MAX_SIDE_PX, POSTER_MAX_SIDE_PX)
                    .optionalCenterInside()
                    .priority(Priority.IMMEDIATE),
            )
            .into(previewTarget)

        onDispose {
            active = false
            activeTarget = null
            drawable = null
            requestManager.clear(thumbTarget)
            requestManager.clear(previewTarget)
        }
    }

    return drawable
}

internal fun drawFittedDrawable(
    canvas: android.graphics.Canvas,
    drawable: Drawable,
    canvasWidth: Float,
    canvasHeight: Float,
) {
    if (canvasWidth <= 0f || canvasHeight <= 0f) return
    val intrinsicWidth = drawable.intrinsicWidth
    val intrinsicHeight = drawable.intrinsicHeight
    if (intrinsicWidth <= 0 || intrinsicHeight <= 0) {
        drawable.setBounds(0, 0, canvasWidth.roundToInt(), canvasHeight.roundToInt())
        drawable.draw(canvas)
        return
    }
    val scale = minOf(canvasWidth / intrinsicWidth, canvasHeight / intrinsicHeight)
    val drawWidth = intrinsicWidth * scale
    val drawHeight = intrinsicHeight * scale
    val left = ((canvasWidth - drawWidth) / 2f).roundToInt()
    val top = ((canvasHeight - drawHeight) / 2f).roundToInt()
    drawable.setBounds(
        left,
        top,
        left + drawWidth.roundToInt(),
        top + drawHeight.roundToInt(),
    )
    drawable.draw(canvas)
}

@file:Suppress("TooManyFunctions")

package org.fossify.gallery.immich.ui

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.bumptech.glide.Glide
import com.bumptech.glide.Priority
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.bumptech.glide.signature.ObjectKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fossify.commons.extensions.areSystemAnimationsEnabled
import org.fossify.commons.extensions.getMimeType
import org.fossify.commons.extensions.toast
import org.fossify.gallery.BuildConfig
import org.fossify.gallery.R
import org.fossify.gallery.immich.ImmichAsset
import org.fossify.gallery.immich.ImmichConnectionState
import org.fossify.gallery.immich.ImmichFeedState
import org.fossify.gallery.immich.ImmichImageRequest
import org.fossify.gallery.immich.ImmichImageSize
import org.fossify.gallery.immich.ImmichRepository
import org.fossify.gallery.ui.theme.GalleryExpressiveTheme
import java.io.File
import java.io.IOException
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val PREFETCH_REMAINING_PAGES = 5
private const val MIN_ZOOM_SCALE = 1f
private const val MAX_ZOOM_SCALE = 6f
private const val DOUBLE_TAP_ZOOM_SCALE = 2.5f
private const val ZOOM_LOCK_THRESHOLD = 1.01f
private const val AUTO_ORIGINAL_SCALE_THRESHOLD = 2.2f
private const val VERTICAL_DISMISS_RATIO = 1.25f
private const val DISMISS_THRESHOLD_DP = 120f
private const val DISMISS_SCALE_RANGE_DP = 420f
private const val MAX_DISMISS_SCALE_REDUCTION = 0.18f
private const val PREVIEW_MAX_SIDE_PX = 2048
private const val ORIGINAL_MAX_SIDE_PX = 4096
private const val IMMICH_ALBUM_FOLDER = "Immich"
private const val IMMICH_SHARE_DIR = "immich_share"
private const val IMMICH_DOWNLOAD_DIR = "immich_download"
private const val MAX_SAFE_FILENAME_LENGTH = 120
private const val DEFAULT_IMAGE_MIME = "image/jpeg"
private const val DEFAULT_VIDEO_MIME = "video/mp4"
private const val DEFAULT_IMAGE_EXT = "jpg"
private const val DEFAULT_VIDEO_EXT = "mp4"
private const val SHARE_CACHE_MAX_AGE_MS = 24L * 60L * 60L * 1000L

class ImmichViewerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        val initialAssetId = intent.getStringExtra(EXTRA_ASSET_ID).orEmpty()
        val repository = ImmichRepository.getInstance(applicationContext)

        setContent {
            GalleryExpressiveTheme {
                ImmichViewerScreen(
                    repository = repository,
                    initialAssetId = initialAssetId,
                    onSystemBarsChanged = ::applyViewerSystemBars,
                    onClose = ::finish,
                )
            }
        }
    }

    private fun applyViewerSystemBars(chromeVisible: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (chromeVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    companion object {
        const val EXTRA_ASSET_ID = "immich_asset_id"

        fun createIntent(context: Context, assetId: String): Intent =
            Intent(context, ImmichViewerActivity::class.java).putExtra(EXTRA_ASSET_ID, assetId)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImmichViewerScreen(
    repository: ImmichRepository,
    initialAssetId: String,
    onSystemBarsChanged: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val feedState by repository.feedState.collectAsState()
    val connectionState by repository.connectionState.collectAsState()
    var chromeVisible by remember { mutableStateOf(true) }

    SideEffect {
        onSystemBarsChanged(chromeVisible)
    }

    LaunchedEffect(connectionState) {
        if (connectionState is ImmichConnectionState.Disconnected) {
            onClose()
        }
    }

    LaunchedEffect(feedState.items.isEmpty(), connectionState) {
        if (feedState.items.isEmpty() && connectionState is ImmichConnectionState.Connected) {
            repository.ensureLoaded()
        }
    }

    val scope = rememberCoroutineScope()

    if (feedState.items.isEmpty()) {
        ImmichViewerLoadingFallback(
            feedState = feedState,
            onRetry = { scope.launch { repository.refresh() } },
            onClose = onClose,
        )
        return
    }

    ImmichViewerPagerContent(
        repository = repository,
        feedState = feedState,
        initialAssetId = initialAssetId,
        chromeVisible = chromeVisible,
        onToggleChrome = { chromeVisible = !chromeVisible },
        onClose = onClose,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImmichViewerLoadingFallback(
    feedState: ImmichFeedState,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(8.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(org.fossify.commons.R.string.back),
                tint = Color.White,
            )
        }
        Box(modifier = Modifier.align(Alignment.Center)) {
            if (feedState.errorMessage != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = feedState.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(8.dp))
                        TextButton(
                            onClick = onRetry,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                        ) {
                            Text(stringResource(R.string.immich_retry))
                        }
                    }
                }
            } else {
                ContainedLoadingIndicator()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImmichViewerPagerContent(
    repository: ImmichRepository,
    feedState: ImmichFeedState,
    initialAssetId: String,
    chromeVisible: Boolean,
    onToggleChrome: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val items = feedState.items
    val initialPage = remember(initialAssetId) {
        items.indexOfFirst { it.id == initialAssetId }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = initialPage.coerceIn(0, (items.size - 1).coerceAtLeast(0)),
        pageCount = { items.size },
    )

    var isCurrentPageZoomed by remember { mutableStateOf(false) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var savingAssetId by remember { mutableStateOf<String?>(null) }
    var sharingAssetId by remember { mutableStateOf<String?>(null) }
    var originalRequestedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var originalLoadingIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var originalLoadedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(pagerState.currentPage) {
        isCurrentPageZoomed = false
    }

    LaunchedEffect(pagerState.currentPage, items.size, feedState.hasMore, feedState.isLoadingMore) {
        val nearEnd = items.isNotEmpty() && pagerState.currentPage >= items.size - PREFETCH_REMAINING_PAGES
        if (nearEnd && feedState.hasMore && !feedState.isLoadingMore) {
            repository.loadNextPage()
        }
    }

    val safeCurrentIndex = pagerState.currentPage.coerceIn(0, items.lastIndex)
    val currentAsset = items[safeCurrentIndex]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            userScrollEnabled = !isCurrentPageZoomed,
            key = { index -> items[index].id },
        ) { page ->
            val asset = items[page]
            val isCurrentPage = page == pagerState.currentPage
            if (asset.isVideo) {
                ImmichVideoPage(
                    asset = asset,
                    repository = repository,
                    isCurrentPage = isCurrentPage,
                    chromeVisible = chromeVisible,
                    onToggleChrome = onToggleChrome,
                    onDismiss = onClose,
                )
            } else {
                ImmichPhotoPage(
                    asset = asset,
                    isCurrentPage = isCurrentPage,
                    shouldLoadOriginal = asset.id in originalRequestedIds,
                    onToggleChrome = onToggleChrome,
                    onDismiss = onClose,
                    onZoomChanged = { zoomed ->
                        if (isCurrentPage) {
                            isCurrentPageZoomed = zoomed
                        }
                    },
                    onRequestOriginal = {
                        if (asset.id !in originalRequestedIds) {
                            originalRequestedIds = originalRequestedIds + asset.id
                        }
                    },
                    onOriginalLoadingChanged = { loading ->
                        originalLoadingIds = if (loading) {
                            originalLoadingIds + asset.id
                        } else {
                            originalLoadingIds - asset.id
                        }
                    },
                    onOriginalLoaded = {
                        originalLoadedIds = originalLoadedIds + asset.id
                    },
                )
            }
        }

        ImmichViewerTopBar(
            asset = currentAsset,
            visible = chromeVisible,
            isLoadingOriginal = currentAsset.id in originalLoadingIds,
            isOriginalLoaded = currentAsset.id in originalLoadedIds,
            onBack = onClose,
            onLoadOriginal = {
                if (currentAsset.isImage && currentAsset.id !in originalLoadedIds) {
                    originalRequestedIds = originalRequestedIds + currentAsset.id
                }
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        ImmichViewerBottomToolbar(
            visible = chromeVisible,
            isSaving = savingAssetId == currentAsset.id,
            isSharing = sharingAssetId == currentAsset.id,
            onSave = {
                if (savingAssetId != null) return@ImmichViewerBottomToolbar
                val targetAsset = currentAsset
                savingAssetId = targetAsset.id
                scope.launch {
                    val result = saveImmichAssetToDevice(context.applicationContext, repository, targetAsset)
                    savingAssetId = null
                    result.fold(
                        onSuccess = { context.toast(R.string.immich_saved_to_device) },
                        onFailure = { error ->
                            context.toast(
                                error.message?.takeIf { it.isNotBlank() }
                                    ?: context.getString(org.fossify.commons.R.string.unknown_error_occurred),
                            )
                        },
                    )
                }
            },
            onShare = {
                if (sharingAssetId != null) return@ImmichViewerBottomToolbar
                val targetAsset = currentAsset
                sharingAssetId = targetAsset.id
                scope.launch {
                    val result = prepareImmichAssetForShare(context.applicationContext, repository, targetAsset)
                    sharingAssetId = null
                    result.fold(
                        onSuccess = { prepared ->
                            launchShareIntent(context, prepared)
                        },
                        onFailure = { error ->
                            context.toast(
                                error.message?.takeIf { it.isNotBlank() }
                                    ?: context.getString(org.fossify.commons.R.string.unknown_error_occurred),
                            )
                        },
                    )
                }
            },
            onShowDetails = { showDetailsSheet = true },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp),
        )

        if (showDetailsSheet) {
            ImmichDetailsSheet(
                asset = currentAsset,
                onDismiss = { showDetailsSheet = false },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImmichViewerTopBar(
    asset: ImmichAsset,
    visible: Boolean,
    isLoadingOriginal: Boolean,
    isOriginalLoaded: Boolean,
    onBack: () -> Unit,
    onLoadOriginal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val animationsEnabled = remember(context) { context.areSystemAnimationsEnabled }
    val motion = MaterialTheme.motionScheme
    val locale = Locale.getDefault()
    val dateSubtitle = remember(asset.displayTimestampMillis, locale) {
        if (asset.displayTimestampMillis > 0L) {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
                .format(Date(asset.displayTimestampMillis))
        } else {
            null
        }
    }

    val enterTransition = if (animationsEnabled) {
        fadeIn(motion.fastEffectsSpec()) + slideInVertically(motion.fastSpatialSpec()) { -it / 2 }
    } else {
        fadeIn()
    }
    val exitTransition = if (animationsEnabled) {
        fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.fastSpatialSpec()) { -it / 2 }
    } else {
        fadeOut()
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enterTransition,
        exit = exitTransition,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.72f),
                            Color.Black.copy(alpha = 0.36f),
                            Color.Transparent,
                        ),
                    ),
                )
                .statusBarsPadding()
                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(org.fossify.commons.R.string.back),
                    tint = Color.White,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = asset.originalFileName.ifBlank { stringResource(R.string.immich) },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!dateSubtitle.isNullOrBlank()) {
                    Text(
                        text = dateSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (asset.isImage) {
                IconButton(
                    onClick = onLoadOriginal,
                    enabled = !isLoadingOriginal && !isOriginalLoaded,
                ) {
                    if (isLoadingOriginal) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.HighQuality,
                            contentDescription = stringResource(
                                if (isOriginalLoaded) {
                                    R.string.immich_original_loaded
                                } else {
                                    R.string.immich_load_original
                                },
                            ),
                            tint = if (isOriginalLoaded) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.White
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImmichViewerBottomToolbar(
    visible: Boolean,
    isSaving: Boolean,
    isSharing: Boolean,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onShowDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val animationsEnabled = remember(context) { context.areSystemAnimationsEnabled }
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
        visible = visible,
        modifier = modifier,
        enter = enterTransition,
        exit = exitTransition,
    ) {
        HorizontalFloatingToolbar(
            expanded = true,
            colors = FloatingToolbarDefaults.standardFloatingToolbarColors(),
        ) {
            val savingLabel = stringResource(R.string.immich_saving)
            val sharingLabel = stringResource(R.string.immich_preparing_share)
            IconButton(
                onClick = onSave,
                enabled = !isSaving,
                modifier = if (isSaving) Modifier.semantics { contentDescription = savingLabel } else Modifier,
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = stringResource(R.string.immich_save_to_device),
                    )
                }
            }
            IconButton(
                onClick = onShare,
                enabled = !isSharing,
                modifier = if (isSharing) Modifier.semantics { contentDescription = sharingLabel } else Modifier,
            ) {
                if (isSharing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(org.fossify.commons.R.string.share),
                    )
                }
            }
            IconButton(onClick = onShowDetails) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = stringResource(R.string.immich_details_title),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ImmichPhotoPage(
    asset: ImmichAsset,
    isCurrentPage: Boolean,
    shouldLoadOriginal: Boolean,
    onToggleChrome: () -> Unit,
    onDismiss: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onRequestOriginal: () -> Unit,
    onOriginalLoadingChanged: (Boolean) -> Unit,
    onOriginalLoaded: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val animationsEnabled = remember(context) { context.areSystemAnimationsEnabled }
    val motion = MaterialTheme.motionScheme
    val dismissThresholdPx = remember(density) { with(density) { DISMISS_THRESHOLD_DP.dp.toPx() } }
    val dismissScaleRangePx = remember(density) { with(density) { DISMISS_SCALE_RANGE_DP.dp.toPx() } }

    var retryToken by remember(asset.id) { mutableIntStateOf(0) }
    val imageState = rememberProgressiveImmichDrawable(
        asset = asset,
        shouldLoadOriginal = shouldLoadOriginal,
        retryToken = retryToken,
        onOriginalLoadingChanged = onOriginalLoadingChanged,
        onOriginalLoaded = onOriginalLoaded,
    )

    var viewportSize by remember(asset.id) { mutableStateOf(IntSize.Zero) }
    var scale by remember(asset.id) { mutableFloatStateOf(MIN_ZOOM_SCALE) }
    var offset by remember(asset.id) { mutableStateOf(Offset.Zero) }
    var dismissOffsetY by remember(asset.id) { mutableFloatStateOf(0f) }
    var activeAnimationJob by remember(asset.id) { mutableStateOf<Job?>(null) }

    val latestDrawable by rememberUpdatedState(imageState.drawable)
    val latestViewport by rememberUpdatedState(viewportSize)
    val latestOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val latestOnRequestOriginal by rememberUpdatedState(onRequestOriginal)
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(isCurrentPage) {
        if (!isCurrentPage) {
            activeAnimationJob?.cancel()
            scale = MIN_ZOOM_SCALE
            offset = Offset.Zero
            dismissOffsetY = 0f
        }
    }

    val isZoomed = scale > ZOOM_LOCK_THRESHOLD
    val shouldAutoLoadOriginal = scale > AUTO_ORIGINAL_SCALE_THRESHOLD

    LaunchedEffect(isZoomed, isCurrentPage) {
        if (isCurrentPage) {
            latestOnZoomChanged(isZoomed)
        }
    }

    LaunchedEffect(shouldAutoLoadOriginal, isCurrentPage) {
        if (isCurrentPage && shouldAutoLoadOriginal) {
            latestOnRequestOriginal()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { viewportSize = it }
            .pointerInput(asset.id, animationsEnabled) {
                detectTapGestures(
                    onTap = { onToggleChrome() },
                    onDoubleTap = { tapOffset ->
                        activeAnimationJob?.cancel()
                        val startScale = scale
                        val startOffset = offset
                        val currentlyZoomed = startScale > ZOOM_LOCK_THRESHOLD
                        val targetScale = if (currentlyZoomed) MIN_ZOOM_SCALE else DOUBLE_TAP_ZOOM_SCALE
                        val targetOffset = if (currentlyZoomed) {
                            Offset.Zero
                        } else {
                            val center = Offset(latestViewport.width / 2f, latestViewport.height / 2f)
                            val rawOffset = (center - tapOffset) * (targetScale - MIN_ZOOM_SCALE)
                            clampImageOffset(rawOffset, targetScale, latestViewport, latestDrawable)
                        }
                        if (animationsEnabled) {
                            activeAnimationJob = scope.launch {
                                animate(
                                    initialValue = 0f,
                                    targetValue = 1f,
                                    animationSpec = motion.fastSpatialSpec(),
                                ) { fraction, _ ->
                                    scale = startScale + (targetScale - startScale) * fraction
                                    offset = Offset(
                                        x = startOffset.x + (targetOffset.x - startOffset.x) * fraction,
                                        y = startOffset.y + (targetOffset.y - startOffset.y) * fraction,
                                    )
                                }
                            }
                        } else {
                            scale = targetScale
                            offset = targetOffset
                        }
                    },
                )
            }
            .pointerInput(asset.id, dismissThresholdPx, animationsEnabled) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    activeAnimationJob?.cancel()
                    var dragX = 0f
                    var dragY = 0f
                    var isDismissing = false
                    var isTransforming = false

                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val currentScale = scale

                        if (pressedCount >= 2 || currentScale > ZOOM_LOCK_THRESHOLD || isTransforming) {
                            isDismissing = false
                            dismissOffsetY = 0f
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (pressedCount >= 2 || panChange != Offset.Zero) {
                                isTransforming = true
                                val nextScale = (currentScale * zoomChange).coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
                                val center = Offset(latestViewport.width / 2f, latestViewport.height / 2f)
                                val scaleRatio = if (currentScale > 0f) nextScale / currentScale else 1f
                                val focalShift = if (centroid != Offset.Unspecified) {
                                    (centroid - center) * (1f - scaleRatio)
                                } else {
                                    Offset.Zero
                                }
                                val rawOffset = if (nextScale <= ZOOM_LOCK_THRESHOLD) {
                                    Offset.Zero
                                } else {
                                    offset * scaleRatio + panChange + focalShift
                                }
                                scale = nextScale
                                offset = clampImageOffset(rawOffset, nextScale, latestViewport, latestDrawable)
                                event.changes.forEach { change ->
                                    if (change.positionChange() != Offset.Zero || pressedCount >= 2) {
                                        change.consume()
                                    }
                                }
                            }
                        } else if (pressedCount == 1) {
                            val pan = event.calculatePan()
                            dragX += pan.x
                            dragY += pan.y
                            val verticalDismissTriggered = dragY > touchSlop &&
                                abs(dragY) > abs(dragX) * VERTICAL_DISMISS_RATIO
                            if (!isDismissing && verticalDismissTriggered) {
                                isDismissing = true
                            }
                            if (isDismissing) {
                                dismissOffsetY = (dismissOffsetY + pan.y).coerceAtLeast(0f)
                                event.changes.forEach { change ->
                                    if (change.positionChange() != Offset.Zero) {
                                        change.consume()
                                    }
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (isDismissing) {
                        if (dismissOffsetY >= dismissThresholdPx) {
                            latestOnDismiss()
                        } else if (animationsEnabled) {
                            val startY = dismissOffsetY
                            activeAnimationJob = scope.launch {
                                animate(
                                    initialValue = startY,
                                    targetValue = 0f,
                                    animationSpec = motion.fastSpatialSpec(),
                                ) { value, _ ->
                                    dismissOffsetY = value
                                }
                            }
                        } else {
                            dismissOffsetY = 0f
                        }
                    } else if (scale <= ZOOM_LOCK_THRESHOLD && offset != Offset.Zero) {
                        scale = MIN_ZOOM_SCALE
                        offset = Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val dismissFraction = (dismissOffsetY / dismissScaleRangePx).coerceIn(0f, 1f)
        val effectiveScale = scale * (1f - dismissFraction * MAX_DISMISS_SCALE_REDUCTION)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = effectiveScale
                    scaleY = effectiveScale
                    translationX = offset.x
                    translationY = offset.y + dismissOffsetY
                }
                .drawBehind {
                    val current = imageState.drawable ?: return@drawBehind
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

        if (imageState.drawable == null && !imageState.loadFailed) {
            ContainedLoadingIndicator()
        } else if (imageState.drawable == null && imageState.loadFailed) {
            PhotoLoadErrorPill(onRetry = { retryToken++ })
        }
    }
}

@Composable
private fun PhotoLoadErrorPill(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.padding(horizontal = 24.dp),
        shape = CircleShape,
        color = colors.errorContainer,
        contentColor = colors.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.BrokenImage,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.immich_load_error_title),
                style = MaterialTheme.typography.bodyMedium,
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

private data class ProgressiveDrawableState(
    val drawable: Drawable?,
    val loadedQuality: ImmichImageSize?,
    val loadFailed: Boolean,
)

@Composable
private fun rememberProgressiveImmichDrawable(
    asset: ImmichAsset,
    shouldLoadOriginal: Boolean,
    retryToken: Int,
    onOriginalLoadingChanged: (Boolean) -> Unit,
    onOriginalLoaded: () -> Unit,
): ProgressiveDrawableState {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val requestManager = remember(appContext) { Glide.with(appContext) }

    var drawable by remember(asset.id, retryToken) { mutableStateOf<Drawable?>(null) }
    var loadedQuality by remember(asset.id, retryToken) { mutableStateOf<ImmichImageSize?>(null) }
    var loadFailed by remember(asset.id, retryToken) { mutableStateOf(false) }

    val latestOnOriginalLoading by rememberUpdatedState(onOriginalLoadingChanged)
    val latestOnOriginalLoaded by rememberUpdatedState(onOriginalLoaded)

    val activeTargetRef = remember(asset.id, retryToken) { arrayOfNulls<CustomTarget<Drawable>>(1) }

    DisposableEffect(asset.id, asset.cacheSignature, retryToken) {
        var active = true
        loadFailed = false

        val thumbRequest = ImmichImageRequest(asset.id, ImmichImageSize.THUMBNAIL, asset.cacheSignature)
        val previewRequest = ImmichImageRequest(asset.id, ImmichImageSize.PREVIEW, asset.cacheSignature)

        val thumbTarget = object : CustomTarget<Drawable>() {
            override fun onResourceReady(resource: Drawable, transition: Transition<in Drawable>?) {
                if (!active || loadedQuality != null) return
                activeTargetRef[0] = this
                drawable = resource
                loadedQuality = ImmichImageSize.THUMBNAIL
                loadFailed = false
            }

            override fun onLoadCleared(placeholder: Drawable?) {
                if (activeTargetRef[0] === this) {
                    activeTargetRef[0] = null
                    drawable = null
                }
            }
        }

        val previewTarget = object : CustomTarget<Drawable>(PREVIEW_MAX_SIDE_PX, PREVIEW_MAX_SIDE_PX) {
            override fun onResourceReady(resource: Drawable, transition: Transition<in Drawable>?) {
                if (!active || loadedQuality == ImmichImageSize.ORIGINAL) return
                activeTargetRef[0] = this
                drawable = resource
                loadedQuality = ImmichImageSize.PREVIEW
                loadFailed = false
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                if (!active) return
                if (drawable == null) {
                    loadFailed = true
                }
            }

            override fun onLoadCleared(placeholder: Drawable?) {
                if (activeTargetRef[0] === this) {
                    activeTargetRef[0] = null
                    drawable = null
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
                    .override(PREVIEW_MAX_SIDE_PX, PREVIEW_MAX_SIDE_PX)
                    .optionalCenterInside()
                    .priority(Priority.IMMEDIATE),
            )
            .into(previewTarget)

        onDispose {
            active = false
            activeTargetRef[0] = null
            drawable = null
            loadedQuality = null
            requestManager.clear(thumbTarget)
            requestManager.clear(previewTarget)
        }
    }

    DisposableEffect(asset.id, asset.cacheSignature, shouldLoadOriginal, retryToken) {
        if (!shouldLoadOriginal || loadedQuality == ImmichImageSize.ORIGINAL) {
            return@DisposableEffect onDispose {}
        }

        var active = true
        latestOnOriginalLoading(true)

        val originalRequest = ImmichImageRequest(asset.id, ImmichImageSize.ORIGINAL, asset.cacheSignature)
        val originalTarget = object : CustomTarget<Drawable>(ORIGINAL_MAX_SIDE_PX, ORIGINAL_MAX_SIDE_PX) {
            override fun onResourceReady(resource: Drawable, transition: Transition<in Drawable>?) {
                if (!active) return
                activeTargetRef[0] = this
                drawable = resource
                loadedQuality = ImmichImageSize.ORIGINAL
                loadFailed = false
                latestOnOriginalLoading(false)
                latestOnOriginalLoaded()
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                if (!active) return
                latestOnOriginalLoading(false)
            }

            override fun onLoadCleared(placeholder: Drawable?) {
                if (activeTargetRef[0] === this) {
                    activeTargetRef[0] = null
                    drawable = null
                }
            }
        }

        val options = RequestOptions()
            .diskCacheStrategy(DiskCacheStrategy.DATA)
            .format(DecodeFormat.PREFER_ARGB_8888)
            .signature(ObjectKey("${asset.cacheSignature}:original"))
            .override(ORIGINAL_MAX_SIDE_PX, ORIGINAL_MAX_SIDE_PX)
            .optionalCenterInside()
            .priority(Priority.HIGH)
            .dontAnimate()

        requestManager
            .load(originalRequest)
            .apply(options)
            .into(originalTarget)

        onDispose {
            active = false
            latestOnOriginalLoading(false)
            if (activeTargetRef[0] === originalTarget) {
                activeTargetRef[0] = null
                drawable = null
            }
            requestManager.clear(originalTarget)
        }
    }

    return ProgressiveDrawableState(
        drawable = drawable,
        loadedQuality = loadedQuality,
        loadFailed = loadFailed,
    )
}

private fun clampImageOffset(
    offset: Offset,
    scale: Float,
    viewportSize: IntSize,
    drawable: Drawable?,
): Offset {
    if (viewportSize.width <= 0 || viewportSize.height <= 0 || scale <= ZOOM_LOCK_THRESHOLD) {
        return Offset.Zero
    }
    val viewportWidth = viewportSize.width.toFloat()
    val viewportHeight = viewportSize.height.toFloat()
    val intrinsicWidth = drawable?.intrinsicWidth ?: 0
    val intrinsicHeight = drawable?.intrinsicHeight ?: 0

    val fitWidth: Float
    val fitHeight: Float
    if (intrinsicWidth > 0 && intrinsicHeight > 0) {
        val fitScale = minOf(viewportWidth / intrinsicWidth, viewportHeight / intrinsicHeight)
        fitWidth = intrinsicWidth * fitScale
        fitHeight = intrinsicHeight * fitScale
    } else {
        fitWidth = viewportWidth
        fitHeight = viewportHeight
    }

    val maxX = ((fitWidth * scale - viewportWidth) / 2f).coerceAtLeast(0f)
    val maxY = ((fitHeight * scale - viewportHeight) / 2f).coerceAtLeast(0f)
    return Offset(
        x = offset.x.coerceIn(-maxX, maxX),
        y = offset.y.coerceIn(-maxY, maxY),
    )
}

private data class PreparedShareFile(
    val file: File,
    val displayName: String,
    val mimeType: String,
)

private suspend fun saveImmichAssetToDevice(
    appContext: Context,
    repository: ImmichRepository,
    asset: ImmichAsset,
): Result<Unit> = withContext(Dispatchers.IO) {
    val safeName = sanitizeImmichFileName(asset)
    val mimeType = resolveImmichMimeType(safeName, asset.isVideo)
    val tempDir = File(appContext.cacheDir, IMMICH_DOWNLOAD_DIR).apply { mkdirs() }
    val tempFile = File(tempDir, "${asset.id}_${System.currentTimeMillis()}_$safeName")

    try {
        val downloadResult = repository.downloadOriginalToFile(asset.id, tempFile)
        val downloaded = downloadResult.getOrElse { return@withContext Result.failure(it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveToMediaStoreApi29Plus(appContext, downloaded, safeName, mimeType, asset.isVideo)
        } else {
            saveToPublicDirectoryLegacy(appContext, downloaded, safeName, mimeType, asset.isVideo)
        }
        Result.success(Unit)
    } catch (exception: IOException) {
        Result.failure(exception)
    } catch (exception: SecurityException) {
        Result.failure(exception)
    } finally {
        tempFile.delete()
    }
}

private fun saveToMediaStoreApi29Plus(
    appContext: Context,
    sourceFile: File,
    displayName: String,
    mimeType: String,
    isVideo: Boolean,
) {
    val resolver = appContext.contentResolver
    val collection = if (isVideo) {
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    } else {
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    }
    val relativeDir = if (isVideo) {
        "${Environment.DIRECTORY_MOVIES}/$IMMICH_ALBUM_FOLDER"
    } else {
        "${Environment.DIRECTORY_PICTURES}/$IMMICH_ALBUM_FOLDER"
    }
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
        put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val itemUri = resolver.insert(collection, values)
        ?: throw IOException("Unable to create MediaStore entry for $displayName")

    try {
        val outputStream = resolver.openOutputStream(itemUri)
            ?: throw IOException("Unable to open MediaStore output stream")
        outputStream.use { out ->
            sourceFile.inputStream().use { input ->
                input.copyTo(out)
            }
        }
        val completedValues = ContentValues().apply {
            put(MediaStore.MediaColumns.IS_PENDING, 0)
        }
        resolver.update(itemUri, completedValues, null, null)
    } catch (exception: IOException) {
        resolver.delete(itemUri, null, null)
        throw exception
    }
}

@Suppress("DEPRECATION")
private fun saveToPublicDirectoryLegacy(
    appContext: Context,
    sourceFile: File,
    displayName: String,
    mimeType: String,
    isVideo: Boolean,
) {
    val parentType = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
    val targetDir = File(Environment.getExternalStoragePublicDirectory(parentType), IMMICH_ALBUM_FOLDER)
    if (!targetDir.exists() && !targetDir.mkdirs()) {
        throw IOException("Unable to create directory ${targetDir.absolutePath}")
    }
    val destFile = resolveUniqueFile(targetDir, displayName)
    sourceFile.copyTo(destFile, overwrite = false)
    MediaScannerConnection.scanFile(
        appContext,
        arrayOf(destFile.absolutePath),
        arrayOf(mimeType),
        null,
    )
}

private suspend fun prepareImmichAssetForShare(
    appContext: Context,
    repository: ImmichRepository,
    asset: ImmichAsset,
): Result<PreparedShareFile> = withContext(Dispatchers.IO) {
    val safeName = sanitizeImmichFileName(asset)
    val mimeType = resolveImmichMimeType(safeName, asset.isVideo)
    val shareDir = File(appContext.cacheDir, IMMICH_SHARE_DIR).apply { mkdirs() }
    pruneStaleShareFiles(shareDir)
    val targetFile = File(shareDir, safeName)

    repository.downloadOriginalToFile(asset.id, targetFile).map { downloaded ->
        PreparedShareFile(
            file = downloaded,
            displayName = safeName,
            mimeType = mimeType,
        )
    }
}

private fun launchShareIntent(context: Context, prepared: PreparedShareFile) {
    val authority = "${BuildConfig.APPLICATION_ID}.provider"
    val contentUri = FileProvider.getUriForFile(context, authority, prepared.file)
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = prepared.mimeType
        putExtra(Intent.EXTRA_STREAM, contentUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        clipData = ClipData.newRawUri(prepared.displayName, contentUri)
    }
    context.startActivity(
        Intent.createChooser(shareIntent, context.getString(org.fossify.commons.R.string.share)),
    )
}

private fun sanitizeImmichFileName(asset: ImmichAsset): String {
    val rawName = asset.originalFileName
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .replace(Regex("[\\p{Cntrl}:*?\"<>|]"), "_")
        .trim()
        .take(MAX_SAFE_FILENAME_LENGTH)
    if (rawName.isNotEmpty() && rawName != "." && rawName != "..") {
        return rawName
    }
    val fallbackExt = if (asset.isVideo) DEFAULT_VIDEO_EXT else DEFAULT_IMAGE_EXT
    val safeId = asset.id.replace(Regex("[^A-Za-z0-9_-]"), "_").ifEmpty { "asset" }
    return "immich_$safeId.$fallbackExt"
}

private fun resolveImmichMimeType(fileName: String, isVideo: Boolean): String {
    val inferred = fileName.getMimeType()
    return if (inferred.isNotBlank() && inferred != "*/*") {
        inferred
    } else if (isVideo) {
        DEFAULT_VIDEO_MIME
    } else {
        DEFAULT_IMAGE_MIME
    }
}

private fun resolveUniqueFile(directory: File, fileName: String): File {
    val initial = File(directory, fileName)
    if (!initial.exists()) return initial
    val dotIndex = fileName.lastIndexOf('.')
    val baseName = if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
    val extension = if (dotIndex > 0) fileName.substring(dotIndex) else ""
    var counter = 1
    var candidate = File(directory, "$baseName ($counter)$extension")
    while (candidate.exists()) {
        counter++
        candidate = File(directory, "$baseName ($counter)$extension")
    }
    return candidate
}

private fun pruneStaleShareFiles(shareDir: File) {
    val cutoff = System.currentTimeMillis() - SHARE_CACHE_MAX_AGE_MS
    shareDir.listFiles()?.forEach { file ->
        if (file.isFile && file.lastModified() < cutoff) {
            file.delete()
        }
    }
}

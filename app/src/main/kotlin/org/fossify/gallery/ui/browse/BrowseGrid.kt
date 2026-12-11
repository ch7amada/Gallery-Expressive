package org.fossify.gallery.ui.browse

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CropPortrait
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.fossify.commons.extensions.getFormattedDuration
import org.fossify.commons.extensions.getOTGPublicPath
import org.fossify.commons.extensions.hasOTGConnected
import org.fossify.commons.extensions.isGif
import org.fossify.commons.extensions.isPathOnOTG
import org.fossify.commons.extensions.isRawFast
import org.fossify.commons.extensions.isSvg
import org.fossify.commons.extensions.isVideoFast
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.FOLDER_MEDIA_CNT_BRACKETS
import org.fossify.gallery.helpers.FOLDER_MEDIA_CNT_LINE
import org.fossify.gallery.helpers.LOCATION_INTERNAL
import org.fossify.gallery.helpers.LOCATION_SD
import org.fossify.gallery.helpers.TYPE_GIFS
import org.fossify.gallery.helpers.TYPE_IMAGES
import org.fossify.gallery.helpers.TYPE_RAWS
import org.fossify.gallery.helpers.TYPE_SVGS
import org.fossify.gallery.helpers.TYPE_VIDEOS
import org.fossify.gallery.models.Directory
import org.fossify.gallery.models.Medium
import org.fossify.gallery.models.ThumbnailItem
import org.fossify.gallery.models.ThumbnailSection

private const val RECENT_PREVIEW_LIMIT = 12
private const val CONTENT_TYPE_RECENT = "recent"
private const val CONTENT_TYPE_SECTION = "section"
private const val CONTENT_TYPE_MEDIUM = "medium"
private const val CONTENT_TYPE_FOLDER = "folder"
private const val MIN_CELL_THUMB_PX = 96

private val HorizontalGridPadding = 16.dp
private val DefaultFolderGridSpacing = 12.dp
private val ListThumbnailSize = 72.dp
private val CarouselItemWidth = 212.dp
private val CarouselItemHeight = 148.dp
private val CarouselShape = RoundedCornerShape(28.dp)
private val MediaListShape = RoundedCornerShape(18.dp)
private val FolderListThumbShape = RoundedCornerShape(14.dp)
private val FileTypeBadgeShape = RoundedCornerShape(8.dp)

/** First visible item and its pixel offset, used for exact per-tab scroll restoration. */
@Immutable
data class GridScroll(val index: Int, val offset: Int)

/** Visible image preview for the All media strip, with the label source kept truthful. */
@Immutable
data class RecentPhotoPreview(
    val photos: List<Medium>,
    val cameraOnly: Boolean,
)

@Immutable
private data class GridCellLayoutMetrics(
    val cellSizePx: Int,
    val cellWidthDp: Dp,
    val reducedMotion: Boolean,
    val placementSpec: FiniteAnimationSpec<IntOffset>?,
)

@Immutable
private data class MediaCellLabels(
    val favoriteLabel: String,
    val selectLabel: String,
    val gifLabel: String,
    val rawLabel: String,
    val svgLabel: String,
)

@Immutable
private data class FolderCellLabels(
    val selectLabel: String,
    val lockFolderLabel: String,
    val moveUpLabel: String,
    val moveDownLabel: String,
)

@Immutable
private data class OtgResolutionState(
    val connected: Boolean,
    val otgPath: String,
) {
    fun resolvePath(context: Context, path: String): String {
        if (!connected || otgPath.isEmpty()) return path
        return if (context.isPathOnOTG(path)) path.getOTGPublicPath(context) else path
    }
}

@Composable
private fun rememberOtgResolutionState(): OtgResolutionState {
    val context = LocalContext.current
    return remember(context) {
        val connected = context.hasOTGConnected()
        val otgPath = if (connected) context.config.OTGPath else ""
        OtgResolutionState(connected = connected, otgPath = otgPath)
    }
}

@Composable
private fun rememberMediaCellLabels(): MediaCellLabels {
    val favoriteLabel = stringResource(org.fossify.commons.R.string.add_to_favorites)
    val selectLabel = stringResource(org.fossify.commons.R.string.select_all)
    val gifLabel = stringResource(R.string.gif)
    val rawLabel = stringResource(R.string.raw)
    val svgLabel = stringResource(R.string.svg)
    return remember(favoriteLabel, selectLabel, gifLabel, rawLabel, svgLabel) {
        MediaCellLabels(
            favoriteLabel = favoriteLabel,
            selectLabel = selectLabel,
            gifLabel = gifLabel,
            rawLabel = rawLabel,
            svgLabel = svgLabel,
        )
    }
}

@Composable
private fun rememberFolderCellLabels(): FolderCellLabels {
    val selectLabel = stringResource(org.fossify.commons.R.string.select_all)
    val lockFolderLabel = stringResource(org.fossify.commons.R.string.lock_folder)
    val moveUpLabel = stringResource(org.fossify.commons.R.string.move_to_top)
    val moveDownLabel = stringResource(org.fossify.commons.R.string.move_to_bottom)
    return remember(selectLabel, lockFolderLabel, moveUpLabel, moveDownLabel) {
        FolderCellLabels(
            selectLabel = selectLabel,
            lockFolderLabel = lockFolderLabel,
            moveUpLabel = moveUpLabel,
            moveDownLabel = moveDownLabel,
        )
    }
}

/**
 * Reuses already-visible media: no hidden, recycled or virtual entries are introduced.
 * Camera captures win when present; otherwise the most recent visible images are shown.
 *
 * Single-pass O(N) selection with a fixed-size top-12 buffer so large libraries
 * never trigger an O(N log N) sort or per-item string allocations on the UI thread.
 */
fun recentPhotoPreview(items: List<ThumbnailItem>): RecentPhotoPreview {
    val topCamera = ArrayList<Medium>(RECENT_PREVIEW_LIMIT + 1)
    val topFallback = ArrayList<Medium>(RECENT_PREVIEW_LIMIT + 1)
    for (index in items.indices) {
        val medium = items[index] as? Medium ?: continue
        if (!medium.isImage() || medium.isHidden() || medium.getIsInRecycleBin() || medium.path.isEmpty()) {
            continue
        }
        if (isCameraCapturePath(medium.parentPath)) {
            insertRecentCandidate(topCamera, medium, RECENT_PREVIEW_LIMIT)
        } else if (topCamera.isEmpty()) {
            insertRecentCandidate(topFallback, medium, RECENT_PREVIEW_LIMIT)
        }
    }
    val cameraOnly = topCamera.isNotEmpty()
    return RecentPhotoPreview(
        photos = if (cameraOnly) topCamera else topFallback,
        cameraOnly = cameraOnly,
    )
}

internal fun isCameraCapturePath(parentPath: String): Boolean {
    if (parentPath.isEmpty()) return false
    var hasDcim = false
    var lastStart = 0
    var lastEnd = 0
    var segmentStart = 0
    val length = parentPath.length
    for (i in 0..length) {
        val isSeparator = i == length || parentPath[i] == '/' || parentPath[i] == '\\'
        if (isSeparator) {
            val segLen = i - segmentStart
            if (segLen == 4 && parentPath.regionMatches(segmentStart, "dcim", 0, 4, ignoreCase = true)) {
                hasDcim = true
            }
            lastStart = segmentStart
            lastEnd = i
            segmentStart = i + 1
        }
    }
    val lastLen = lastEnd - lastStart
    return hasDcim && lastLen == 6 && parentPath.regionMatches(lastStart, "camera", 0, 6, ignoreCase = true)
}

private fun recentPrimaryTimestamp(medium: Medium): Long =
    if (medium.taken > 0L) medium.taken else medium.modified

private fun isMoreRecent(candidate: Medium, existing: Medium): Boolean {
    val candidatePrimary = recentPrimaryTimestamp(candidate)
    val existingPrimary = recentPrimaryTimestamp(existing)
    if (candidatePrimary != existingPrimary) return candidatePrimary > existingPrimary
    return candidate.modified > existing.modified
}

private fun insertRecentCandidate(buffer: ArrayList<Medium>, candidate: Medium, limit: Int) {
    val size = buffer.size
    if (size == limit && !isMoreRecent(candidate, buffer[size - 1])) {
        return
    }
    var insertIndex = size
    while (insertIndex > 0 && isMoreRecent(candidate, buffer[insertIndex - 1])) {
        insertIndex--
    }
    buffer.add(insertIndex, candidate)
    if (buffer.size > limit) {
        buffer.removeAt(limit)
    }
}

/** Compact first-class grid item: a real Material 3 Expressive multi-browse preview. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecentPhotosCarousel(
    preview: RecentPhotoPreview,
    style: MediaGridStyle,
    selectedKeys: Set<Int>,
    onItemClick: (Medium) -> Unit,
    onItemLongClick: (Medium) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (preview.photos.isEmpty()) return
    val state = rememberCarouselState(itemCount = { preview.photos.size })
    val selectLabel = stringResource(org.fossify.commons.R.string.select_all)
    val otgState = rememberOtgResolutionState()
    val density = LocalDensity.current
    val targetWidthPx = remember(density) { with(density) { CarouselItemWidth.roundToPx() } }
    val targetHeightPx = remember(density) { with(density) { CarouselItemHeight.roundToPx() } }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 10.dp),
    ) {
        Text(
            text = stringResource(
                if (preview.cameraOnly) R.string.recent_camera_photos else R.string.recent_photos
            ),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .padding(start = 4.dp, bottom = 10.dp)
                .semantics { heading() },
        )
        HorizontalMultiBrowseCarousel(
            state = state,
            preferredItemWidth = CarouselItemWidth,
            modifier = Modifier
                .fillMaxWidth()
                .height(CarouselItemHeight),
            itemSpacing = 10.dp,
            contentPadding = PaddingValues(horizontal = 2.dp),
        ) { index ->
            val medium = preview.photos[index]
            val selected = selectedKeys.contains(medium.path.hashCode())
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .maskClip(CarouselShape)
                    .combinedClickable(
                        onClick = { onItemClick(medium) },
                        onLongClick = { onItemLongClick(medium) },
                    )
                    .semantics {
                        this.selected = selected
                        customActions = listOf(
                            CustomAccessibilityAction(selectLabel) {
                                onItemLongClick(medium)
                                true
                            }
                        )
                    },
            ) {
                MediumThumbnail(
                    medium = medium,
                    style = style,
                    otgState = otgState,
                    targetWidthPx = targetWidthPx,
                    targetHeightPx = targetHeightPx,
                    modifier = Modifier.fillMaxSize(),
                )
                if (selected) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                    )
                    SelectionBadge(Modifier.align(Alignment.TopEnd).padding(10.dp))
                }
            }
        }
    }
}

@Immutable
data class MediaGridStyle(
    val list: Boolean,
    val horizontal: Boolean,
    val displayFilenames: Boolean,
    val showFileTypes: Boolean,
    val showVideoDuration: Boolean,
    val markFavorites: Boolean,
    val cropThumbnails: Boolean,
    val animateGifs: Boolean,
    val scrollHorizontally: Boolean,
    val roundedCorners: Boolean,
    val spacingPx: Int,
)

@Immutable
data class FolderGridStyle(
    val list: Boolean,
    val horizontal: Boolean,
    val roundedCorners: Boolean,
    val showMediaCount: Int,
    val limitFolderTitle: Boolean,
    val groupDirectSubfolders: Boolean,
    val cropThumbnails: Boolean,
    val animateGifs: Boolean,
    val scrollHorizontally: Boolean,
    val pinnedPaths: Set<String>,
    val lockedPaths: Set<String>,
    val spacingPx: Int,
)

@Composable
private fun SpacingDp(px: Int): Dp = with(LocalDensity.current) { px.toDp() }

@Composable
private fun PersistListScroll(
    listState: LazyListState,
    onScrollChanged: (GridScroll) -> Unit,
) {
    val latestCallback by rememberUpdatedState(onScrollChanged)
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect {
                latestCallback(GridScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset))
            }
    }
    DisposableEffect(listState) {
        onDispose {
            latestCallback(GridScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset))
        }
    }
}

@Composable
private fun PersistGridScroll(
    gridState: LazyGridState,
    onScrollChanged: (GridScroll) -> Unit,
) {
    val latestCallback by rememberUpdatedState(onScrollChanged)
    LaunchedEffect(gridState) {
        snapshotFlow { gridState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect {
                latestCallback(GridScroll(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset))
            }
    }
    DisposableEffect(gridState) {
        onDispose {
            latestCallback(GridScroll(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset))
        }
    }
}

private fun computeGridCellSizePx(
    availableSpanPx: Int,
    columnCount: Int,
    edgePaddingPx: Int,
    spacingPx: Int,
): Int {
    val cols = columnCount.coerceAtLeast(1)
    val contentSpan = availableSpanPx - edgePaddingPx - spacingPx * (cols - 1)
    return (contentSpan / cols).coerceAtLeast(MIN_CELL_THUMB_PX)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MediaBrowseGrid(
    items: List<ThumbnailItem>,
    style: MediaGridStyle,
    columnCount: Int,
    selectedKeys: Set<Int>,
    initialScroll: GridScroll?,
    onScrollChanged: (GridScroll) -> Unit,
    onItemClick: (Medium) -> Unit,
    onItemLongClick: (Medium) -> Unit,
    isRefreshing: Boolean,
    pullToRefresh: Boolean,
    onRefresh: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    topPadding: Dp = 4.dp,
    selectionBarBottomPadding: Dp = 0.dp,
    recentStrip: (@Composable () -> Unit)? = null,
    selectionBar: (@Composable () -> Unit)? = null,
    onColumnCountChange: ((Int) -> Unit)? = null,
) {
    val spacing = SpacingDp(style.spacingPx)
    val contentPadding = PaddingValues(
        start = HorizontalGridPadding,
        end = HorizontalGridPadding,
        top = topPadding,
        bottom = bottomPadding,
    )
    val strip = recentStrip
    val otgState = rememberOtgResolutionState()
    val labels = rememberMediaCellLabels()
    val density = LocalDensity.current
    val reducedMotion = rememberReducedMotion()
    val placementSpec: FiniteAnimationSpec<IntOffset>? = if (reducedMotion) {
        null
    } else {
        MaterialTheme.motionScheme.defaultSpatialSpec()
    }
    val listThumbSizePx = remember(density) { with(density) { ListThumbnailSize.roundToPx() } }

    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val availableSpan = if (style.horizontal) constraints.maxHeight else constraints.maxWidth
        val availableSpanDp = if (style.horizontal) maxHeight else maxWidth
        val edgePaddingPx = remember(density) { with(density) { (HorizontalGridPadding * 2).roundToPx() } }
        val cellSizePx = remember(availableSpan, columnCount, style.spacingPx, edgePaddingPx) {
            computeGridCellSizePx(
                availableSpanPx = availableSpan,
                columnCount = columnCount,
                edgePaddingPx = edgePaddingPx,
                spacingPx = style.spacingPx,
            )
        }
        val cellWidthDp = remember(cellSizePx, density) { with(density) { cellSizePx.toDp() } }
        val maxColumns = remember(availableSpanDp, spacing, columnCount) {
            computeMaxGridColumns(
                availableSpanDp = availableSpanDp.value,
                horizontalPaddingDp = HorizontalGridPadding.value,
                spacingDp = spacing.value,
                currentColumnCount = columnCount,
                minCellDp = MIN_MEDIA_CELL_DP,
                minAdaptiveColumns = MIN_ADAPTIVE_MEDIA_COLUMNS,
            )
        }

        val gridState = rememberLazyGridState(
            initialFirstVisibleItemIndex = initialScroll?.index ?: 0,
            initialFirstVisibleItemScrollOffset = initialScroll?.offset ?: 0,
        )
        var pendingAnchorScroll by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        val pinchEnabled = !style.list && onColumnCountChange != null && maxColumns > MIN_GRID_COLUMNS
        val pinchState = rememberGridPinchResizeState(
            columnCount = columnCount,
            minColumns = MIN_GRID_COLUMNS,
            maxColumns = maxColumns,
            onBeforeColumnStep = { nextColumns, centroidPx ->
                val nextCellPx = computeGridCellSizePx(
                    availableSpanPx = availableSpan,
                    columnCount = nextColumns,
                    edgePaddingPx = edgePaddingPx,
                    spacingPx = style.spacingPx,
                )
                val targetIndex = computeAnchorScrollTarget(
                    gridState = gridState,
                    pivotPx = centroidPx,
                    horizontal = style.horizontal,
                    newColumnCount = nextColumns,
                    newCellStridePx = nextCellPx + style.spacingPx,
                )
                if (targetIndex != null) {
                    pendingAnchorScroll = nextColumns to targetIndex
                }
            },
            onColumnCountChange = onColumnCountChange,
        )

        LaunchedEffect(columnCount, pendingAnchorScroll) {
            val pending = pendingAnchorScroll
            if (pending != null && pending.first == columnCount) {
                pendingAnchorScroll = null
                gridState.scrollToItem(pending.second, 0)
            }
        }

        var settledCellSizePx by remember { mutableIntStateOf(cellSizePx) }
        LaunchedEffect(cellSizePx, pinchState.isPinching) {
            if (!pinchState.isPinching) {
                settledCellSizePx = cellSizePx
            }
        }
        val decodeCellSizePx = if (pinchState.isPinching) settledCellSizePx else cellSizePx
        val cellMetrics = GridCellLayoutMetrics(
            cellSizePx = decodeCellSizePx,
            cellWidthDp = cellWidthDp,
            reducedMotion = reducedMotion,
            placementSpec = placementSpec,
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            enabled = pullToRefresh && !style.horizontal && !pinchState.isPinching,
            modifier = Modifier
                .fillMaxSize()
                .pinchToResizeGrid(enabled = pinchEnabled, state = pinchState),
        ) {
            when {
                style.list -> {
                    val listState = rememberLazyListState(
                        initialFirstVisibleItemIndex = initialScroll?.index ?: 0,
                        initialFirstVisibleItemScrollOffset = initialScroll?.offset ?: 0,
                    )
                    PersistListScroll(listState, onScrollChanged)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = contentPadding,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (strip != null) {
                            item(key = "recent-photos", contentType = CONTENT_TYPE_RECENT) { strip() }
                        }
                        itemsIndexed(
                            items = items,
                            key = { index, item -> itemKey(index, item) },
                            contentType = { _, item ->
                                if (item is ThumbnailSection) CONTENT_TYPE_SECTION else CONTENT_TYPE_MEDIUM
                            },
                        ) { _, item ->
                            when (item) {
                                is ThumbnailSection -> MediaSectionHeader(item.title)
                                is Medium -> MediaListRow(
                                    medium = item,
                                    style = style,
                                    selected = selectedKeys.contains(item.path.hashCode()),
                                    otgState = otgState,
                                    thumbSizePx = listThumbSizePx,
                                    selectLabel = labels.selectLabel,
                                    onItemClick = onItemClick,
                                    onItemLongClick = onItemLongClick,
                                )
                                else -> Unit
                            }
                        }
                    }
                }

                style.horizontal -> {
                    PersistGridScroll(gridState, onScrollChanged)
                    LazyHorizontalGrid(
                        rows = GridCells.Fixed(columnCount),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxSize()
                            .gridPinchVisualScale(pinchState),
                        contentPadding = contentPadding,
                        horizontalArrangement = Arrangement.spacedBy(spacing),
                        verticalArrangement = Arrangement.spacedBy(spacing),
                    ) {
                        mediaGridItems(
                            items = items,
                            style = style,
                            selectedKeys = selectedKeys,
                            otgState = otgState,
                            labels = labels,
                            metrics = cellMetrics,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                        )
                    }
                }

                else -> {
                    PersistGridScroll(gridState, onScrollChanged)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columnCount),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxSize()
                            .gridPinchVisualScale(pinchState),
                        contentPadding = contentPadding,
                        horizontalArrangement = Arrangement.spacedBy(spacing),
                        verticalArrangement = Arrangement.spacedBy(spacing),
                    ) {
                        if (strip != null) {
                            item(
                                key = "recent-photos",
                                span = { GridItemSpan(maxLineSpan) },
                                contentType = CONTENT_TYPE_RECENT,
                            ) { strip() }
                        }
                        mediaGridItems(
                            items = items,
                            style = style,
                            selectedKeys = selectedKeys,
                            otgState = otgState,
                            labels = labels,
                            metrics = cellMetrics,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                        )
                    }
                }
            }
        }

        if (pinchEnabled) {
            GridDensityIndicatorPill(
                visible = pinchState.showIndicator,
                columnCount = pinchState.displayedColumnCount,
                stepDirection = pinchState.lastStepDirection,
                minColumns = MIN_GRID_COLUMNS,
                maxColumns = maxColumns,
                reducedMotion = reducedMotion,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topPadding + 8.dp),
            )
        }

        AnimatedVisibility(
            visible = selectionBar != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = selectionBarBottomPadding + 8.dp),
            enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                slideInVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it / 2 },
            exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it / 2 },
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                selectionBar?.invoke()
            }
        }
    }
}

private fun itemKey(index: Int, item: ThumbnailItem): String = when (item) {
    is Medium -> "m-${item.path}"
    else -> "s-$index-${(item as? ThumbnailSection)?.title.orEmpty()}"
}

private fun LazyGridScope.mediaGridItems(
    items: List<ThumbnailItem>,
    style: MediaGridStyle,
    selectedKeys: Set<Int>,
    otgState: OtgResolutionState,
    labels: MediaCellLabels,
    metrics: GridCellLayoutMetrics,
    onItemClick: (Medium) -> Unit,
    onItemLongClick: (Medium) -> Unit,
) {
    gridItemsIndexed(
        items = items,
        key = { index, item -> itemKey(index, item) },
        span = { _, item ->
            if (item is ThumbnailSection) GridItemSpan(maxLineSpan) else GridItemSpan(1)
        },
        contentType = { _, item ->
            if (item is ThumbnailSection) CONTENT_TYPE_SECTION else CONTENT_TYPE_MEDIUM
        },
    ) { _, item ->
        val itemModifier = Modifier.animateItem(
            fadeInSpec = null,
            fadeOutSpec = null,
            placementSpec = metrics.placementSpec,
        )
        when (item) {
            is ThumbnailSection -> MediaSectionHeader(item.title, modifier = itemModifier)
            is Medium -> MediaGridCell(
                medium = item,
                style = style,
                selected = selectedKeys.contains(item.path.hashCode()),
                otgState = otgState,
                labels = labels,
                cellSizePx = metrics.cellSizePx,
                cellWidthDp = metrics.cellWidthDp,
                reducedMotion = metrics.reducedMotion,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                modifier = itemModifier,
            )
            else -> Unit
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaSectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMediumEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 18.dp, bottom = 8.dp)
            .semantics { heading() },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MediaGridCell(
    medium: Medium,
    style: MediaGridStyle,
    selected: Boolean,
    otgState: OtgResolutionState,
    labels: MediaCellLabels,
    cellSizePx: Int,
    cellWidthDp: Dp,
    reducedMotion: Boolean,
    onItemClick: (Medium) -> Unit,
    onItemLongClick: (Medium) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDenseCell = cellWidthDp < 68.dp
    val baseCorner = when {
        !style.roundedCorners -> 4.dp
        cellWidthDp >= 140.dp -> 22.dp
        cellWidthDp >= 80.dp -> 18.dp
        cellWidthDp >= 56.dp -> 12.dp
        else -> 8.dp
    }
    val cornerSpec = if (reducedMotion) snap<Dp>() else MaterialTheme.motionScheme.fastSpatialSpec()
    val outerCorner by animateDpAsState(
        targetValue = baseCorner,
        animationSpec = cornerSpec,
        label = "media-outer-corner",
    )
    val selectionInset by animateDpAsState(
        targetValue = if (selected) (if (isDenseCell) 4.dp else 7.dp) else 0.dp,
        animationSpec = cornerSpec,
        label = "media-selection-inset",
    )
    val thumbCorner by animateDpAsState(
        targetValue = if (selected) (if (isDenseCell) 8.dp else 14.dp) else baseCorner,
        animationSpec = cornerSpec,
        label = "media-selection-corner",
    )
    val sizeModifier = if (style.horizontal) {
        modifier.fillMaxHeight().aspectRatio(1f)
    } else {
        modifier.fillMaxWidth().aspectRatio(1f)
    }
    Box(
        modifier = sizeModifier
            .clip(RoundedCornerShape(outerCorner))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            )
            .combinedClickable(
                onClick = { onItemClick(medium) },
                onLongClick = { onItemLongClick(medium) },
            )
            .semantics {
                this.selected = selected
                customActions = listOf(
                    CustomAccessibilityAction(labels.selectLabel) {
                        onItemLongClick(medium)
                        true
                    }
                )
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(selectionInset)
                .clip(RoundedCornerShape(thumbCorner)),
        ) {
            MediumThumbnail(
                medium = medium,
                style = style,
                otgState = otgState,
                targetWidthPx = cellSizePx,
                modifier = Modifier.fillMaxSize(),
            )
            if (selected) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                )
            }
            if (medium.isFavorite && style.markFavorites) {
                Badge(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(if (isDenseCell) 3.dp else 6.dp),
                    contentDescription = labels.favoriteLabel,
                ) {
                    Icon(
                        Icons.Rounded.Star,
                        contentDescription = null,
                        tint = Color(0xFFFFD54F),
                        modifier = Modifier.size(if (isDenseCell) 11.dp else 14.dp),
                    )
                }
            }
            MediaTopBadges(medium, style, labels, dense = isDenseCell)
            if (!isDenseCell) {
                MediaBottomLabels(medium, style)
            }
        }
        AnimatedVisibility(
            visible = selected,
            modifier = Modifier.align(Alignment.TopEnd).padding(if (isDenseCell) 3.dp else 6.dp),
            enter = scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()) +
                fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
            exit = scaleOut(MaterialTheme.motionScheme.fastSpatialSpec()) +
                fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
        ) {
            SelectionBadge()
        }
    }
}

@Composable
private fun BoxScope.MediaTopBadges(
    medium: Medium,
    style: MediaGridStyle,
    labels: MediaCellLabels,
    dense: Boolean = false,
) {
    if (medium.isVideo() || (!dense && medium.isPortrait())) {
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(if (dense) 4.dp else 6.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.64f))
                .padding(horizontal = if (dense) 4.dp else 7.dp, vertical = if (dense) 2.dp else 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val icon = if (medium.isVideo()) Icons.Rounded.PlayArrow else Icons.Rounded.CropPortrait
            if (medium.isVideo() || style.showFileTypes) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (dense) 12.dp else 15.dp),
                )
            }
            if (!dense && medium.isVideo() && style.showVideoDuration) {
                Text(
                    text = medium.videoDuration.getFormattedDuration(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 11.sp),
                )
            }
        }
    }

    val isSpecialFileType = medium.isGIF() || medium.isRaw() || medium.isSVG()
    if (!dense && style.showFileTypes && isSpecialFileType) {
        val label = when (medium.type) {
            TYPE_GIFS -> labels.gifLabel
            TYPE_RAWS -> labels.rawLabel
            else -> labels.svgLabel
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 6.dp, top = 36.dp)
                .clip(FileTypeBadgeShape)
                .background(Color.Black.copy(alpha = 0.66f))
                .padding(horizontal = 6.dp, vertical = 3.dp),
        ) {
            Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun BoxScope.MediaBottomLabels(medium: Medium, style: MediaGridStyle) {
    if (!style.displayFilenames) return
    Box(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                )
            )
            .padding(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
    ) {
        Text(
            text = medium.name,
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MediaListRow(
    medium: Medium,
    style: MediaGridStyle,
    selected: Boolean,
    otgState: OtgResolutionState,
    thumbSizePx: Int,
    selectLabel: String,
    onItemClick: (Medium) -> Unit,
    onItemLongClick: (Medium) -> Unit,
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        shape = MediaListShape,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { onItemClick(medium) },
                onLongClick = { onItemLongClick(medium) },
            )
            .semantics {
                this.selected = selected
                customActions = listOf(
                    CustomAccessibilityAction(selectLabel) {
                        onItemLongClick(medium)
                        true
                    }
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(ListThumbnailSize)
                    .clip(MediaListShape),
            ) {
                MediumThumbnail(
                    medium = medium,
                    style = style,
                    otgState = otgState,
                    targetWidthPx = thumbSizePx,
                    modifier = Modifier.fillMaxSize(),
                )
                if (medium.isFavorite && style.markFavorites) {
                    Badge(modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp), contentDescription = null) {
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFD54F),
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
                if (medium.isVideo()) {
                    Badge(modifier = Modifier.align(Alignment.TopStart).padding(4.dp), contentDescription = null) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = medium.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (medium.isVideo() && style.showVideoDuration) {
                    Text(
                        text = medium.videoDuration.getFormattedDuration(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (selected) {
                SelectionBadge(Modifier.padding(8.dp))
            }
        }
    }
}

@Composable
private fun MediumThumbnail(
    medium: Medium,
    style: MediaGridStyle,
    otgState: OtgResolutionState,
    targetWidthPx: Int,
    modifier: Modifier = Modifier,
    targetHeightPx: Int = targetWidthPx,
) {
    val context = LocalContext.current
    val resolvedPath = remember(medium.path, otgState) {
        otgState.resolvePath(context, medium.path)
    }
    GlideThumbnail(
        path = resolvedPath,
        type = medium.type,
        signatureKey = medium.getFastSignature(),
        contentDescription = medium.name,
        cropThumbnails = style.cropThumbnails,
        animateGifs = style.animateGifs,
        targetWidthPx = targetWidthPx,
        targetHeightPx = targetHeightPx,
        modifier = modifier,
    )
}

@Composable
private fun Badge(
    modifier: Modifier = Modifier,
    contentDescription: String?,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.52f)),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun SelectionBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Rounded.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FolderBrowseGrid(
    directories: List<Directory>,
    style: FolderGridStyle,
    columnCount: Int,
    selectedKeys: Set<Int>,
    reordering: Boolean,
    initialScroll: GridScroll?,
    onScrollChanged: (GridScroll) -> Unit,
    onItemClick: (Directory) -> Unit,
    onItemLongClick: (Directory) -> Unit,
    onMoveUp: (Directory) -> Unit,
    onMoveDown: (Directory) -> Unit,
    isRefreshing: Boolean,
    pullToRefresh: Boolean,
    onRefresh: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    topPadding: Dp = 4.dp,
    selectionBarBottomPadding: Dp = 0.dp,
    selectionBar: (@Composable () -> Unit)? = null,
    onColumnCountChange: ((Int) -> Unit)? = null,
) {
    val spacing = if (style.spacingPx > 0) SpacingDp(style.spacingPx) else DefaultFolderGridSpacing
    val contentPadding = PaddingValues(
        start = HorizontalGridPadding,
        end = HorizontalGridPadding,
        top = topPadding,
        bottom = bottomPadding,
    )
    val labels = rememberFolderCellLabels()
    val density = LocalDensity.current
    val reducedMotion = rememberReducedMotion()
    val placementSpec: FiniteAnimationSpec<IntOffset>? = if (reducedMotion) {
        null
    } else {
        MaterialTheme.motionScheme.defaultSpatialSpec()
    }
    val listThumbSizePx = remember(density) { with(density) { ListThumbnailSize.roundToPx() } }
    val effectiveSpacingPx = remember(density, spacing) { with(density) { spacing.roundToPx() } }

    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val availableSpan = if (style.horizontal) constraints.maxHeight else constraints.maxWidth
        val availableSpanDp = if (style.horizontal) maxHeight else maxWidth
        val edgePaddingPx = remember(density) { with(density) { (HorizontalGridPadding * 2).roundToPx() } }
        val cellSizePx = remember(availableSpan, columnCount, effectiveSpacingPx, edgePaddingPx) {
            computeGridCellSizePx(
                availableSpanPx = availableSpan,
                columnCount = columnCount,
                edgePaddingPx = edgePaddingPx,
                spacingPx = effectiveSpacingPx,
            )
        }
        val cellWidthDp = remember(cellSizePx, density) { with(density) { cellSizePx.toDp() } }
        val maxColumns = remember(availableSpanDp, spacing, columnCount) {
            computeMaxGridColumns(
                availableSpanDp = availableSpanDp.value,
                horizontalPaddingDp = HorizontalGridPadding.value,
                spacingDp = spacing.value,
                currentColumnCount = columnCount,
                minCellDp = MIN_FOLDER_CELL_DP,
                minAdaptiveColumns = MIN_ADAPTIVE_FOLDER_COLUMNS,
            )
        }

        val gridState = rememberLazyGridState(
            initialFirstVisibleItemIndex = initialScroll?.index ?: 0,
            initialFirstVisibleItemScrollOffset = initialScroll?.offset ?: 0,
        )
        var pendingAnchorScroll by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        val pinchEnabled = !style.list && !reordering && onColumnCountChange != null && maxColumns > MIN_GRID_COLUMNS
        val pinchState = rememberGridPinchResizeState(
            columnCount = columnCount,
            minColumns = MIN_GRID_COLUMNS,
            maxColumns = maxColumns,
            onBeforeColumnStep = { nextColumns, centroidPx ->
                val nextCellPx = computeGridCellSizePx(
                    availableSpanPx = availableSpan,
                    columnCount = nextColumns,
                    edgePaddingPx = edgePaddingPx,
                    spacingPx = effectiveSpacingPx,
                )
                val targetIndex = computeAnchorScrollTarget(
                    gridState = gridState,
                    pivotPx = centroidPx,
                    horizontal = style.horizontal,
                    newColumnCount = nextColumns,
                    newCellStridePx = nextCellPx + effectiveSpacingPx,
                )
                if (targetIndex != null) {
                    pendingAnchorScroll = nextColumns to targetIndex
                }
            },
            onColumnCountChange = onColumnCountChange,
        )

        LaunchedEffect(columnCount, pendingAnchorScroll) {
            val pending = pendingAnchorScroll
            if (pending != null && pending.first == columnCount) {
                pendingAnchorScroll = null
                gridState.scrollToItem(pending.second, 0)
            }
        }

        var settledCellSizePx by remember { mutableIntStateOf(cellSizePx) }
        LaunchedEffect(cellSizePx, pinchState.isPinching) {
            if (!pinchState.isPinching) {
                settledCellSizePx = cellSizePx
            }
        }
        val decodeCellSizePx = if (pinchState.isPinching) settledCellSizePx else cellSizePx
        val cellMetrics = GridCellLayoutMetrics(
            cellSizePx = decodeCellSizePx,
            cellWidthDp = cellWidthDp,
            reducedMotion = reducedMotion,
            placementSpec = placementSpec,
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            enabled = pullToRefresh && !style.horizontal && !pinchState.isPinching,
            modifier = Modifier
                .fillMaxSize()
                .pinchToResizeGrid(enabled = pinchEnabled, state = pinchState),
        ) {
            when {
                style.list -> {
                    val listState = rememberLazyListState(
                        initialFirstVisibleItemIndex = initialScroll?.index ?: 0,
                        initialFirstVisibleItemScrollOffset = initialScroll?.offset ?: 0,
                    )
                    PersistListScroll(listState, onScrollChanged)
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = contentPadding,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        itemsIndexed(
                            items = directories,
                            key = { _, directory -> "d-${directory.path}" },
                            contentType = { _, _ -> CONTENT_TYPE_FOLDER },
                        ) { _, directory ->
                            FolderListRow(
                                directory = directory,
                                style = style,
                                selected = selectedKeys.contains(directory.path.hashCode()),
                                reordering = reordering,
                                labels = labels,
                                thumbSizePx = listThumbSizePx,
                                onItemClick = onItemClick,
                                onItemLongClick = onItemLongClick,
                                onMoveUp = onMoveUp,
                                onMoveDown = onMoveDown,
                            )
                        }
                    }
                }

                style.horizontal -> {
                    PersistGridScroll(gridState, onScrollChanged)
                    LazyHorizontalGrid(
                        rows = GridCells.Fixed(columnCount),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxSize()
                            .gridPinchVisualScale(pinchState),
                        contentPadding = contentPadding,
                        horizontalArrangement = Arrangement.spacedBy(spacing),
                        verticalArrangement = Arrangement.spacedBy(spacing),
                    ) {
                        folderGridItems(
                            directories = directories,
                            style = style,
                            selectedKeys = selectedKeys,
                            reordering = reordering,
                            labels = labels,
                            metrics = cellMetrics,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                            onMoveUp = onMoveUp,
                            onMoveDown = onMoveDown,
                        )
                    }
                }

                else -> {
                    PersistGridScroll(gridState, onScrollChanged)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columnCount),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxSize()
                            .gridPinchVisualScale(pinchState),
                        contentPadding = contentPadding,
                        horizontalArrangement = Arrangement.spacedBy(spacing),
                        verticalArrangement = Arrangement.spacedBy(spacing),
                    ) {
                        folderGridItems(
                            directories = directories,
                            style = style,
                            selectedKeys = selectedKeys,
                            reordering = reordering,
                            labels = labels,
                            metrics = cellMetrics,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                            onMoveUp = onMoveUp,
                            onMoveDown = onMoveDown,
                        )
                    }
                }
            }
        }

        if (pinchEnabled) {
            GridDensityIndicatorPill(
                visible = pinchState.showIndicator,
                columnCount = pinchState.displayedColumnCount,
                stepDirection = pinchState.lastStepDirection,
                minColumns = MIN_GRID_COLUMNS,
                maxColumns = maxColumns,
                reducedMotion = reducedMotion,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = topPadding + 8.dp),
            )
        }

        AnimatedVisibility(
            visible = selectionBar != null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = selectionBarBottomPadding + 8.dp),
            enter = fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()) +
                slideInVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it / 2 },
            exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
                slideOutVertically(MaterialTheme.motionScheme.fastSpatialSpec()) { it / 2 },
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                selectionBar?.invoke()
            }
        }
    }
}

private fun LazyGridScope.folderGridItems(
    directories: List<Directory>,
    style: FolderGridStyle,
    selectedKeys: Set<Int>,
    reordering: Boolean,
    labels: FolderCellLabels,
    metrics: GridCellLayoutMetrics,
    onItemClick: (Directory) -> Unit,
    onItemLongClick: (Directory) -> Unit,
    onMoveUp: (Directory) -> Unit,
    onMoveDown: (Directory) -> Unit,
) {
    gridItemsIndexed(
        items = directories,
        key = { _, directory -> "d-${directory.path}" },
        contentType = { _, _ -> CONTENT_TYPE_FOLDER },
    ) { _, directory ->
        FolderGridCell(
            directory = directory,
            style = style,
            selected = selectedKeys.contains(directory.path.hashCode()),
            reordering = reordering,
            labels = labels,
            cellSizePx = metrics.cellSizePx,
            cellWidthDp = metrics.cellWidthDp,
            reducedMotion = metrics.reducedMotion,
            onItemClick = onItemClick,
            onItemLongClick = onItemLongClick,
            onMoveUp = onMoveUp,
            onMoveDown = onMoveDown,
            modifier = Modifier.animateItem(
                fadeInSpec = null,
                fadeOutSpec = null,
                placementSpec = metrics.placementSpec,
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FolderGridCell(
    directory: Directory,
    style: FolderGridStyle,
    selected: Boolean,
    reordering: Boolean,
    labels: FolderCellLabels,
    cellSizePx: Int,
    cellWidthDp: Dp,
    reducedMotion: Boolean,
    onItemClick: (Directory) -> Unit,
    onItemLongClick: (Directory) -> Unit,
    onMoveUp: (Directory) -> Unit,
    onMoveDown: (Directory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val cornerSpec = if (reducedMotion) snap<Dp>() else MaterialTheme.motionScheme.fastSpatialSpec()
    val targetCardCorner = when {
        !style.roundedCorners -> 10.dp
        cellWidthDp >= 140.dp -> 24.dp
        cellWidthDp >= 100.dp -> 20.dp
        else -> 16.dp
    }
    val targetThumbCorner = when {
        !style.roundedCorners -> 6.dp
        cellWidthDp >= 140.dp -> 18.dp
        cellWidthDp >= 100.dp -> 14.dp
        else -> 10.dp
    }
    val cardCorner by animateDpAsState(
        targetValue = targetCardCorner,
        animationSpec = cornerSpec,
        label = "folder-card-corner",
    )
    val thumbCorner by animateDpAsState(
        targetValue = targetThumbCorner,
        animationSpec = cornerSpec,
        label = "folder-thumb-corner",
    )
    val shape = RoundedCornerShape(cardCorner)
    val thumbShape = RoundedCornerShape(thumbCorner)
    val compactCell = cellWidthDp < 100.dp
    val cardPadding = if (compactCell) 4.dp else 6.dp

    Surface(
        color = if (selected) colors.primaryContainer else colors.surfaceContainer,
        shape = shape,
        border = if (selected) {
            BorderStroke(2.dp, colors.primary)
        } else {
            BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.24f))
        },
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                onClick = { onItemClick(directory) },
                onLongClick = { onItemLongClick(directory) },
            )
            .semantics {
                this.selected = selected
                customActions = listOf(
                    CustomAccessibilityAction(labels.selectLabel) {
                        onItemLongClick(directory)
                        true
                    }
                )
            },
    ) {
        Column(Modifier.padding(cardPadding)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(thumbShape),
            ) {
                FolderThumbnail(
                    directory = directory,
                    style = style,
                    lockFolderLabel = labels.lockFolderLabel,
                    targetSizePx = cellSizePx,
                    modifier = Modifier.fillMaxSize(),
                )
                if (selected) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(colors.primary.copy(alpha = 0.22f))
                    )
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = selected,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
                    enter = scaleIn(MaterialTheme.motionScheme.fastSpatialSpec()) +
                        fadeIn(MaterialTheme.motionScheme.fastEffectsSpec()),
                    exit = scaleOut(MaterialTheme.motionScheme.fastSpatialSpec()) +
                        fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()),
                ) {
                    SelectionBadge()
                }
                if (style.pinnedPaths.contains(directory.path)) {
                    Badge(modifier = Modifier.align(Alignment.TopStart).padding(6.dp), contentDescription = null) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                if (directory.location != LOCATION_INTERNAL) {
                    Badge(modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp), contentDescription = null) {
                        Icon(
                            if (directory.location == LOCATION_SD) Icons.Rounded.SdCard else Icons.Rounded.Usb,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
                if (reordering) {
                    ReorderButtons(
                        moveUpLabel = labels.moveUpLabel,
                        moveDownLabel = labels.moveDownLabel,
                        onMoveUp = { onMoveUp(directory) },
                        onMoveDown = { onMoveDown(directory) },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(4.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(
                    horizontal = if (compactCell) 4.dp else 6.dp,
                    vertical = if (compactCell) 6.dp else 8.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FolderLabels(directory, style, selected = selected)
            }
        }
    }
}

@Composable
private fun FolderListRow(
    directory: Directory,
    style: FolderGridStyle,
    selected: Boolean,
    reordering: Boolean,
    labels: FolderCellLabels,
    thumbSizePx: Int,
    onItemClick: (Directory) -> Unit,
    onItemLongClick: (Directory) -> Unit,
    onMoveUp: (Directory) -> Unit,
    onMoveDown: (Directory) -> Unit,
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        shape = MediaListShape,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { onItemClick(directory) },
                onLongClick = { onItemLongClick(directory) },
            )
            .semantics {
                this.selected = selected
                customActions = listOf(
                    CustomAccessibilityAction(labels.selectLabel) {
                        onItemLongClick(directory)
                        true
                    }
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(ListThumbnailSize)
                    .clip(FolderListThumbShape),
            ) {
                FolderThumbnail(
                    directory = directory,
                    style = style,
                    lockFolderLabel = labels.lockFolderLabel,
                    targetSizePx = thumbSizePx,
                    modifier = Modifier.fillMaxSize(),
                )
                if (style.pinnedPaths.contains(directory.path)) {
                    Badge(modifier = Modifier.align(Alignment.TopStart).padding(4.dp), contentDescription = null) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
                if (selected) {
                    SelectionBadge(Modifier.align(Alignment.BottomEnd).padding(4.dp))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                FolderLabels(directory, style, selected = selected)
                Text(
                    text = "${directory.path.substringBeforeLast("/")}/",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (reordering) {
                ReorderButtons(
                    moveUpLabel = labels.moveUpLabel,
                    moveDownLabel = labels.moveDownLabel,
                    onMoveUp = { onMoveUp(directory) },
                    onMoveDown = { onMoveDown(directory) },
                )
            }
        }
    }
}

@Composable
private fun FolderLabels(directory: Directory, style: FolderGridStyle, selected: Boolean = false) {
    var nameCount = directory.name
    if (style.showMediaCount == FOLDER_MEDIA_CNT_BRACKETS) {
        nameCount += " (${directory.subfoldersMediaCount})"
    }
    if (style.groupDirectSubfolders && directory.subfoldersCount > 1) {
        nameCount += " [${directory.subfoldersCount}]"
    }
    val colors = MaterialTheme.colorScheme
    Text(
        text = nameCount,
        style = MaterialTheme.typography.titleSmall,
        color = if (selected) colors.onPrimaryContainer else colors.onSurface,
        maxLines = if (style.limitFolderTitle) 1 else 2,
        overflow = TextOverflow.Ellipsis,
    )
    if (style.showMediaCount == FOLDER_MEDIA_CNT_LINE) {
        val count = directory.subfoldersMediaCount
        Text(
            text = pluralStringResource(org.fossify.commons.R.plurals.items, count, count),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onPrimaryContainer.copy(alpha = 0.8f) else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReorderButtons(
    moveUpLabel: String,
    moveDownLabel: String,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.55f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onMoveUp, modifier = Modifier.size(34.dp)) {
            Icon(
                Icons.Rounded.ArrowUpward,
                contentDescription = moveUpLabel,
                tint = Color.White,
                modifier = Modifier.size(17.dp),
            )
        }
        IconButton(onClick = onMoveDown, modifier = Modifier.size(34.dp)) {
            Icon(
                Icons.Rounded.ArrowDownward,
                contentDescription = moveDownLabel,
                tint = Color.White,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun FolderThumbnail(
    directory: Directory,
    style: FolderGridStyle,
    lockFolderLabel: String,
    targetSizePx: Int,
    modifier: Modifier = Modifier,
) {
    val isLocked = style.lockedPaths.contains(directory.path)
    if (isLocked) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Lock,
                contentDescription = lockFolderLabel,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(30.dp),
            )
        }
        return
    }

    val thumbnailType = remember(directory.tmb) {
        when {
            directory.tmb.isVideoFast() -> TYPE_VIDEOS
            directory.tmb.isGif() -> TYPE_GIFS
            directory.tmb.isRawFast() -> TYPE_RAWS
            directory.tmb.isSvg() -> TYPE_SVGS
            else -> TYPE_IMAGES
        }
    }
    GlideThumbnail(
        path = directory.tmb,
        type = thumbnailType,
        signatureKey = directory.getFastSignature(),
        contentDescription = directory.name,
        cropThumbnails = style.cropThumbnails,
        animateGifs = style.animateGifs,
        targetWidthPx = targetSizePx,
        modifier = modifier,
    )
}

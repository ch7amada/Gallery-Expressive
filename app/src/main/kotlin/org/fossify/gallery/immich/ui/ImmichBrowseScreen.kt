package org.fossify.gallery.immich.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.fossify.commons.extensions.areSystemAnimationsEnabled
import org.fossify.commons.extensions.getFormattedDuration
import org.fossify.gallery.R
import org.fossify.gallery.immich.ImmichAsset
import org.fossify.gallery.immich.ImmichFeedState
import org.fossify.gallery.immich.ImmichGridEntry
import org.fossify.gallery.immich.ImmichImageRequest
import org.fossify.gallery.immich.ImmichImageSize
import org.fossify.gallery.immich.groupImmichAssetsByDay
import org.fossify.gallery.ui.GalleryEmptyState
import org.fossify.gallery.ui.GalleryLoadingPanel
import org.fossify.gallery.ui.browse.GlideImmichThumbnail
import org.fossify.gallery.ui.browse.GridDensityIndicatorPill
import org.fossify.gallery.ui.browse.GridScroll
import org.fossify.gallery.ui.browse.MIN_ADAPTIVE_MEDIA_COLUMNS
import org.fossify.gallery.ui.browse.MIN_GRID_COLUMNS
import org.fossify.gallery.ui.browse.MIN_MEDIA_CELL_DP
import org.fossify.gallery.ui.browse.computeAnchorScrollTarget
import org.fossify.gallery.ui.browse.computeMaxGridColumns
import org.fossify.gallery.ui.browse.gridPinchVisualScale
import org.fossify.gallery.ui.browse.pinchToResizeGrid
import org.fossify.gallery.ui.browse.rememberGridPinchResizeState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val CONTENT_TYPE_BANNER = "immich-banner"
private const val CONTENT_TYPE_HEADER = "immich-header"
private const val CONTENT_TYPE_ASSET = "immich-asset"
private const val CONTENT_TYPE_LOADING = "immich-loading"
private const val LOAD_MORE_THRESHOLD = 24
private const val MIN_CELL_THUMB_PX = 96
private const val DATE_HEADER_PATTERN = "EEE, MMM d, yyyy"

private val HorizontalGridPadding = 16.dp
private val RoundedTileShape = RoundedCornerShape(8.dp)
private val FavoriteStarTint = Color(0xFFFFD54F)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ImmichBrowseGrid(
    feedState: ImmichFeedState,
    columnCount: Int,
    cropThumbnails: Boolean,
    roundedCorners: Boolean,
    showVideoDuration: Boolean,
    markFavorites: Boolean,
    spacingPx: Int,
    pullToRefresh: Boolean,
    topPadding: Dp,
    bottomPadding: Dp,
    initialScroll: GridScroll?,
    onScrollChanged: (GridScroll) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onAssetClick: (ImmichAsset) -> Unit,
    onSignInAgain: () -> Unit,
    onColumnCountChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (feedState.isInitialLoading && feedState.items.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(top = topPadding, bottom = bottomPadding),
            contentAlignment = Alignment.Center,
        ) {
            GalleryLoadingPanel()
        }
        return
    }

    if (feedState.items.isEmpty()) {
        ImmichEmptyOrErrorState(
            feedState = feedState,
            topPadding = topPadding,
            bottomPadding = bottomPadding,
            onRefresh = onRefresh,
            onSignInAgain = onSignInAgain,
            modifier = modifier,
        )
        return
    }

    val context = LocalContext.current
    val density = LocalDensity.current
    val animationsEnabled = remember(context) { context.areSystemAnimationsEnabled }
    val reducedMotion = !animationsEnabled
    val placementSpec: FiniteAnimationSpec<IntOffset>? = if (reducedMotion) {
        null
    } else {
        MaterialTheme.motionScheme.defaultSpatialSpec()
    }
    val spacing = with(density) { spacingPx.toDp() }
    val safeColumnCount = columnCount.coerceAtLeast(MIN_GRID_COLUMNS)
    val entries = remember(feedState.items) { groupImmichAssetsByDay(feedState.items) }
    val locale = Locale.getDefault()
    val dateFormatter = remember(locale) { SimpleDateFormat(DATE_HEADER_PATTERN, locale) }
    val unknownDateLabel = stringResource(R.string.immich_date_unknown)
    val favoriteLabel = stringResource(org.fossify.commons.R.string.add_to_favorites)

    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val availableSpan = constraints.maxWidth
        val availableSpanDp = maxWidth
        val edgePaddingPx = remember(density) { with(density) { (HorizontalGridPadding * 2).roundToPx() } }
        val cellSizePx = remember(availableSpan, safeColumnCount, spacingPx, edgePaddingPx) {
            computeImmichCellSizePx(
                availableSpanPx = availableSpan,
                columnCount = safeColumnCount,
                edgePaddingPx = edgePaddingPx,
                spacingPx = spacingPx,
            )
        }
        val maxColumns = remember(availableSpanDp, spacing, safeColumnCount) {
            computeMaxGridColumns(
                availableSpanDp = availableSpanDp.value,
                horizontalPaddingDp = HorizontalGridPadding.value,
                spacingDp = spacing.value,
                currentColumnCount = safeColumnCount,
                minCellDp = MIN_MEDIA_CELL_DP,
                minAdaptiveColumns = MIN_ADAPTIVE_MEDIA_COLUMNS,
            )
        }

        val gridState = rememberLazyGridState(
            initialFirstVisibleItemIndex = initialScroll?.index ?: 0,
            initialFirstVisibleItemScrollOffset = initialScroll?.offset ?: 0,
        )
        PersistImmichGridScroll(gridState = gridState, onScrollChanged = onScrollChanged)

        var pendingAnchorScroll by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        val pinchEnabled = maxColumns > MIN_GRID_COLUMNS
        val pinchState = rememberGridPinchResizeState(
            columnCount = safeColumnCount,
            minColumns = MIN_GRID_COLUMNS,
            maxColumns = maxColumns,
            onBeforeColumnStep = { nextColumns, centroidPx ->
                val nextCellPx = computeImmichCellSizePx(
                    availableSpanPx = availableSpan,
                    columnCount = nextColumns,
                    edgePaddingPx = edgePaddingPx,
                    spacingPx = spacingPx,
                )
                val targetIndex = computeAnchorScrollTarget(
                    gridState = gridState,
                    pivotPx = centroidPx,
                    horizontal = false,
                    newColumnCount = nextColumns,
                    newCellStridePx = nextCellPx + spacingPx,
                )
                if (targetIndex != null) {
                    pendingAnchorScroll = nextColumns to targetIndex
                }
            },
            onColumnCountChange = onColumnCountChange,
        )

        LaunchedEffect(safeColumnCount, pendingAnchorScroll) {
            val pending = pendingAnchorScroll
            if (pending != null && pending.first == safeColumnCount) {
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

        ObserveImmichPagination(
            gridState = gridState,
            feedState = feedState,
            entryCount = entries.size,
            onLoadMore = onLoadMore,
        )

        PullToRefreshBox(
            isRefreshing = feedState.isRefreshing,
            onRefresh = onRefresh,
            enabled = pullToRefresh && !pinchState.isPinching,
            modifier = Modifier
                .fillMaxSize()
                .pinchToResizeGrid(enabled = pinchEnabled, state = pinchState),
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(safeColumnCount),
                state = gridState,
                modifier = Modifier
                    .fillMaxSize()
                    .gridPinchVisualScale(pinchState),
                contentPadding = PaddingValues(
                    start = HorizontalGridPadding,
                    end = HorizontalGridPadding,
                    top = topPadding,
                    bottom = bottomPadding,
                ),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalArrangement = Arrangement.spacedBy(spacing),
            ) {
                if (feedState.isSessionExpired || feedState.errorMessage != null) {
                    item(
                        key = "immich-status-banner",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = CONTENT_TYPE_BANNER,
                    ) {
                        ImmichStatusBanner(
                            isSessionExpired = feedState.isSessionExpired,
                            errorMessage = feedState.errorMessage,
                            onSignInAgain = onSignInAgain,
                            onRetry = onRefresh,
                        )
                    }
                }

                items(
                    items = entries,
                    key = { it.stableKey },
                    span = { entry ->
                        when (entry) {
                            is ImmichGridEntry.DateHeader -> GridItemSpan(maxLineSpan)
                            is ImmichGridEntry.AssetItem -> GridItemSpan(1)
                        }
                    },
                    contentType = { entry ->
                        when (entry) {
                            is ImmichGridEntry.DateHeader -> CONTENT_TYPE_HEADER
                            is ImmichGridEntry.AssetItem -> CONTENT_TYPE_ASSET
                        }
                    },
                ) { entry ->
                    val itemModifier = if (animationsEnabled) {
                        Modifier.animateItem(
                            fadeInSpec = null,
                            fadeOutSpec = null,
                            placementSpec = placementSpec,
                        )
                    } else {
                        Modifier
                    }
                    when (entry) {
                        is ImmichGridEntry.DateHeader -> ImmichDateHeader(
                            dayStartMillis = entry.dayStartMillis,
                            dateFormatter = dateFormatter,
                            unknownDateLabel = unknownDateLabel,
                            modifier = itemModifier,
                        )

                        is ImmichGridEntry.AssetItem -> ImmichAssetCell(
                            asset = entry.asset,
                            cropThumbnails = cropThumbnails,
                            roundedCorners = roundedCorners,
                            showVideoDuration = showVideoDuration,
                            markFavorites = markFavorites,
                            targetWidthPx = decodeCellSizePx,
                            favoriteContentDescription = favoriteLabel,
                            onClick = { onAssetClick(entry.asset) },
                            modifier = itemModifier,
                        )
                    }
                }

                if (feedState.isLoadingMore) {
                    item(
                        key = "immich-loading-more",
                        span = { GridItemSpan(maxLineSpan) },
                        contentType = CONTENT_TYPE_LOADING,
                    ) {
                        GalleryLoadingPanel()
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
    }
}

@Composable
private fun ImmichEmptyOrErrorState(
    feedState: ImmichFeedState,
    topPadding: Dp,
    bottomPadding: Dp,
    onRefresh: () -> Unit,
    onSignInAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentModifier = Modifier.padding(top = topPadding, bottom = bottomPadding)
    Box(modifier.fillMaxSize()) {
        when {
            feedState.isSessionExpired -> GalleryEmptyState(
                title = stringResource(R.string.immich_session_expired_title),
                body = stringResource(R.string.immich_session_expired_body),
                actionLabel = stringResource(R.string.immich_sign_in),
                onAction = onSignInAgain,
                modifier = contentModifier,
            )

            feedState.errorMessage != null -> GalleryEmptyState(
                title = stringResource(R.string.immich_load_error_title),
                body = feedState.errorMessage,
                actionLabel = stringResource(R.string.immich_retry),
                onAction = onRefresh,
                modifier = contentModifier,
            )

            feedState.activeQuery.isNotBlank() -> GalleryEmptyState(
                title = stringResource(R.string.immich_search_empty_title),
                body = stringResource(R.string.immich_search_empty_body),
                actionLabel = null,
                onAction = null,
                modifier = contentModifier,
            )

            else -> GalleryEmptyState(
                title = stringResource(R.string.immich_empty_title),
                body = stringResource(R.string.immich_empty_body),
                actionLabel = stringResource(R.string.immich_retry),
                onAction = onRefresh,
                modifier = contentModifier,
            )
        }
    }
}

@Composable
private fun ImmichStatusBanner(
    isSessionExpired: Boolean,
    errorMessage: String?,
    onSignInAgain: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val message = if (isSessionExpired) {
        stringResource(R.string.immich_session_expired_body)
    } else {
        errorMessage ?: stringResource(R.string.immich_load_error_title)
    }
    val actionLabel = stringResource(
        if (isSessionExpired) R.string.immich_sign_in else R.string.immich_retry,
    )
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        color = colors.errorContainer,
        contentColor = colors.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = if (isSessionExpired) onSignInAgain else onRetry,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = colors.onErrorContainer,
                ),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun ImmichDateHeader(
    dayStartMillis: Long,
    dateFormatter: SimpleDateFormat,
    unknownDateLabel: String,
    modifier: Modifier = Modifier,
) {
    val label = remember(dayStartMillis, dateFormatter, unknownDateLabel) {
        if (dayStartMillis == 0L) {
            unknownDateLabel
        } else {
            dateFormatter.format(Date(dayStartMillis))
        }
    }
    Text(
        text = label,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 16.dp, bottom = 6.dp)
            .semantics { heading() },
    )
}

@Composable
private fun ImmichAssetCell(
    asset: ImmichAsset,
    cropThumbnails: Boolean,
    roundedCorners: Boolean,
    showVideoDuration: Boolean,
    markFavorites: Boolean,
    targetWidthPx: Int,
    favoriteContentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = if (roundedCorners) RoundedTileShape else RectangleShape
    val request = remember(asset.id, asset.cacheSignature) {
        ImmichImageRequest(
            assetId = asset.id,
            size = ImmichImageSize.THUMBNAIL,
            cacheSignature = asset.cacheSignature,
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(shape)
            .clickable(onClick = onClick),
    ) {
        GlideImmichThumbnail(
            request = request,
            signatureKey = asset.cacheSignature,
            contentDescription = asset.originalFileName.ifBlank { null },
            cropThumbnails = cropThumbnails,
            targetWidthPx = targetWidthPx,
            modifier = Modifier.fillMaxSize(),
        )
        if (markFavorites && asset.isFavorite) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.52f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = favoriteContentDescription,
                    tint = FavoriteStarTint,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        if (asset.isVideo) {
            val showDurationText = showVideoDuration && asset.durationSeconds > 0
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.64f))
                    .padding(
                        horizontal = if (showDurationText) 6.dp else 4.dp,
                        vertical = 3.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
                if (showDurationText) {
                    Text(
                        text = asset.durationSeconds.getFormattedDuration(),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ObserveImmichPagination(
    gridState: LazyGridState,
    feedState: ImmichFeedState,
    entryCount: Int,
    onLoadMore: () -> Unit,
) {
    val latestFeedState by rememberUpdatedState(feedState)
    val latestOnLoadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(gridState, entryCount, feedState.hasMore, feedState.isLoadingMore, feedState.errorMessage) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .distinctUntilChanged()
            .collect { lastVisibleIndex ->
                val state = latestFeedState
                val totalItems = gridState.layoutInfo.totalItemsCount
                if (
                    lastVisibleIndex != null &&
                    totalItems > 0 &&
                    lastVisibleIndex >= totalItems - LOAD_MORE_THRESHOLD &&
                    state.hasMore &&
                    !state.isLoadingMore &&
                    !state.isInitialLoading &&
                    !state.isRefreshing &&
                    state.errorMessage == null &&
                    !state.isSessionExpired
                ) {
                    latestOnLoadMore()
                }
            }
    }
}

@Composable
private fun PersistImmichGridScroll(
    gridState: LazyGridState,
    onScrollChanged: (GridScroll) -> Unit,
) {
    val latestCallback by rememberUpdatedState(onScrollChanged)
    LaunchedEffect(gridState) {
        snapshotFlow { gridState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { !it }
            .collect {
                latestCallback(
                    GridScroll(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset),
                )
            }
    }
    DisposableEffect(gridState) {
        onDispose {
            latestCallback(
                GridScroll(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset),
            )
        }
    }
}

private fun computeImmichCellSizePx(
    availableSpanPx: Int,
    columnCount: Int,
    edgePaddingPx: Int,
    spacingPx: Int,
): Int {
    val cols = columnCount.coerceAtLeast(1)
    val contentSpan = availableSpanPx - edgePaddingPx - spacingPx * (cols - 1)
    return (contentSpan / cols).coerceAtLeast(MIN_CELL_THUMB_PX)
}

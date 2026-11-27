package org.fossify.gallery.ui.browse

import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.fossify.commons.extensions.getFormattedDuration
import org.fossify.commons.extensions.getOTGPublicPath
import org.fossify.commons.extensions.hasOTGConnected
import org.fossify.commons.extensions.isGif
import org.fossify.commons.extensions.isPathOnOTG
import org.fossify.commons.extensions.isRawFast
import org.fossify.commons.extensions.isSvg
import org.fossify.commons.extensions.isVideoFast
import org.fossify.commons.views.MySquareImageView
import org.fossify.gallery.R
import org.fossify.gallery.extensions.loadImage
import org.fossify.gallery.helpers.FOLDER_MEDIA_CNT_BRACKETS
import org.fossify.gallery.helpers.FOLDER_MEDIA_CNT_LINE
import org.fossify.gallery.helpers.FOLDER_STYLE_SQUARE
import org.fossify.gallery.helpers.LOCATION_INTERNAL
import org.fossify.gallery.helpers.LOCATION_SD
import org.fossify.gallery.helpers.ROUNDED_CORNERS_BIG
import org.fossify.gallery.helpers.ROUNDED_CORNERS_NONE
import org.fossify.gallery.helpers.ROUNDED_CORNERS_SMALL
import org.fossify.gallery.helpers.TYPE_GIFS
import org.fossify.gallery.helpers.TYPE_IMAGES
import org.fossify.gallery.helpers.TYPE_RAWS
import org.fossify.gallery.helpers.TYPE_SVGS
import org.fossify.gallery.helpers.TYPE_VIDEOS
import org.fossify.gallery.models.Directory
import org.fossify.gallery.models.Medium
import org.fossify.gallery.models.ThumbnailItem
import org.fossify.gallery.models.ThumbnailSection
import java.io.File

/** First visible item and its pixel offset, used for exact per-tab scroll restoration. */
data class GridScroll(val index: Int, val offset: Int)

/** Visible image preview for the All media strip, with the label source kept truthful. */
data class RecentPhotoPreview(
    val photos: List<Medium>,
    val cameraOnly: Boolean,
)

/**
 * Reuses already-visible media: no hidden, recycled or virtual entries are introduced.
 * Camera captures win when present; otherwise the most recent visible images are shown.
 */
fun recentPhotoPreview(items: List<ThumbnailItem>): RecentPhotoPreview {
    val images = items.asSequence()
        .filterIsInstance<Medium>()
        .filter { it.isImage() && !it.isHidden() && !it.getIsInRecycleBin() && it.path.isNotEmpty() }
        .toList()
    val cameraImages = images.filter { it.isCameraCapture() }
    val source = cameraImages.ifEmpty { images }
    val photos = source
        .sortedWith(
            compareByDescending<Medium> { if (it.taken > 0L) it.taken else it.modified }
                .thenByDescending { it.modified }
        )
        .take(12)
    return RecentPhotoPreview(photos = photos, cameraOnly = cameraImages.isNotEmpty())
}

private fun Medium.isCameraCapture(): Boolean {
    val segments = parentPath.replace('\\', '/').lowercase().split('/')
    return segments.any { it == "dcim" } && segments.lastOrNull() == "camera"
}

/** Compact first-class grid item: a real Material 3 Expressive multi-browse preview. */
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
    val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 14.dp, bottomEnd = 24.dp, bottomStart = 14.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 4.dp),
    ) {
        Text(
            text = stringResource(
                if (preview.cameraOnly) R.string.recent_camera_photos else R.string.recent_photos
            ),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        HorizontalMultiBrowseCarousel(
            state = state,
            preferredItemWidth = 184.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
            itemSpacing = 8.dp,
            contentPadding = PaddingValues(horizontal = 2.dp),
        ) { index ->
            val medium = preview.photos[index]
            val selected = selectedKeys.contains(medium.path.hashCode())
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .maskClip(shape)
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
                    rounded = true,
                    modifier = Modifier.fillMaxSize(),
                )
                if (selected) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.32f))
                    )
                    SelectionBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
                }
            }
        }
    }
}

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

private val MediaRoundedShape = RoundedCornerShape(20.dp)
private val MediaSquareShape = RoundedCornerShape(6.dp)
private val MediaListShape = RoundedCornerShape(16.dp)

@Composable
private fun SpacingDp(px: Int): Dp = with(LocalDensity.current) { px.toDp() }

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
    topPadding: Dp = 4.dp,
    modifier: Modifier = Modifier,
    recentStrip: (@Composable () -> Unit)? = null,
    selectionBar: (@Composable () -> Unit)? = null,
) {
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = initialScroll?.index ?: 0,
        initialFirstVisibleItemScrollOffset = initialScroll?.offset ?: 0,
    )
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialScroll?.index ?: 0,
        initialFirstVisibleItemScrollOffset = initialScroll?.offset ?: 0,
    )
    if (style.list) {
        LaunchedEffect(listState) {
            snapshotFlow { GridScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) }
                .collect(onScrollChanged)
        }
    } else {
        LaunchedEffect(gridState) {
            snapshotFlow { GridScroll(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset) }
                .collect(onScrollChanged)
        }
    }

    val spacing = SpacingDp(style.spacingPx)
    val contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topPadding, bottom = bottomPadding)
    val strip = recentStrip

    Box(modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            enabled = pullToRefresh && !style.horizontal,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                style.list -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (strip != null) {
                        item(key = "recent-photos") { strip() }
                    }
                    itemsIndexed(
                        items = items,
                        key = { index, item -> itemKey(index, item) },
                    ) { _, item ->
                        when (item) {
                            is ThumbnailSection -> MediaSectionHeader(item.title)
                            is Medium -> MediaListRow(
                                medium = item,
                                style = style,
                                selected = selectedKeys.contains(item.path.hashCode()),
                                onClick = { onItemClick(item) },
                                onToggleSelection = { onItemLongClick(item) },
                            )
                            else -> Unit
                        }
                    }
                }

                style.horizontal -> LazyHorizontalGrid(
                    rows = GridCells.Fixed(columnCount),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    mediaGridItems(
                        items = items,
                        style = style,
                        selectedKeys = selectedKeys,
                        onItemClick = onItemClick,
                        onItemLongClick = onItemLongClick,
                    )
                }

                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(columnCount),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    if (strip != null) {
                        item(key = "recent-photos", span = { GridItemSpan(maxLineSpan) }) { strip() }
                    }
                    mediaGridItems(
                        items = items,
                        style = style,
                        selectedKeys = selectedKeys,
                        onItemClick = onItemClick,
                        onItemLongClick = onItemLongClick,
                    )
                }
            }
        }

        if (selectionBar != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                selectionBar()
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
    onItemClick: (Medium) -> Unit,
    onItemLongClick: (Medium) -> Unit,
) {
    gridItemsIndexed(
        items = items,
        key = { index, item -> itemKey(index, item) },
        span = { _, item ->
            if (item is ThumbnailSection) GridItemSpan(maxLineSpan) else GridItemSpan(1)
        },
    ) { _, item ->
        when (item) {
            is ThumbnailSection -> MediaSectionHeader(item.title)
            is Medium -> MediaGridCell(
                medium = item,
                style = style,
                selected = selectedKeys.contains(item.path.hashCode()),
                onClick = { onItemClick(item) },
                onToggleSelection = { onItemLongClick(item) },
            )
            else -> Unit
        }
    }
}

@Composable
private fun MediaSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun MediaGridCell(
    medium: Medium,
    style: MediaGridStyle,
    selected: Boolean,
    onClick: () -> Unit,
    onToggleSelection: () -> Unit,
) {
    val shape = when {
        style.roundedCorners -> MediaRoundedShape
        else -> MediaSquareShape
    }
    val favoriteLabel = stringResource(org.fossify.commons.R.string.add_to_favorites)
    val selectLabel = stringResource(org.fossify.commons.R.string.select_all)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(shape)
            .combinedClickable(onClick = onClick, onLongClick = onToggleSelection)
            .semantics {
                this.selected = selected
                customActions = listOf(
                    CustomAccessibilityAction(selectLabel) {
                        onToggleSelection()
                        true
                    }
                )
            },
    ) {
        MediumThumbnail(
            medium = medium,
            style = style,
            rounded = style.roundedCorners,
            modifier = Modifier.fillMaxSize(),
        )
        if (selected) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.32f))
            )
            SelectionBadge(Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        if (medium.isFavorite && style.markFavorites) {
            Badge(
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
                contentDescription = favoriteLabel,
            ) {
                Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(14.dp))
            }
        }
        MediaTopBadges(medium, style)
        MediaBottomLabels(medium, style)
    }
}

@Composable
private fun BoxScope.MediaTopBadges(medium: Medium, style: MediaGridStyle) {
    if (medium.isVideo() || medium.isPortrait()) {
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val icon = if (medium.isVideo()) Icons.Rounded.PlayArrow else Icons.Rounded.CropPortrait
            if (medium.isVideo() || style.showFileTypes) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
            if (medium.isVideo() && style.showVideoDuration) {
                Text(
                    text = medium.videoDuration.getFormattedDuration(),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }

    if (style.showFileTypes && (medium.isGIF() || medium.isRaw() || medium.isSVG())) {
        val label = when (medium.type) {
            TYPE_GIFS -> stringResource(R.string.gif)
            TYPE_RAWS -> stringResource(R.string.raw)
            else -> stringResource(R.string.svg)
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 8.dp, top = 38.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 6.dp, vertical = 3.dp),
        ) {
            Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun BoxScope.MediaBottomLabels(medium: Medium, style: MediaGridStyle) {
    val showName = style.displayFilenames
    if (!showName) return
    Box(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.42f))
            .padding(horizontal = 6.dp, vertical = 4.dp),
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
    onClick: () -> Unit,
    onToggleSelection: () -> Unit,
) {
    val selectLabel = stringResource(org.fossify.commons.R.string.select_all)
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        shape = MediaListShape,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onToggleSelection)
            .semantics {
                this.selected = selected
                customActions = listOf(
                    CustomAccessibilityAction(selectLabel) {
                        onToggleSelection()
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
                    .size(72.dp)
                    .clip(MediaListShape),
            ) {
                MediumThumbnail(
                    medium = medium,
                    style = style,
                    rounded = false,
                    modifier = Modifier.fillMaxSize(),
                )
                if (medium.isFavorite && style.markFavorites) {
                    Badge(modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp), contentDescription = null) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(12.dp))
                    }
                }
                if (medium.isVideo()) {
                    Badge(modifier = Modifier.align(Alignment.TopStart).padding(4.dp), contentDescription = null) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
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
    rounded: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val corners = when {
        style.list -> ROUNDED_CORNERS_SMALL
        rounded -> ROUNDED_CORNERS_BIG
        else -> ROUNDED_CORNERS_NONE
    }
    val placeholder = when (corners) {
        ROUNDED_CORNERS_SMALL -> R.drawable.placeholder_rounded_small
        ROUNDED_CORNERS_BIG -> R.drawable.placeholder_rounded_big
        else -> R.drawable.placeholder_square
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            MySquareImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundResource(placeholder)
            }
        },
        update = { view ->
            var path = medium.path
            if (context.hasOTGConnected() && context.isPathOnOTG(path)) {
                path = path.getOTGPublicPath(context)
            }
            view.contentDescription = medium.name
            context.loadImage(
                type = medium.type,
                path = path,
                target = view,
                horizontalScroll = style.scrollHorizontally,
                animateGifs = style.animateGifs,
                cropThumbnails = style.cropThumbnails,
                roundCorners = corners,
                signature = medium.getKey(),
                onError = {
                    view.scaleType = ImageView.ScaleType.CENTER
                    view.setImageResource(R.drawable.ic_vector_warning_colored)
                },
            )
        },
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
    topPadding: Dp = 4.dp,
    modifier: Modifier = Modifier,
    selectionBar: (@Composable () -> Unit)? = null,
) {
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = initialScroll?.index ?: 0,
        initialFirstVisibleItemScrollOffset = initialScroll?.offset ?: 0,
    )
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialScroll?.index ?: 0,
        initialFirstVisibleItemScrollOffset = initialScroll?.offset ?: 0,
    )
    if (style.list) {
        LaunchedEffect(listState) {
            snapshotFlow { GridScroll(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) }
                .collect(onScrollChanged)
        }
    } else {
        LaunchedEffect(gridState) {
            snapshotFlow { GridScroll(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset) }
                .collect(onScrollChanged)
        }
    }

    val spacing = SpacingDp(style.spacingPx)
    val contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = topPadding, bottom = bottomPadding)

    Box(modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            enabled = pullToRefresh && !style.horizontal,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                style.list -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    itemsIndexed(
                        items = directories,
                        key = { _, directory -> "d-${directory.path}" },
                    ) { _, directory ->
                        FolderListRow(
                            directory = directory,
                            style = style,
                            selected = selectedKeys.contains(directory.path.hashCode()),
                            reordering = reordering,
                            onClick = { onItemClick(directory) },
                            onToggleSelection = { onItemLongClick(directory) },
                            onMoveUp = { onMoveUp(directory) },
                            onMoveDown = { onMoveDown(directory) },
                        )
                    }
                }

                style.horizontal -> LazyHorizontalGrid(
                    rows = GridCells.Fixed(columnCount),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    folderGridItems(
                        directories, style, selectedKeys, reordering, onItemClick, onItemLongClick, onMoveUp, onMoveDown,
                    )
                }

                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(columnCount),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = contentPadding,
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                    verticalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    folderGridItems(
                        directories, style, selectedKeys, reordering, onItemClick, onItemLongClick, onMoveUp, onMoveDown,
                    )
                }
            }
        }

        if (selectionBar != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                selectionBar()
            }
        }
    }
}

private fun LazyGridScope.folderGridItems(
    directories: List<Directory>,
    style: FolderGridStyle,
    selectedKeys: Set<Int>,
    reordering: Boolean,
    onItemClick: (Directory) -> Unit,
    onItemLongClick: (Directory) -> Unit,
    onMoveUp: (Directory) -> Unit,
    onMoveDown: (Directory) -> Unit,
) {
    gridItemsIndexed(
        items = directories,
        key = { _, directory -> "d-${directory.path}" },
    ) { _, directory ->
        FolderGridCell(
            directory = directory,
            style = style,
            selected = selectedKeys.contains(directory.path.hashCode()),
            reordering = reordering,
            onClick = { onItemClick(directory) },
            onToggleSelection = { onItemLongClick(directory) },
            onMoveUp = { onMoveUp(directory) },
            onMoveDown = { onMoveDown(directory) },
        )
    }
}

@Composable
private fun FolderGridCell(
    directory: Directory,
    style: FolderGridStyle,
    selected: Boolean,
    reordering: Boolean,
    onClick: () -> Unit,
    onToggleSelection: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val shape = if (style.roundedCorners) RoundedCornerShape(22.dp) else RoundedCornerShape(8.dp)
    val selectLabel = stringResource(org.fossify.commons.R.string.select_all)
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onToggleSelection)
            .semantics {
                this.selected = selected
                customActions = listOf(
                    CustomAccessibilityAction(selectLabel) {
                        onToggleSelection()
                        true
                    }
                )
            },
    ) {
        Column(Modifier.padding(6.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(if (style.roundedCorners) RoundedCornerShape(18.dp) else RoundedCornerShape(5.dp)),
            ) {
                FolderThumbnail(directory, style, Modifier.fillMaxSize())
                if (selected) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    )
                    SelectionBadge(Modifier.align(Alignment.TopEnd).padding(6.dp))
                }
                if (style.pinnedPaths.contains(directory.path)) {
                    Badge(modifier = Modifier.align(Alignment.TopStart).padding(6.dp), contentDescription = null) {
                        Icon(Icons.Rounded.PushPin, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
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
                        onMoveUp = onMoveUp,
                        onMoveDown = onMoveDown,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(4.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            FolderLabels(directory, style)
        }
    }
}

@Composable
private fun FolderListRow(
    directory: Directory,
    style: FolderGridStyle,
    selected: Boolean,
    reordering: Boolean,
    onClick: () -> Unit,
    onToggleSelection: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val selectLabel = stringResource(org.fossify.commons.R.string.select_all)
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        shape = MediaListShape,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onToggleSelection)
            .semantics {
                this.selected = selected
                customActions = listOf(
                    CustomAccessibilityAction(selectLabel) {
                        onToggleSelection()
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
                    .size(72.dp)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                FolderThumbnail(directory, style, Modifier.fillMaxSize())
                if (style.pinnedPaths.contains(directory.path)) {
                    Badge(modifier = Modifier.align(Alignment.TopStart).padding(4.dp), contentDescription = null) {
                        Icon(Icons.Rounded.PushPin, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                    }
                }
                if (selected) {
                    SelectionBadge(Modifier.align(Alignment.BottomEnd).padding(4.dp))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                FolderLabels(directory, style)
                Text(
                    text = "${directory.path.substringBeforeLast("/")}/",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (reordering) {
                ReorderButtons(onMoveUp = onMoveUp, onMoveDown = onMoveDown)
            }
        }
    }
}

@Composable
private fun FolderLabels(directory: Directory, style: FolderGridStyle) {
    var nameCount = directory.name
    if (style.showMediaCount == FOLDER_MEDIA_CNT_BRACKETS) {
        nameCount += " (${directory.subfoldersMediaCount})"
    }
    if (style.groupDirectSubfolders && directory.subfoldersCount > 1) {
        nameCount += " [${directory.subfoldersCount}]"
    }
    Text(
        text = nameCount,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = if (style.limitFolderTitle) 1 else 2,
        overflow = TextOverflow.Ellipsis,
    )
    if (style.showMediaCount == FOLDER_MEDIA_CNT_LINE) {
        Text(
            text = directory.subfoldersMediaCount.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReorderButtons(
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
        androidx.compose.material3.IconButton(onClick = onMoveUp, modifier = Modifier.size(34.dp)) {
            Icon(
                Icons.Rounded.ArrowUpward,
                contentDescription = stringResource(org.fossify.commons.R.string.move_to_top),
                tint = Color.White,
                modifier = Modifier.size(17.dp),
            )
        }
        androidx.compose.material3.IconButton(onClick = onMoveDown, modifier = Modifier.size(34.dp)) {
            Icon(
                Icons.Rounded.ArrowDownward,
                contentDescription = stringResource(org.fossify.commons.R.string.move_to_bottom),
                tint = Color.White,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun FolderThumbnail(directory: Directory, style: FolderGridStyle, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val isLocked = style.lockedPaths.contains(directory.path)
    if (isLocked) {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Lock,
                contentDescription = stringResource(org.fossify.commons.R.string.lock_folder),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(30.dp),
            )
        }
        return
    }

    val thumbnailType = when {
        directory.tmb.isVideoFast() -> TYPE_VIDEOS
        directory.tmb.isGif() -> TYPE_GIFS
        directory.tmb.isRawFast() -> TYPE_RAWS
        directory.tmb.isSvg() -> TYPE_SVGS
        else -> TYPE_IMAGES
    }
    val corners = when {
        style.list -> ROUNDED_CORNERS_SMALL
        style.roundedCorners -> ROUNDED_CORNERS_BIG
        else -> ROUNDED_CORNERS_NONE
    }
    val placeholder = when (corners) {
        ROUNDED_CORNERS_SMALL -> R.drawable.placeholder_rounded_small
        ROUNDED_CORNERS_BIG -> R.drawable.placeholder_rounded_big
        else -> R.drawable.placeholder_square
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            MySquareImageView(ctx).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundResource(placeholder)
            }
        },
        update = { view ->
            view.contentDescription = directory.name
            context.loadImage(
                type = thumbnailType,
                path = directory.tmb,
                target = view,
                horizontalScroll = style.scrollHorizontally,
                animateGifs = style.animateGifs,
                cropThumbnails = style.cropThumbnails,
                roundCorners = corners,
                signature = directory.getKey(),
                onError = {
                    view.scaleType = ImageView.ScaleType.CENTER
                    view.setImageResource(R.drawable.ic_vector_warning_colored)
                },
            )
        },
    )
}

package org.fossify.gallery.ui.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.fossify.gallery.ui.GalleryAction
import org.fossify.gallery.ui.GalleryBottomNavigation
import org.fossify.gallery.ui.GalleryEmptyState
import org.fossify.gallery.ui.GallerySearchBar
import org.fossify.gallery.ui.GalleryTopActions

/**
 * The root browse composition. The media/folder recycler is hosted as a specialized surface,
 * while navigation, search, menus and the compact title row are Compose-owned.
 */
@Composable
fun RootBrowseScreen(
    allMediaSelected: Boolean,
    showNavigation: Boolean,
    onFolders: () -> Unit,
    onAllMedia: () -> Unit,
    title: String,
    countLabel: String,
    query: String,
    onQueryChange: (String) -> Unit,
    searchActive: Boolean,
    onSearchActiveChange: (Boolean) -> Unit,
    searchHint: String,
    onSearch: () -> Unit,
    actions: List<GalleryAction>,
    onNavigateUp: (() -> Unit)? = null,
    emptyTitle: String?,
    emptyBody: String?,
    emptyActionLabel: String?,
    onEmptyAction: (() -> Unit)?,
    modifier: Modifier = Modifier,
    gridContent: @Composable (Modifier, Dp, Dp) -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        val short = maxHeight < 580.dp
        val density = LocalDensity.current
        var dockHeight by remember { mutableStateOf(0.dp) }
        val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        // The dock is measured once, so the grid reserves exactly the space it covers.
        val bottomClearance = if (showNavigation && !searchActive) dockHeight else navigationBarBottom
        // Root screens have no title strip; the grid keeps its first row reachable
        // beneath the floating actions without moving the scroll viewport down.
        val rootTopInset = statusBarTop + 64.dp

        Column(Modifier.fillMaxSize().imePadding()) {
            if (searchActive) {
                GallerySearchBar(
                    query = query,
                    onQueryChange = onQueryChange,
                    active = true,
                    onActiveChange = onSearchActiveChange,
                    hint = searchHint,
                    onSearch = onSearch,
                    modifier = Modifier.statusBarsPadding(),
                    results = {
                        SearchResults(
                            query = query,
                            countLabel = countLabel,
                            emptyTitle = emptyTitle,
                            emptyBody = emptyBody,
                            emptyActionLabel = emptyActionLabel,
                            onEmptyAction = onEmptyAction,
                            gridContent = gridContent,
                        )
                    },
                )
            } else if (showNavigation) {
                Box(Modifier.fillMaxSize()) {
                    GridArea(
                        emptyTitle = emptyTitle,
                        emptyBody = emptyBody,
                        emptyActionLabel = emptyActionLabel,
                        onEmptyAction = onEmptyAction,
                        bottomClearance = bottomClearance,
                        topPadding = rootTopInset,
                        modifier = Modifier.fillMaxSize(),
                        gridContent = gridContent,
                    )
                    // Only the status bar gets an opaque surface; the grid still scrolls
                    // behind the action capsule below it.
                    Spacer(
                        Modifier
                            .fillMaxWidth()
                            .height(statusBarTop)
                            .background(MaterialTheme.colorScheme.surface)
                            .align(Alignment.TopCenter),
                    )
                    RootTopActions(
                        actions = actions,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
            } else {
                CompactHeader(
                    title = title,
                    countLabel = countLabel,
                    onNavigateUp = onNavigateUp,
                    actions = actions,
                    short = short,
                )
                // Folder drilling and contextual roots keep the contained search affordance.
                GallerySearchBar(
                    query = query,
                    onQueryChange = onQueryChange,
                    active = false,
                    onActiveChange = onSearchActiveChange,
                    hint = searchHint,
                    onSearch = onSearch,
                    modifier = Modifier.padding(horizontal = 20.dp),
                    results = {
                        SearchResults(
                            query = query,
                            countLabel = countLabel,
                            emptyTitle = emptyTitle,
                            emptyBody = emptyBody,
                            emptyActionLabel = emptyActionLabel,
                            onEmptyAction = onEmptyAction,
                            gridContent = gridContent,
                        )
                    },
                )
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    GridArea(
                        emptyTitle = emptyTitle,
                        emptyBody = emptyBody,
                        emptyActionLabel = emptyActionLabel,
                        onEmptyAction = onEmptyAction,
                        bottomClearance = bottomClearance,
                        topPadding = 4.dp,
                        modifier = Modifier.fillMaxSize(),
                        gridContent = gridContent,
                    )
                }
            }
        }

        if (showNavigation && !searchActive) {
            GalleryBottomNavigation(
                foldersSelected = !allMediaSelected,
                onFolders = onFolders,
                onAllMedia = onAllMedia,
                onSearch = { onSearchActiveChange(true) },
                onSizeChanged = { dockHeight = with(density) { it.height.toDp() } },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun RootTopActions(
    actions: List<GalleryAction>,
    modifier: Modifier = Modifier,
) {
    val topActions = actions.filterNot { it.icon == Icons.Rounded.Search }
    if (topActions.isEmpty()) return
    Surface(
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 6.dp, end = 12.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = 3.dp,
        shadowElevation = 4.dp,
    ) {
        GalleryTopActions(
            actions = topActions,
            modifier = Modifier.padding(horizontal = 2.dp),
        )
    }
}

@Composable
private fun CompactHeader(
    title: String,
    countLabel: String,
    onNavigateUp: (() -> Unit)?,
    actions: List<GalleryAction>,
    short: Boolean,
) {
    val topActions = actions.filterNot { it.icon == Icons.Rounded.Search }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = if (onNavigateUp != null) 4.dp else 20.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onNavigateUp != null) {
            IconButton(onClick = onNavigateUp) {
                Icon(
                    Icons.Rounded.ArrowBack,
                    contentDescription = stringResource(org.fossify.commons.R.string.back),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = if (short) {
                    MaterialTheme.typography.headlineMedium
                } else {
                    MaterialTheme.typography.headlineLarge
                },
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (countLabel.isNotEmpty()) {
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        GalleryTopActions(actions = topActions)
    }
}

@Composable
private fun SearchResults(
    query: String,
    countLabel: String,
    emptyTitle: String?,
    emptyBody: String?,
    emptyActionLabel: String?,
    onEmptyAction: (() -> Unit)?,
    gridContent: @Composable (Modifier, Dp, Dp) -> Unit,
) {
    Column(Modifier.fillMaxSize().imePadding()) {
        if (query.isNotEmpty() && countLabel.isNotEmpty()) {
            Text(
                text = countLabel,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            GridArea(
                emptyTitle = emptyTitle,
                emptyBody = emptyBody,
                emptyActionLabel = emptyActionLabel,
                onEmptyAction = onEmptyAction,
                bottomClearance = 0.dp,
                topPadding = 4.dp,
                gridContent = gridContent,
            )
        }
    }
}

@Composable
private fun GridArea(
    emptyTitle: String?,
    emptyBody: String?,
    emptyActionLabel: String?,
    onEmptyAction: (() -> Unit)?,
    bottomClearance: Dp,
    topPadding: Dp,
    gridContent: @Composable (Modifier, Dp, Dp) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier) {
        if (emptyTitle != null) {
            GalleryEmptyState(
                title = emptyTitle,
                body = emptyBody,
                actionLabel = emptyActionLabel,
                onAction = onEmptyAction,
                modifier = Modifier.padding(top = topPadding, bottom = bottomClearance),
            )
        } else {
            // Let the scroll viewport span full height behind the floating bottom bar;
            // the grid applies bottomClearance as contentPadding so the last row clears it.
            gridContent(
                Modifier.fillMaxSize(),
                topPadding,
                bottomClearance,
            )
        }
    }
}

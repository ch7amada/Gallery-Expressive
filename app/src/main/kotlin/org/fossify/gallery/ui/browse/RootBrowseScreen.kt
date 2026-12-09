package org.fossify.gallery.ui.browse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    selectedDestination: RootDestination,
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
    emptyTitle: String?,
    emptyBody: String?,
    emptyActionLabel: String?,
    onEmptyAction: (() -> Unit)?,
    modifier: Modifier = Modifier,
    showImmich: Boolean = false,
    onImmich: () -> Unit = {},
    onNavigateUp: (() -> Unit)? = null,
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
        // Reserve clear header space for the expressive title and floating action capsule
        // while letting the grid scroll edge-to-edge underneath the top gradient scrim.
        val rootTopInset = statusBarTop + if (short) 66.dp else 76.dp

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
                    // Soft top gradient scrim keeps status bar, title, and action capsule legible
                    // while scrolled photos glide beneath smoothly.
                    val surfaceColor = MaterialTheme.colorScheme.surface
                    Spacer(
                        Modifier
                            .fillMaxWidth()
                            .height(rootTopInset + 14.dp)
                            .background(
                                Brush.verticalGradient(
                                    0f to surfaceColor,
                                    0.68f to surfaceColor.copy(alpha = 0.92f),
                                    1f to Color.Transparent,
                                )
                            )
                            .align(Alignment.TopCenter),
                    )
                    RootFloatingHeader(
                        title = title,
                        countLabel = countLabel,
                        actions = actions,
                        short = short,
                        modifier = Modifier.align(Alignment.TopCenter),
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
                selectedDestination = selectedDestination,
                onFolders = onFolders,
                onAllMedia = onAllMedia,
                onSearch = { onSearchActiveChange(true) },
                showImmich = showImmich,
                onImmich = onImmich,
                onSizeChanged = { dockHeight = with(density) { it.height.toDp() } },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RootFloatingHeader(
    title: String,
    countLabel: String,
    actions: List<GalleryAction>,
    short: Boolean,
    modifier: Modifier = Modifier,
) {
    val topActions = actions.filterNot { it.icon == Icons.Rounded.Search }
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 12.dp, top = if (short) 4.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = if (short) {
                    MaterialTheme.typography.headlineSmallEmphasized
                } else {
                    MaterialTheme.typography.headlineMediumEmphasized
                },
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (countLabel.isNotEmpty()) {
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (topActions.isNotEmpty()) {
            Surface(
                shape = CircleShape,
                color = colors.surfaceContainerHigh,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.28f)),
                tonalElevation = 3.dp,
                shadowElevation = 4.dp,
            ) {
                GalleryTopActions(
                    actions = topActions,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
            .padding(start = if (onNavigateUp != null) 4.dp else 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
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
                    MaterialTheme.typography.headlineSmallEmphasized
                } else {
                    MaterialTheme.typography.headlineMediumEmphasized
                },
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (countLabel.isNotEmpty()) {
                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelMedium,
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

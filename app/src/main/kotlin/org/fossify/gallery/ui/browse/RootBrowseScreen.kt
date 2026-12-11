package org.fossify.gallery.ui.browse

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.fossify.gallery.ui.GalleryAction
import org.fossify.gallery.ui.GalleryBottomNavigation
import org.fossify.gallery.ui.GalleryEmptyState
import org.fossify.gallery.ui.GallerySearchBar
import org.fossify.gallery.ui.GalleryTopActions

private const val HEADER_SLIDE_FRACTION = 0.25f

/** Empty-state content rendered when a browse destination has no visible items. */
data class RootEmptyState(
    val title: String,
    val body: String? = null,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

/**
 * The root browse composition. The media/folder recycler is hosted as a specialized surface,
 * while navigation, search, menus and the compact title row are Compose-owned.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    pagerSwipeEnabled: Boolean = true,
    selectionActive: Boolean = false,
    onDestinationPreview: (RootDestination) -> Unit = {},
    destinationTitle: (RootDestination) -> String = { title },
    destinationCountLabel: (RootDestination) -> String = { countLabel },
    destinationActions: (RootDestination) -> List<GalleryAction> = { actions },
    destinationEmptyState: (RootDestination) -> RootEmptyState? = {
        emptyTitle?.let { RootEmptyState(it, emptyBody, emptyActionLabel, onEmptyAction) }
    },
    gridContent: @Composable (RootDestination, Modifier, Dp, Dp) -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        val motion = MaterialTheme.motionScheme
        val destinations = remember(showImmich) { rootDestinations(showImmich) }
        val latestDestinations by rememberUpdatedState(destinations)
        val selectedPage = destinations.indexOf(selectedDestination).coerceAtLeast(0)
        // Keep pagerState in the same composition scope as HorizontalPager so pageCount and
        // page key/content lambdas never diverge across BoxWithConstraints subcomposition.
        val pagerState = rememberPagerState(initialPage = selectedPage) { latestDestinations.size }
        val scope = rememberCoroutineScope()
        val latestSelectedDestination by rememberUpdatedState(selectedDestination)
        val latestOnFolders by rememberUpdatedState(onFolders)
        val latestOnAllMedia by rememberUpdatedState(onAllMedia)
        val latestOnImmich by rememberUpdatedState(onImmich)
        val latestOnDestinationPreview by rememberUpdatedState(onDestinationPreview)

        fun notifyDestinationSelected(destination: RootDestination) {
            when (destination) {
                RootDestination.FOLDERS -> latestOnFolders()
                RootDestination.ALL_MEDIA -> latestOnAllMedia()
                RootDestination.IMMICH -> latestOnImmich()
            }
        }

        fun selectTab(destination: RootDestination) {
            val targetPage = latestDestinations.indexOf(destination)
            if (targetPage >= 0 && (targetPage != pagerState.currentPage || pagerState.isScrollInProgress)) {
                scope.launch {
                    pagerState.animateScrollToPage(
                        page = targetPage,
                        animationSpec = motion.defaultSpatialSpec(),
                    )
                }
            }
        }

        LaunchedEffect(selectedPage, showNavigation, searchActive) {
            if (showNavigation && !searchActive) {
                if (pagerState.currentPage != selectedPage && pagerState.targetPage != selectedPage) {
                    pagerState.animateScrollToPage(
                        page = selectedPage,
                        animationSpec = motion.defaultSpatialSpec(),
                    )
                }
            } else if (pagerState.currentPage != selectedPage) {
                pagerState.scrollToPage(selectedPage)
            }
        }

        LaunchedEffect(pagerState, showNavigation, searchActive) {
            if (!showNavigation || searchActive) return@LaunchedEffect
            snapshotFlow { pagerState.targetPage }
                .distinctUntilChanged()
                .collect { page ->
                    latestDestinations.getOrNull(page)?.let { latestOnDestinationPreview(it) }
                }
        }

        LaunchedEffect(pagerState, showNavigation, searchActive) {
            if (!showNavigation || searchActive) return@LaunchedEffect
            snapshotFlow { pagerState.settledPage }
                .distinctUntilChanged()
                .collect { page ->
                    val settledDestination = latestDestinations.getOrNull(page) ?: return@collect
                    if (settledDestination != latestSelectedDestination) {
                        notifyDestinationSelected(settledDestination)
                    }
                }
        }

        val activeDestination = if (showNavigation && !searchActive) {
            destinations.getOrElse(pagerState.targetPage) { selectedDestination }
        } else {
            selectedDestination
        }

        val short = maxHeight < 580.dp
        val density = LocalDensity.current
        val largeText = density.fontScale >= 1.3f
        val visibleActionCount = when {
            maxWidth < 360.dp && largeText -> 0
            maxWidth < 360.dp || largeText -> 1
            else -> 3
        }
        val showBrowseDock = showNavigation && !searchActive && !selectionActive
        var dockHeight by remember { mutableStateOf(0.dp) }
        var headerHeight by remember { mutableStateOf(0.dp) }
        val navigationBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val bottomClearance = if (showBrowseDock) dockHeight else navigationBarBottom
        // Reserve clear header space for the expressive title and floating action capsule
        // while letting the grid scroll edge-to-edge underneath the top gradient scrim.
        val rootTopInset = maxOf(
            statusBarTop + if (short) 66.dp else 76.dp,
            headerHeight + 8.dp,
        )

        Column(Modifier.fillMaxSize().imePadding()) {
            if (searchActive) {
                val activeEmptyState = destinationEmptyState(selectedDestination)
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
                            countLabel = destinationCountLabel(selectedDestination),
                            emptyTitle = activeEmptyState?.title,
                            emptyBody = activeEmptyState?.body,
                            emptyActionLabel = activeEmptyState?.actionLabel,
                            onEmptyAction = activeEmptyState?.onAction,
                            gridContent = { gridModifier, top, bottom ->
                                gridContent(selectedDestination, gridModifier, top, bottom)
                            },
                        )
                    },
                )
            } else if (showNavigation) {
                Box(Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        beyondViewportPageCount = (destinations.size - 1).coerceAtLeast(1),
                        userScrollEnabled = pagerSwipeEnabled,
                        flingBehavior = PagerDefaults.flingBehavior(
                            state = pagerState,
                            snapAnimationSpec = motion.defaultSpatialSpec(),
                        ),
                        key = { index -> rootPageKey(latestDestinations, index) },
                    ) { page ->
                        val destination = latestDestinations.getOrNull(page) ?: return@HorizontalPager
                        val tabEmptyState = destinationEmptyState(destination)
                        GridArea(
                            emptyTitle = tabEmptyState?.title,
                            emptyBody = tabEmptyState?.body,
                            emptyActionLabel = tabEmptyState?.actionLabel,
                            onEmptyAction = tabEmptyState?.onAction,
                            bottomClearance = bottomClearance,
                            topPadding = rootTopInset,
                            modifier = Modifier.fillMaxSize(),
                            gridContent = { gridModifier, top, bottom ->
                                gridContent(destination, gridModifier, top, bottom)
                            },
                        )
                    }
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
                        selectedDestination = activeDestination,
                        destinationTitle = destinationTitle,
                        destinationCountLabel = destinationCountLabel,
                        actions = destinationActions(activeDestination),
                        visibleActionCount = visibleActionCount,
                        short = short,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .onSizeChanged { headerHeight = with(density) { it.height.toDp() } },
                    )
                }
            } else {
                val activeEmptyState = destinationEmptyState(selectedDestination)
                CompactHeader(
                    title = destinationTitle(selectedDestination),
                    countLabel = destinationCountLabel(selectedDestination),
                    onNavigateUp = onNavigateUp,
                    actions = actions,
                    visibleActionCount = visibleActionCount,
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
                            countLabel = destinationCountLabel(selectedDestination),
                            emptyTitle = activeEmptyState?.title,
                            emptyBody = activeEmptyState?.body,
                            emptyActionLabel = activeEmptyState?.actionLabel,
                            onEmptyAction = activeEmptyState?.onAction,
                            gridContent = { gridModifier, top, bottom ->
                                gridContent(selectedDestination, gridModifier, top, bottom)
                            },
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
                        emptyTitle = activeEmptyState?.title,
                        emptyBody = activeEmptyState?.body,
                        emptyActionLabel = activeEmptyState?.actionLabel,
                        onEmptyAction = activeEmptyState?.onAction,
                        bottomClearance = bottomClearance,
                        topPadding = 4.dp,
                        modifier = Modifier.fillMaxSize(),
                        gridContent = { gridModifier, top, bottom ->
                            gridContent(selectedDestination, gridModifier, top, bottom)
                        },
                    )
                }
            }
        }

        if (showBrowseDock) {
            GalleryBottomNavigation(
                selectedDestination = activeDestination,
                onFolders = { selectTab(RootDestination.FOLDERS) },
                onAllMedia = { selectTab(RootDestination.ALL_MEDIA) },
                onSearch = { onSearchActiveChange(true) },
                showImmich = showImmich,
                onImmich = { selectTab(RootDestination.IMMICH) },
                onSizeChanged = { dockHeight = with(density) { it.height.toDp() } },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun AnimatedContentTransitionScope<RootDestination>.rootTabSlideTransition(
    motion: MotionScheme,
    slideFraction: Float = 1f,
): ContentTransform {
    if (initialState == targetState) {
        return EnterTransition.None togetherWith ExitTransition.None
    }
    val direction = when (rootTabSlideDirection(initialState, targetState)) {
        TabSlideDirection.TOWARD_START -> AnimatedContentTransitionScope.SlideDirection.Start
        TabSlideDirection.TOWARD_END -> AnimatedContentTransitionScope.SlideDirection.End
    }
    val spatialSpec = motion.defaultSpatialSpec<IntOffset>()
    val effectsSpec = motion.defaultEffectsSpec<Float>()
    val enter = slideIntoContainer(
        towards = direction,
        animationSpec = spatialSpec,
        initialOffset = { fullOffset -> (fullOffset * slideFraction).roundToInt() },
    ) + fadeIn(animationSpec = effectsSpec)
    val exit = slideOutOfContainer(
        towards = direction,
        animationSpec = spatialSpec,
        targetOffset = { fullOffset -> (fullOffset * slideFraction).roundToInt() },
    ) + fadeOut(animationSpec = effectsSpec)
    return (enter togetherWith exit).using(SizeTransform(clip = true))
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RootFloatingHeader(
    selectedDestination: RootDestination,
    destinationTitle: (RootDestination) -> String,
    destinationCountLabel: (RootDestination) -> String,
    actions: List<GalleryAction>,
    visibleActionCount: Int,
    short: Boolean,
    modifier: Modifier = Modifier,
) {
    val topActions = actions.filterNot { it.icon == Icons.Rounded.Search }
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 20.dp, end = 12.dp, top = if (short) 4.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AnimatedContent(
            targetState = selectedDestination,
            transitionSpec = {
                rootTabSlideTransition(
                    motion = motion,
                    slideFraction = HEADER_SLIDE_FRACTION,
                )
            },
            modifier = Modifier.weight(1f),
            label = "root-tab-header",
        ) { destination ->
            val headingTitle = destinationTitle(destination)
            val headingCount = destinationCountLabel(destination)
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = headingTitle,
                    style = if (short) {
                        MaterialTheme.typography.headlineSmallEmphasized
                    } else {
                        MaterialTheme.typography.headlineMediumEmphasized
                    },
                    color = colors.onSurface,
                    maxLines = if (visibleActionCount < 3) 2 else 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                if (headingCount.isNotEmpty()) {
                    Text(
                        text = headingCount,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
                    visibleActionCount = visibleActionCount,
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
    visibleActionCount: Int,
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
                maxLines = if (visibleActionCount < 3) 2 else 1,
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
        GalleryTopActions(actions = topActions, visibleActionCount = visibleActionCount)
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

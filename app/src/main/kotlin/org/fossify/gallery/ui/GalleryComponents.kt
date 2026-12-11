package org.fossify.gallery.ui

import android.content.res.Configuration
import android.widget.ImageView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExpandedFullScreenContainedSearchBar
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarArrangement
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberContainedSearchBarState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.bumptech.glide.Glide
import kotlinx.coroutines.launch
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.signature.ObjectKey
import org.fossify.gallery.ui.browse.RootDestination
import org.fossify.gallery.ui.theme.LocalGalleryPalette
import java.io.File

/**
 * Specialized media interop: decoded thumbnails/artwork stay on the existing Glide stack.
 * Compose owns the size, shape, clipping and surrounding composition.
 */
@Composable
fun GalleryImage(
    path: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    signature: String = path,
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = when (contentScale) {
                    ContentScale.Fit -> ImageView.ScaleType.FIT_CENTER
                    else -> ImageView.ScaleType.CENTER_CROP
                }
                this.contentDescription = contentDescription
            }
        },
        onRelease = { view ->
            Glide.with(appContext).clear(view)
        },
        update = { view ->
            view.contentDescription = contentDescription
            if (path.isNotEmpty()) {
                Glide.with(appContext)
                    .load(File(path))
                    .transform(CenterCrop())
                    .signature(ObjectKey(signature))
                    .into(view)
            } else {
                Glide.with(appContext).clear(view)
                view.setImageDrawable(null)
            }
        },
    )
}

/**
 * Contained, state-based Material 3 search. Results live inside the expanded contained
 * surface, so the grid and its empty state stay visible above the IME.
 */
@Composable
fun GallerySearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    active: Boolean,
    onActiveChange: (Boolean) -> Unit,
    hint: String,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    results: @Composable () -> Unit = {},
) {
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val state = rememberContainedSearchBarState(
        initialValue = if (active) SearchBarValue.Expanded else SearchBarValue.Collapsed,
    )
    val textState = rememberTextFieldState(query)
    val currentActive by rememberUpdatedState(active)
    val currentOnActiveChange by rememberUpdatedState(onActiveChange)
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    val resetQuery = {
        if (textState.text.isNotEmpty()) {
            textState.setTextAndPlaceCursorAtEnd("")
            currentOnQueryChange("")
        }
    }

    LaunchedEffect(textState) {
        snapshotFlow { textState.text.toString() }.collect { text ->
            currentOnQueryChange(text)
        }
    }
    LaunchedEffect(active) {
        val expanded = state.currentValue == SearchBarValue.Expanded
        if (active && !expanded) state.animateToExpanded()
        if (!active && expanded) state.animateToCollapsed()
        if (!active) focusManager.clearFocus()
    }
    LaunchedEffect(state) {
        var expanded = state.currentValue == SearchBarValue.Expanded
        snapshotFlow { state.currentValue }.collect { value ->
            val nowExpanded = value == SearchBarValue.Expanded
            if (expanded && !nowExpanded) resetQuery()
            expanded = nowExpanded
            if (nowExpanded != currentActive) currentOnActiveChange(nowExpanded)
        }
    }

    val inputField = @Composable {
        SearchBarDefaults.InputField(
            textFieldState = textState,
            searchBarState = state,
            onSearch = { onSearch() },
            placeholder = { Text(hint) },
            leadingIcon = {
                if (state.currentValue == SearchBarValue.Expanded) {
                    IconButton(onClick = {
                        scope.launch { state.animateToCollapsed() }
                    }) {
                        Icon(
                            Icons.Rounded.ArrowBack,
                            contentDescription = stringResource(org.fossify.commons.R.string.cancel),
                        )
                    }
                } else {
                    Icon(Icons.Rounded.Search, contentDescription = null)
                }
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = {
                        textState.setTextAndPlaceCursorAtEnd("")
                        onQueryChange("")
                    }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(org.fossify.commons.R.string.close),
                        )
                    }
                }
            },
        )
    }

    SearchBar(
        state = state,
        inputField = inputField,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    )
    val searchContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
    CompositionLocalProvider(
        // The expanded bar opens in its own dialog, which derives its system icon
        // appearance from LocalContentColor. This screen supplies none, so set a
        // container-correct color instead of the ambient default.
        LocalContentColor provides if (searchContainerColor.luminance() > 0.5f) Color.Black else Color.White,
    ) {
        ExpandedFullScreenContainedSearchBar(
            state = state,
            inputField = inputField,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .imePadding()
            ) {
                results()
            }
        }
    }
}

/**
 * A floating destination capsule and a separate circular Search button.
 * The dock keeps its size and icon placement when the Immich tab appears or disappears.
 */
@Composable
fun GalleryBottomNavigation(
    selectedDestination: RootDestination,
    onFolders: () -> Unit,
    onAllMedia: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
    showImmich: Boolean = false,
    onImmich: () -> Unit = {},
    onSizeChanged: (IntSize) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val config = LocalConfiguration.current
    val landscape = config.orientation == Configuration.ORIENTATION_LANDSCAPE
    val screenWidthDp = config.screenWidthDp
    val largeText = LocalDensity.current.fontScale >= 1.3f
    val useTopIconPosition = screenWidthDp < 440 || largeText
    val labelLines = if (largeText) 2 else 1
    val iconPosition = if (useTopIconPosition) {
        NavigationItemIconPosition.Top
    } else {
        NavigationItemIconPosition.Start
    }
    val pillHeight = if (useTopIconPosition) 64.dp else 56.dp
    val foldersSelected = selectedDestination == RootDestination.FOLDERS
    val allMediaSelected = selectedDestination == RootDestination.ALL_MEDIA
    val immichSelected = selectedDestination == RootDestination.IMMICH

    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime)
        .union(WindowInsets.displayCutout).only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    Box(
        modifier = modifier
            .fillMaxWidth()
            // Measure the whole dock, outer insets included, so the grid clears it fully.
            .onSizeChanged { onSizeChanged(it) }
            .windowInsetsPadding(bottomInsets)
            .padding(
                horizontal = if (screenWidthDp < 360) 12.dp else 24.dp,
                vertical = if (landscape) 4.dp else 8.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 396.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .widthIn(max = 328.dp)
                    .heightIn(min = pillHeight),
                shape = CircleShape,
                color = colors.surfaceContainerHigh,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.28f)),
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
            ) {
                ShortNavigationBar(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = pillHeight)
                        .padding(horizontal = 6.dp)
                        // Clock MainNavigation pattern: do not propagate a full-width minimum
                        // into the items, or only the first destination fits.
                        .wrapContentWidth(),
                    containerColor = Color.Transparent,
                    contentColor = colors.onSurface,
                    windowInsets = WindowInsets(0),
                    arrangement = ShortNavigationBarArrangement.EqualWeight,
                ) {
                    val navItemColors = ShortNavigationBarItemDefaults.colors(
                        selectedIconColor = colors.onPrimary,
                        selectedTextColorTopIconPosition = colors.onSurface,
                        selectedTextColorStartIconPosition = colors.onPrimary,
                        selectedIndicatorColor = colors.primary,
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant,
                    )
                    ShortNavigationBarItem(
                        selected = foldersSelected,
                        onClick = onFolders,
                        icon = {
                            Icon(
                                imageVector = if (foldersSelected) Icons.Rounded.Folder else Icons.Outlined.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        label = {
                            Text(
                                stringResource(org.fossify.gallery.R.string.browse_folders),
                                textAlign = TextAlign.Center,
                                softWrap = false,
                                minLines = labelLines,
                                maxLines = labelLines,
                                overflow = TextOverflow.Ellipsis,
                                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp),
                            )
                        },
                        iconPosition = iconPosition,
                        colors = navItemColors,
                    )
                    ShortNavigationBarItem(
                        selected = allMediaSelected,
                        onClick = onAllMedia,
                        icon = {
                            Icon(
                                imageVector = if (allMediaSelected) {
                                    Icons.Rounded.PhotoLibrary
                                } else {
                                    Icons.Outlined.PhotoLibrary
                                },
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        label = {
                            Text(
                                stringResource(org.fossify.gallery.R.string.browse_all_files),
                                textAlign = TextAlign.Center,
                                minLines = labelLines,
                                maxLines = labelLines,
                                overflow = TextOverflow.Ellipsis,
                                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp),
                            )
                        },
                        iconPosition = iconPosition,
                        colors = navItemColors,
                    )
                    if (showImmich) {
                        ShortNavigationBarItem(
                            selected = immichSelected,
                            onClick = onImmich,
                            icon = {
                                Icon(
                                    imageVector = if (immichSelected) Icons.Rounded.Cloud else Icons.Outlined.Cloud,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                            label = {
                                Text(
                                    stringResource(org.fossify.gallery.R.string.immich),
                                    textAlign = TextAlign.Center,
                                    softWrap = false,
                                    minLines = labelLines,
                                    maxLines = labelLines,
                                    overflow = TextOverflow.Ellipsis,
                                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp),
                                )
                            },
                            iconPosition = iconPosition,
                            colors = navItemColors,
                        )
                    }
                }
            }
            Surface(
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                color = colors.primaryContainer,
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.22f)),
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
            ) {
                FilledIconButton(
                    onClick = onSearch,
                    modifier = Modifier.fillMaxSize(),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = colors.onPrimaryContainer,
                    ),
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = stringResource(org.fossify.commons.R.string.search),
                    )
                }
            }
        }
    }
}

data class GalleryAction(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val enabled: Boolean = true,
    val active: Boolean = false,
    val onClick: () -> Unit,
)

/** Compact top-edge actions: no app lockup, only task actions. */
@Composable
fun GalleryTopActions(
    actions: List<GalleryAction>,
    visibleActionCount: Int,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val visible = actions.take(visibleActionCount)
    val overflow = actions.drop(visibleActionCount)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        leading?.invoke()
        visible.forEach { action ->
            if (action.active) {
                FilledTonalIconButton(
                    onClick = action.onClick,
                    enabled = action.enabled,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    Icon(action.icon, contentDescription = action.label)
                }
            } else {
                IconButton(onClick = action.onClick, enabled = action.enabled) {
                    Icon(action.icon, contentDescription = action.label, tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        if (overflow.isNotEmpty()) {
            Box {
                IconButton(onClick = { expanded = true }) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = stringResource(org.fossify.commons.R.string.more_options),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    overflow.forEach { action ->
                        val tint = if (action.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        DropdownMenuItem(
                            text = { Text(action.label, color = tint) },
                            leadingIcon = { Icon(action.icon, contentDescription = null, tint = tint) },
                            enabled = action.enabled,
                            onClick = {
                                expanded = false
                                action.onClick()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeading(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        trailing?.invoke()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GalleryEmptyState(
    title: String,
    body: String?,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            modifier = Modifier.size(88.dp),
            shape = MaterialShapes.Cookie9Sided.toShape(),
            color = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(38.dp),
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (!body.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onAction,
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

/** Expressive Material 3 connected segmented list corner geometry. */
fun connectedSegmentedShape(index: Int, count: Int): RoundedCornerShape {
    val outer = 22.dp
    val inner = 5.dp
    val top = if (index == 0) outer else inner
    val bottom = if (index == count - 1) outer else inner
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

/** Material 3 Expressive switch with a crisp check indicator inside the active thumb. */
@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        thumbContent = if (checked) {
            {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        } else {
            null
        },
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GalleryLoadingPanel(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        androidx.compose.material3.ContainedLoadingIndicator()
    }
}

/** Connected tonal group used by settings and folder managers. */
@Composable
fun TonalGroup(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
    ) {
        Column { content() }
    }
}

@Composable
fun TonalDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 20.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
    )
}

@Composable
fun GalleryDialogSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.widthIn(max = 560.dp),
        shape = RoundedCornerShape(30.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
    ) {
        content()
    }
}

/** Shared inset for content that scrolls above the floating bottom navigation. */
val GalleryNavClearance = 108.dp

@Composable
fun GalleryNavSpacer() {
    Spacer(Modifier.height(GalleryNavClearance))
}

@Composable
fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth().padding(top = 18.dp)) {
        SectionHeading(title, Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp))
        TonalGroup { content() }
    }
}

@Composable
fun SettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    value: String? = null,
    checked: Boolean? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    showDivider: Boolean = true,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                )
                if (!summary.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (value != null) {
                Spacer(Modifier.width(12.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (checked != null) {
                Spacer(Modifier.width(12.dp))
                androidx.compose.material3.Switch(
                    checked = checked,
                    onCheckedChange = null,
                    enabled = enabled,
                )
            }
        }
        if (showDivider) TonalDivider()
    }
}

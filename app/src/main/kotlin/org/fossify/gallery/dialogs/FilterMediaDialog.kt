package org.fossify.gallery.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.gallery.R
import org.fossify.gallery.extensions.AllMediaFolderOption
import org.fossify.gallery.extensions.config
import org.fossify.gallery.extensions.getAllMediaFilterableFolders
import org.fossify.gallery.extensions.getDistinctPath
import org.fossify.gallery.helpers.TYPE_GIFS
import org.fossify.gallery.helpers.TYPE_IMAGES
import org.fossify.gallery.helpers.TYPE_PORTRAITS
import org.fossify.gallery.helpers.TYPE_RAWS
import org.fossify.gallery.helpers.TYPE_SVGS
import org.fossify.gallery.helpers.TYPE_VIDEOS
import org.fossify.gallery.helpers.getDefaultFileFilter
import org.fossify.gallery.ui.GalleryImage
import org.fossify.gallery.ui.GalleryLoadingPanel

private enum class FilterDialogTab { FOLDERS, MEDIA_TYPES }

class FilterMediaDialog(
    val activity: BaseSimpleActivity,
    val showFolderFilter: Boolean = false,
    val callback: (result: Int) -> Unit,
) {
    init {
        val initialFilter = activity.config.filterMedia
        val initialFolderFilterEnabled = activity.config.allMediaFolderFilterEnabled
        val initialIncludedFolders = activity.config.allMediaIncludedFolders
        val initialIncludedDistinct = initialIncludedFolders.mapTo(HashSet()) { it.getDistinctPath() }

        activity.showGalleryComposeDialog { dismiss ->
            var filter by remember { mutableStateOf(initialFilter) }
            var selectedTab by remember {
                mutableStateOf(if (showFolderFilter) FilterDialogTab.FOLDERS else FilterDialogTab.MEDIA_TYPES)
            }
            var folders by remember { mutableStateOf<List<AllMediaFolderOption>?>(if (showFolderFilter) null else emptyList()) }
            var folderFilterEnabled by remember { mutableStateOf(initialFolderFilterEnabled) }
            var selectedDistinct by remember { mutableStateOf<Set<String>>(initialIncludedDistinct) }

            if (showFolderFilter) {
                LaunchedEffect(Unit) {
                    activity.getAllMediaFilterableFolders { loaded ->
                        activity.runOnUiThread {
                            folders = loaded
                            if (!folderFilterEnabled) {
                                selectedDistinct = loaded.mapTo(HashSet()) { it.distinctPath }
                            }
                        }
                    }
                }
            }

            fun toggleMediaType(type: Int, enabled: Boolean) {
                filter = if (enabled) filter or type else filter and type.inv()
            }

            val loadedFolders = folders
            val visibleSelectedCount = remember(loadedFolders, folderFilterEnabled, selectedDistinct) {
                if (loadedFolders == null) {
                    0
                } else if (!folderFilterEnabled) {
                    loadedFolders.size
                } else {
                    loadedFolders.count { selectedDistinct.contains(it.distinctPath) }
                }
            }
            val confirmEnabled = !showFolderFilter ||
                loadedFolders == null ||
                loadedFolders.isEmpty() ||
                !folderFilterEnabled ||
                visibleSelectedCount > 0

            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(R.string.filter_media),
                confirmEnabled = confirmEnabled,
                scrollable = !showFolderFilter,
                onConfirm = {
                    var result = filter
                    if (result == 0) {
                        result = getDefaultFileFilter()
                    }
                    val mediaFilterChanged = activity.config.filterMedia != result
                    if (mediaFilterChanged) {
                        activity.config.filterMedia = result
                    }

                    var folderFilterChanged = false
                    if (showFolderFilter && loadedFolders != null) {
                        val visibleDistinct = loadedFolders.mapTo(HashSet()) { it.distinctPath }
                        val preservedUnavailable = if (folderFilterEnabled) {
                            initialIncludedFolders.filter { !visibleDistinct.contains(it.getDistinctPath()) }
                        } else {
                            emptyList()
                        }
                        val newIncludedPaths = if (folderFilterEnabled) {
                            (loadedFolders
                                .filter { selectedDistinct.contains(it.distinctPath) }
                                .map { it.path } + preservedUnavailable).toHashSet()
                        } else {
                            emptySet()
                        }
                        val newIncludedDistinct = newIncludedPaths.mapTo(HashSet()) { it.getDistinctPath() }
                        folderFilterChanged = initialFolderFilterEnabled != folderFilterEnabled ||
                            (folderFilterEnabled && initialIncludedDistinct != newIncludedDistinct)
                        if (folderFilterChanged) {
                            activity.config.setAllMediaFolderFilter(folderFilterEnabled, newIncludedPaths)
                        }
                    }

                    if (mediaFilterChanged || folderFilterChanged) {
                        callback(result)
                    }
                    dismiss()
                },
                onDismissClick = dismiss,
            ) {
                if (showFolderFilter) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedTab == FilterDialogTab.FOLDERS,
                            onClick = { selectedTab = FilterDialogTab.FOLDERS },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        ) {
                            Text(
                                text = stringResource(R.string.filter_tab_folders),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        SegmentedButton(
                            selected = selectedTab == FilterDialogTab.MEDIA_TYPES,
                            onClick = { selectedTab = FilterDialogTab.MEDIA_TYPES },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        ) {
                            Text(
                                text = stringResource(R.string.filter_tab_media_types),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (selectedTab == FilterDialogTab.FOLDERS && showFolderFilter) {
                    FolderFilterContent(
                        folders = loadedFolders,
                        folderFilterEnabled = folderFilterEnabled,
                        selectedDistinct = selectedDistinct,
                        visibleSelectedCount = visibleSelectedCount,
                        onShowAll = {
                            folderFilterEnabled = false
                            selectedDistinct = loadedFolders.orEmpty().mapTo(HashSet()) { it.distinctPath }
                        },
                        onDeselectAll = {
                            folderFilterEnabled = true
                            selectedDistinct = emptySet()
                        },
                        onToggleFolder = { option, checked ->
                            val allDistinct = loadedFolders.orEmpty().mapTo(HashSet()) { it.distinctPath }
                            if (!folderFilterEnabled) {
                                if (!checked) {
                                    folderFilterEnabled = true
                                    selectedDistinct = allDistinct - option.distinctPath
                                }
                            } else {
                                selectedDistinct = if (checked) {
                                    selectedDistinct + option.distinctPath
                                } else {
                                    selectedDistinct - option.distinctPath
                                }
                            }
                        },
                        modifier = Modifier.weight(1f, fill = false),
                    )
                } else {
                    Column(
                        modifier = if (showFolderFilter) {
                            Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                        } else {
                            Modifier.fillMaxWidth()
                        },
                    ) {
                        MediaTypesSection(filter = filter, onToggle = ::toggleMediaType)
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaTypesSection(
    filter: Int,
    onToggle: (Int, Boolean) -> Unit,
) {
    DialogSection {
        DialogCheckRow(stringResource(R.string.images), filter and TYPE_IMAGES != 0) { onToggle(TYPE_IMAGES, it) }
        DialogCheckRow(stringResource(R.string.videos), filter and TYPE_VIDEOS != 0) { onToggle(TYPE_VIDEOS, it) }
        DialogCheckRow(stringResource(R.string.gifs), filter and TYPE_GIFS != 0) { onToggle(TYPE_GIFS, it) }
        DialogCheckRow(stringResource(R.string.raw_images), filter and TYPE_RAWS != 0) { onToggle(TYPE_RAWS, it) }
        DialogCheckRow(stringResource(R.string.svgs), filter and TYPE_SVGS != 0) { onToggle(TYPE_SVGS, it) }
        DialogCheckRow(stringResource(R.string.portraits), filter and TYPE_PORTRAITS != 0) { onToggle(TYPE_PORTRAITS, it) }
    }
}

@Composable
private fun FolderFilterContent(
    folders: List<AllMediaFolderOption>?,
    folderFilterEnabled: Boolean,
    selectedDistinct: Set<String>,
    visibleSelectedCount: Int,
    onShowAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onToggleFolder: (AllMediaFolderOption, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (folders == null) {
        GalleryLoadingPanel(modifier = Modifier.fillMaxWidth())
        return
    }
    if (folders.isEmpty()) {
        Text(
            text = stringResource(R.string.filter_folders_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
        )
        return
    }

    val statusText = when {
        !folderFilterEnabled -> stringResource(R.string.filter_folders_all_shown)
        visibleSelectedCount == 0 -> stringResource(R.string.filter_folders_select_at_least_one)
        else -> stringResource(R.string.filter_folders_selected_summary, visibleSelectedCount, folders.size)
    }
    val statusColor = if (folderFilterEnabled && visibleSelectedCount == 0) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = statusText,
            style = MaterialTheme.typography.bodySmall,
            color = statusColor,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (folderFilterEnabled) {
                TextButton(
                    onClick = onShowAll,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    Text(stringResource(R.string.filter_folders_show_all))
                }
            }
            if (!folderFilterEnabled || visibleSelectedCount > 0) {
                TextButton(
                    onClick = onDeselectAll,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp),
                ) {
                    Text(stringResource(R.string.filter_folders_deselect_all))
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp),
            ) {
                items(folders, key = { it.distinctPath }) { option ->
                    val checked = !folderFilterEnabled || selectedDistinct.contains(option.distinctPath)
                    FolderFilterRow(
                        option = option,
                        checked = checked,
                        onCheckedChange = { onToggleFolder(option, it) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderFilterRow(
    option: AllMediaFolderOption,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val subtitle = remember(option.parentLabel, option.mediaCount) {
        val countPart = if (option.mediaCount > 0) {
            context.resources.getQuantityString(
                org.fossify.commons.R.plurals.items,
                option.mediaCount,
                option.mediaCount,
            )
        } else {
            ""
        }
        when {
            countPart.isNotEmpty() && option.parentLabel.isNotEmpty() -> "$countPart · ${option.parentLabel}"
            countPart.isNotEmpty() -> countPart
            else -> option.parentLabel
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.width(10.dp))
        if (option.thumbnailPath.isNotEmpty()) {
            GalleryImage(
                path = option.thumbnailPath,
                contentDescription = null,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp)),
            )
        } else {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = option.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

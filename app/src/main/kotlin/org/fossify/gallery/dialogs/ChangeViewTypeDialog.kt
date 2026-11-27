package org.fossify.gallery.dialogs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.helpers.VIEW_TYPE_GRID
import org.fossify.commons.helpers.VIEW_TYPE_LIST
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.SHOW_ALL

class ChangeViewTypeDialog(val activity: BaseSimpleActivity, val fromFoldersView: Boolean, val path: String = "", val callback: () -> Unit) {
    private var config = activity.config
    private var pathToUse = if (path.isEmpty()) SHOW_ALL else path

    init {
        val initialViewType = if (fromFoldersView) {
            config.viewTypeFolders
        } else {
            config.getFolderViewType(pathToUse)
        }
        val initialGroupDirectSubfolders = config.groupDirectSubfolders
        val initialUseForThisFolder = config.hasCustomViewType(pathToUse)

        activity.showGalleryComposeDialog { dismiss ->
            var isGridView by remember { mutableStateOf(initialViewType == VIEW_TYPE_GRID) }
            var groupDirectSubfolders by remember { mutableStateOf(initialGroupDirectSubfolders) }
            var useForThisFolder by remember { mutableStateOf(initialUseForThisFolder) }

            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(org.fossify.commons.R.string.change_view_type),
                onConfirm = {
                    val viewType = if (isGridView) VIEW_TYPE_GRID else VIEW_TYPE_LIST
                    if (fromFoldersView) {
                        config.viewTypeFolders = viewType
                        config.groupDirectSubfolders = groupDirectSubfolders
                    } else {
                        if (useForThisFolder) {
                            config.saveFolderViewType(pathToUse, viewType)
                        } else {
                            config.removeFolderViewType(pathToUse)
                            config.viewTypeFiles = viewType
                        }
                    }
                    callback()
                    dismiss()
                },
                onDismissClick = dismiss,
            ) {
                DialogSection {
                    DialogRadioRow(stringResource(org.fossify.commons.R.string.grid), isGridView) { isGridView = true }
                    DialogRadioRow(stringResource(org.fossify.commons.R.string.list), !isGridView) { isGridView = false }
                }
                if (fromFoldersView) {
                    DialogSection {
                        DialogCheckRow(
                            label = stringResource(R.string.group_direct_subfolders),
                            checked = groupDirectSubfolders,
                            onCheckedChange = { groupDirectSubfolders = it },
                        )
                    }
                } else {
                    DialogSection {
                        DialogCheckRow(
                            label = stringResource(org.fossify.commons.R.string.use_for_this_folder),
                            checked = useForThisFolder,
                            onCheckedChange = { useForThisFolder = it },
                        )
                    }
                }
            }
        }
    }
}

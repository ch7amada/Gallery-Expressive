package org.fossify.gallery.dialogs

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.dialogs.FilePickerDialog
import org.fossify.commons.extensions.getDoesFilePathExist
import org.fossify.commons.extensions.getFilenameFromPath
import org.fossify.commons.extensions.humanizePath
import org.fossify.commons.extensions.internalStoragePath
import org.fossify.commons.extensions.isAValidFilename
import org.fossify.commons.extensions.toast
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config

class ExportFavoritesDialog(
    val activity: BaseSimpleActivity, val defaultFilename: String, val hidePath: Boolean,
    callback: (path: String, filename: String) -> Unit
) {
    init {
        val lastUsedFolder = activity.config.lastExportedFavoritesFolder
        val initialFolder = if (lastUsedFolder.isNotEmpty() && activity.getDoesFilePathExist(lastUsedFolder)) {
            lastUsedFolder
        } else {
            activity.internalStoragePath
        }

        activity.showGalleryComposeDialog { dismiss ->
            var folder by remember { mutableStateOf(initialFolder) }
            var filename by remember { mutableStateOf(defaultFilename.removeSuffix(".txt")) }

            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(R.string.export_favorite_paths),
                onConfirm = {
                    if (filename.isEmpty()) {
                        activity.toast(org.fossify.commons.R.string.filename_cannot_be_empty)
                    } else {
                        val newFilename = "$filename.txt"
                        val newPath = "${folder.trimEnd('/')}/$newFilename"
                        if (!newPath.getFilenameFromPath().isAValidFilename()) {
                            activity.toast(org.fossify.commons.R.string.filename_invalid_characters)
                        } else {
                            activity.config.lastExportedFavoritesFolder = folder
                            if (!hidePath && activity.getDoesFilePathExist(newPath)) {
                                val title = String.format(
                                    activity.getString(org.fossify.commons.R.string.file_already_exists_overwrite),
                                    newPath.getFilenameFromPath()
                                )
                                ConfirmationDialog(activity, title) {
                                    callback(newPath, newFilename)
                                    dismiss()
                                }
                            } else {
                                callback(newPath, newFilename)
                                dismiss()
                            }
                        }
                    }
                },
                onDismissClick = dismiss,
            ) {
                if (!hidePath) {
                    DialogSection {
                        DialogActionRow(
                            label = stringResource(org.fossify.commons.R.string.path),
                            value = activity.humanizePath(folder),
                            onClick = {
                                FilePickerDialog(activity, folder, false, showFAB = true) {
                                    folder = it
                                }
                            },
                        )
                    }
                }
                OutlinedTextField(
                    value = filename,
                    onValueChange = { filename = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(org.fossify.commons.R.string.filename_without_txt)) },
                    singleLine = true,
                )
            }
        }
    }
}

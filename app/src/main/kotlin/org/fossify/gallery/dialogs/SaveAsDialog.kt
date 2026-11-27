package org.fossify.gallery.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.dialogs.FilePickerDialog
import org.fossify.commons.extensions.getFilenameFromPath
import org.fossify.commons.extensions.getParentPath
import org.fossify.commons.extensions.getPicturesDirectoryPath
import org.fossify.commons.extensions.humanizePath
import org.fossify.commons.extensions.isAValidFilename
import org.fossify.commons.extensions.isInDownloadDir
import org.fossify.commons.extensions.isRestrictedWithSAFSdk30
import org.fossify.commons.extensions.toast
import org.fossify.gallery.extensions.ensureWritablePath

class SaveAsDialog(
    val activity: BaseSimpleActivity,
    val path: String,
    val appendFilename: Boolean,
    val cancelCallback: (() -> Unit)? = null,
    val callback: (savePath: String) -> Unit
) {
    init {
        val initialRealPath = path.getParentPath().run {
            if (activity.isRestrictedWithSAFSdk30(this) && !activity.isInDownloadDir(this)) {
                activity.getPicturesDirectoryPath(this)
            } else {
                this
            }
        }

        activity.showGalleryComposeDialog { dismiss ->
            val keyboard = LocalSoftwareKeyboardController.current
            var realPath by remember { mutableStateOf(initialRealPath) }
            var folderText by remember {
                mutableStateOf("${activity.humanizePath(initialRealPath).trimEnd('/')}/")
            }
            val fullName = path.getFilenameFromPath()
            val dotAt = fullName.lastIndexOf(".")
            var filename by remember {
                mutableStateOf(
                    (if (dotAt > 0) fullName.substring(0, dotAt) else fullName).let {
                        if (appendFilename) "${it}_1" else it
                    }
                )
            }
            var extension by remember {
                mutableStateOf(if (dotAt > 0) fullName.substring(dotAt + 1) else "")
            }
            val filenameFocus = remember { FocusRequester() }

            LaunchedEffect(Unit) {
                delay(180)
                filenameFocus.requestFocus()
            }

            fun dismissWithCancel() {
                dismiss()
                cancelCallback?.invoke()
            }

            ExpressiveDialog(
                onDismissRequest = ::dismissWithCancel,
                title = stringResource(org.fossify.commons.R.string.save_as),
                onConfirm = {
                    if (filename.isEmpty()) {
                        activity.toast(org.fossify.commons.R.string.filename_cannot_be_empty)
                    } else if (extension.isEmpty()) {
                        activity.toast(org.fossify.commons.R.string.extension_cannot_be_empty)
                    } else {
                        val newFilename = "$filename.$extension"
                        val newPath = "${realPath.trimEnd('/')}/$newFilename"
                        if (!newFilename.isAValidFilename()) {
                            activity.toast(org.fossify.commons.R.string.filename_invalid_characters)
                        } else {
                            activity.ensureWritablePath(
                                targetPath = newPath,
                                confirmOverwrite = true,
                                onCancel = cancelCallback
                            ) {
                                callback(newPath)
                                dismiss()
                            }
                        }
                    }
                },
                onDismissClick = ::dismissWithCancel,
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = folderText,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(org.fossify.commons.R.string.path)) },
                        singleLine = true,
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable {
                                keyboard?.hide()
                                FilePickerDialog(
                                    activity = activity,
                                    currPath = realPath,
                                    pickFile = false,
                                    showHidden = false,
                                    showFAB = true,
                                    canAddShowHiddenButton = true
                                ) {
                                    folderText = activity.humanizePath(it)
                                    realPath = it
                                }
                            }
                    )
                }
                OutlinedTextField(
                    value = filename,
                    onValueChange = { filename = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(filenameFocus),
                    label = { Text(stringResource(org.fossify.commons.R.string.filename)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = extension,
                    onValueChange = { extension = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(org.fossify.commons.R.string.extension)) },
                    singleLine = true,
                )
            }
        }
    }
}

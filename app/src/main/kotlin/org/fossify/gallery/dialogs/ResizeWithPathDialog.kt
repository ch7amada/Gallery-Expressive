package org.fossify.gallery.dialogs

import android.graphics.Point
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.dialogs.ConfirmationDialog
import org.fossify.commons.dialogs.FilePickerDialog
import org.fossify.commons.extensions.getDoesFilePathExist
import org.fossify.commons.extensions.getFilenameFromPath
import org.fossify.commons.extensions.getParentPath
import org.fossify.commons.extensions.humanizePath
import org.fossify.commons.extensions.isAValidFilename
import org.fossify.commons.extensions.toast
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config

class ResizeWithPathDialog(val activity: BaseSimpleActivity, val size: Point, val path: String, val callback: (newSize: Point, newPath: String) -> Unit) {
    init {
        activity.showGalleryComposeDialog { dismiss ->
            var realPath by remember { mutableStateOf(path.getParentPath()) }
            val originalWidth = size.x
            val originalHeight = size.y
            val ratio = originalWidth / originalHeight.toFloat()
            val fullName = path.getFilenameFromPath()
            val dotAt = fullName.lastIndexOf(".")

            var folderText by remember {
                mutableStateOf("${activity.humanizePath(realPath).trimEnd('/')}/")
            }
            var filename by remember {
                mutableStateOf(if (dotAt > 0) fullName.substring(0, dotAt) else fullName)
            }
            var extension by remember {
                mutableStateOf(if (dotAt > 0) fullName.substring(dotAt + 1) else "")
            }
            var width by remember { mutableStateOf(originalWidth.toString()) }
            var height by remember { mutableStateOf(originalHeight.toString()) }
            var widthFocused by remember { mutableStateOf(false) }
            var heightFocused by remember { mutableStateOf(false) }
            val widthFocus = remember { FocusRequester() }

            LaunchedEffect(Unit) {
                delay(180)
                widthFocus.requestFocus()
            }

            fun valueOf(text: String): Int = text.toIntOrNull() ?: 0

            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(org.fossify.commons.R.string.resize),
                onConfirm = {
                    val newWidth = valueOf(width)
                    val newHeight = valueOf(height)
                    if (newWidth <= 0 || newHeight <= 0) {
                        activity.toast(R.string.invalid_values)
                    } else if (filename.isEmpty()) {
                        activity.toast(org.fossify.commons.R.string.filename_cannot_be_empty)
                    } else if (extension.isEmpty()) {
                        activity.toast(org.fossify.commons.R.string.extension_cannot_be_empty)
                    } else {
                        val newFilename = "$filename.$extension"
                        val newPath = "${realPath.trimEnd('/')}/$newFilename"
                        if (!newFilename.isAValidFilename()) {
                            activity.toast(org.fossify.commons.R.string.filename_invalid_characters)
                        } else if (activity.getDoesFilePathExist(newPath)) {
                            val title = String.format(
                                activity.getString(org.fossify.commons.R.string.file_already_exists_overwrite),
                                newFilename
                            )
                            ConfirmationDialog(activity, title) {
                                callback(Point(newWidth, newHeight), newPath)
                                dismiss()
                            }
                        } else {
                            callback(Point(newWidth, newHeight), newPath)
                            dismiss()
                        }
                    }
                },
                onDismissClick = dismiss,
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = folderText,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(org.fossify.commons.R.string.folder)) },
                        singleLine = true,
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable {
                                FilePickerDialog(
                                    activity,
                                    realPath,
                                    false,
                                    activity.config.shouldShowHidden,
                                    true,
                                    true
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
                    modifier = Modifier.fillMaxWidth(),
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = width,
                        onValueChange = { raw ->
                            val digits = raw.filter(Char::isDigit).take(6)
                            if (widthFocused) {
                                var value = valueOf(digits)
                                var text = digits
                                if (value > originalWidth) {
                                    value = originalWidth
                                    text = originalWidth.toString()
                                }
                                width = text
                                height = (value / ratio).toInt().toString()
                            } else {
                                width = digits
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(widthFocus)
                            .onFocusChanged { widthFocused = it.isFocused },
                        label = { Text(stringResource(R.string.width)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Text(
                        text = ":",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = height,
                        onValueChange = { raw ->
                            val digits = raw.filter(Char::isDigit).take(6)
                            if (heightFocused) {
                                var value = valueOf(digits)
                                var text = digits
                                if (value > originalHeight) {
                                    value = originalHeight
                                    text = originalHeight.toString()
                                }
                                height = text
                                width = (value * ratio).toInt().toString()
                            } else {
                                height = digits
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { heightFocused = it.isFocused },
                        label = { Text(stringResource(R.string.height)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }
        }
    }
}

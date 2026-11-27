package org.fossify.gallery.dialogs

import android.graphics.Point
import androidx.compose.foundation.layout.Arrangement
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
import org.fossify.commons.extensions.toast
import org.fossify.gallery.R

class ResizeDialog(val activity: BaseSimpleActivity, val size: Point, val callback: (newSize: Point) -> Unit) {
    init {
        activity.showGalleryComposeDialog { dismiss ->
            val originalWidth = size.x
            val originalHeight = size.y
            val ratio = originalWidth / originalHeight.toFloat()
            var width by remember { mutableStateOf(originalWidth.toString()) }
            var height by remember { mutableStateOf(originalHeight.toString()) }
            var keepAspectRatio by remember { mutableStateOf(true) }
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
                title = stringResource(R.string.resize_and_save),
                onConfirm = {
                    val newWidth = valueOf(width)
                    val newHeight = valueOf(height)
                    if (newWidth <= 0 || newHeight <= 0) {
                        activity.toast(R.string.invalid_values)
                    } else {
                        callback(Point(newWidth, newHeight))
                        dismiss()
                    }
                },
                onDismissClick = dismiss,
            ) {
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
                                if (keepAspectRatio) {
                                    height = (value / ratio).toInt().toString()
                                }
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
                                if (keepAspectRatio) {
                                    width = (value * ratio).toInt().toString()
                                }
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
                DialogSection {
                    DialogCheckRow(
                        label = stringResource(R.string.keep_aspect_ratio),
                        checked = keepAspectRatio,
                        onCheckedChange = { keepAspectRatio = it },
                    )
                }
            }
        }
    }
}

package org.fossify.gallery.dialogs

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.gallery.R

class CustomAspectRatioDialog(
    val activity: BaseSimpleActivity, val defaultCustomAspectRatio: Pair<Float, Float>?, val callback: (aspectRatio: Pair<Float, Float>) -> Unit
) {
    init {
        activity.showGalleryComposeDialog { dismiss ->
            var width by remember {
                mutableStateOf(defaultCustomAspectRatio?.first?.toInt()?.toString() ?: "")
            }
            var height by remember {
                mutableStateOf(defaultCustomAspectRatio?.second?.toInt()?.toString() ?: "")
            }
            val widthFocus = remember { FocusRequester() }

            LaunchedEffect(Unit) {
                delay(180)
                widthFocus.requestFocus()
            }

            ExpressiveDialog(
                onDismissRequest = dismiss,
                onConfirm = {
                    val aspectRatio = Pair(width.toFloatOrNull() ?: 0f, height.toFloatOrNull() ?: 0f)
                    callback(aspectRatio)
                    dismiss()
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
                        onValueChange = { width = it.filter(Char::isDigit).take(6) },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(widthFocus),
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
                        onValueChange = { height = it.filter(Char::isDigit).take(6) },
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(R.string.height)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            }
        }
    }
}

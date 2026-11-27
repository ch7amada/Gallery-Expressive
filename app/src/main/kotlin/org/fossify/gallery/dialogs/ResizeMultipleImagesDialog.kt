package org.fossify.gallery.dialogs

import android.graphics.Point
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.extensions.getParentPath
import org.fossify.commons.extensions.showErrorToast
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.gallery.R
import org.fossify.gallery.extensions.ensureWriteAccess
import org.fossify.gallery.extensions.rescanPathsAndUpdateLastModified
import org.fossify.gallery.extensions.resizeImage
import java.io.File
import kotlin.math.roundToInt

private const val DEFAULT_RESIZE_FACTOR = "75"

class ResizeMultipleImagesDialog(
    private val activity: BaseSimpleActivity,
    private val imagePaths: List<String>,
    private val imageSizes: List<Point>,
    private val callback: () -> Unit
) {

    init {
        activity.showGalleryComposeDialog { dismiss ->
            var factorText by remember { mutableStateOf(DEFAULT_RESIZE_FACTOR) }
            var running by remember { mutableStateOf(false) }
            var progress by remember { mutableIntStateOf(0) }

            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(R.string.resize_multiple_images),
                properties = DialogProperties(
                    dismissOnBackPress = !running,
                    dismissOnClickOutside = !running,
                ),
                confirmEnabled = !running,
                dismissEnabled = !running,
                onConfirm = {
                    val value = factorText.toIntOrNull()
                    if (factorText.isEmpty() || value == null || value !in 10..90) {
                        activity.toast(R.string.resize_factor_error)
                    } else {
                        running = true
                        progress = 0
                        resizeImages(
                            value / 100f,
                            onProgress = { progress = it },
                            onFinished = {
                                dismiss()
                                callback.invoke()
                            },
                        )
                    }
                },
                onDismissClick = dismiss,
            ) {
                if (running) {
                    LinearProgressIndicator(
                        progress = { progress.toFloat() / imagePaths.size.coerceAtLeast(1) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                OutlinedTextField(
                    value = factorText,
                    onValueChange = { factorText = it.filter(Char::isDigit).take(2) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    enabled = !running,
                    label = { Text(stringResource(R.string.resize_factor)) },
                    suffix = { Text("%") },
                    supportingText = { Text(stringResource(R.string.resize_factor_info)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        }
    }

    private fun resizeImages(factor: Float, onProgress: (Int) -> Unit, onFinished: () -> Unit) {
        with(activity) {
            val newSizes = imageSizes.map {
                val width = (it.x * factor).roundToInt()
                val height = (it.y * factor).roundToInt()
                Point(width, height)
            }

            val parentPath = imagePaths.first().getParentPath()
            val pathsToRescan = arrayListOf<String>()
            val pathLastModifiedMap = mutableMapOf<String, Long>()

            ensureWriteAccess(parentPath) {
                ensureBackgroundThread {
                    for (i in imagePaths.indices) {
                        val path = imagePaths[i]
                        val size = newSizes[i]
                        val lastModified = File(path).lastModified()

                        try {
                            resizeImage(path, path, size) {
                                if (it) {
                                    pathsToRescan.add(path)
                                    pathLastModifiedMap[path] = lastModified
                                    runOnUiThread {
                                        onProgress(i + 1)
                                    }
                                }
                            }
                        } catch (e: OutOfMemoryError) {
                            toast(org.fossify.commons.R.string.out_of_memory_error)
                        } catch (e: Exception) {
                            showErrorToast(e)
                        }
                    }

                    val failureCount = imagePaths.size - pathsToRescan.size
                    if (failureCount > 0) {
                        toast(resources.getQuantityString(R.plurals.failed_to_resize_images, failureCount, failureCount))
                    } else {
                        toast(R.string.images_resized_successfully)
                    }

                    rescanPathsAndUpdateLastModified(pathsToRescan, pathLastModifiedMap) {
                        activity.runOnUiThread {
                            onFinished()
                        }
                    }
                }
            }
        }
    }
}

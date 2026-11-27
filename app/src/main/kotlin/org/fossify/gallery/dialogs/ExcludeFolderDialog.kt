package org.fossify.gallery.dialogs

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.extensions.getBasePath
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config

class ExcludeFolderDialog(val activity: BaseSimpleActivity, val selectedPaths: List<String>, val callback: () -> Unit) {
    private val alternativePaths = getAlternativePathsList()

    init {
        activity.showGalleryComposeDialog { dismiss ->
            var selectedIndex by remember { mutableIntStateOf(0) }

            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(org.fossify.commons.R.string.exclude),
                onConfirm = {
                    val path = if (alternativePaths.isEmpty()) selectedPaths[0] else alternativePaths[selectedIndex]
                    activity.config.addExcludedFolder(path)
                    callback()
                    dismiss()
                },
                onDismissClick = dismiss,
            ) {
                Text(
                    text = stringResource(R.string.exclude_folder_description),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (alternativePaths.size > 1) {
                    Text(
                        text = stringResource(R.string.exclude_folder_parent),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    DialogSection {
                        alternativePaths.forEachIndexed { index, path ->
                            DialogRadioRow(
                                label = path,
                                selected = selectedIndex == index,
                                onSelect = { selectedIndex = index },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun getAlternativePathsList(): List<String> {
        val pathsList = ArrayList<String>()
        if (selectedPaths.size > 1)
            return pathsList

        val path = selectedPaths[0]
        var basePath = path.getBasePath(activity)
        val relativePath = path.substring(basePath.length)
        val parts = relativePath.split("/").filter(String::isNotEmpty)
        if (parts.isEmpty())
            return pathsList

        pathsList.add(basePath)
        if (basePath == "/")
            basePath = ""

        for (part in parts) {
            basePath += "/$part"
            pathsList.add(basePath)
        }

        return pathsList.reversed()
    }
}

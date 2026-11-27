package org.fossify.gallery.activities

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.fossify.commons.dialogs.FilePickerDialog
import org.fossify.commons.extensions.internalStoragePath
import org.fossify.commons.extensions.isExternalStorageManager
import org.fossify.commons.interfaces.RefreshRecyclerViewListener
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config
import org.fossify.gallery.ui.folders.ManageFoldersScreen
import org.fossify.gallery.ui.theme.GalleryExpressiveTheme

class ExcludedFoldersActivity : SimpleActivity(), RefreshRecyclerViewListener {

    private var folders by mutableStateOf<List<String>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        updateFolders()
        setContent {
            GalleryExpressiveTheme {
                ManageFoldersScreen(
                    title = getString(org.fossify.commons.R.string.excluded_folders),
                    subtitle = getString(org.fossify.commons.R.string.manage_excluded_folders),
                    folders = folders,
                    emptyTitle = getString(R.string.excluded_activity_placeholder).substringBefore("\n"),
                    emptyBody = null,
                    addLabel = getString(R.string.add_folder),
                    onBack = { finish() },
                    onAdd = { addFolder() },
                    onRemove = { path ->
                        config.removeExcludedFolder(path)
                        updateFolders()
                    },
                )
            }
        }
    }

    override fun refreshItems() = updateFolders()

    private fun updateFolders() {
        folders = config.excludedFolders.toList().sorted()
    }

    private fun addFolder() {
        FilePickerDialog(
            activity = this,
            internalStoragePath,
            pickFile = false,
            config.shouldShowHidden,
            showFAB = false,
            canAddShowHiddenButton = true,
            enforceStorageRestrictions = false,
        ) {
            config.lastFilepickerPath = it
            config.addExcludedFolder(it)
            updateFolders()
        }
    }
}

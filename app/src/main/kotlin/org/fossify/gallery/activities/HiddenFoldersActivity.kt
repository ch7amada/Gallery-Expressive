package org.fossify.gallery.activities

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.fossify.commons.dialogs.FilePickerDialog
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.extensions.isPathOnSD
import org.fossify.commons.interfaces.RefreshRecyclerViewListener
import org.fossify.gallery.R
import org.fossify.gallery.extensions.addNoMedia
import org.fossify.gallery.extensions.config
import org.fossify.gallery.extensions.getNoMediaFolders
import org.fossify.gallery.extensions.removeNoMedia
import org.fossify.gallery.ui.folders.ManageFoldersScreen
import org.fossify.gallery.ui.theme.GalleryExpressiveTheme

class HiddenFoldersActivity : SimpleActivity(), RefreshRecyclerViewListener {

    private var folders by mutableStateOf<List<String>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        updateFolders()
        setContent {
            GalleryExpressiveTheme {
                ManageFoldersScreen(
                    title = getString(R.string.hidden_folders),
                    subtitle = getString(R.string.manage_hidden_folders),
                    folders = folders,
                    emptyTitle = getString(R.string.hidden_folders_placeholder),
                    emptyBody = null,
                    addLabel = getString(R.string.add_folder),
                    onBack = { finish() },
                    onAdd = { addFolder() },
                    onRemove = { path -> removeFolder(path) },
                )
            }
        }
    }

    override fun refreshItems() = updateFolders()

    private fun updateFolders() {
        getNoMediaFolders {
            folders = it.sorted()
        }
    }

    private fun removeFolder(path: String) {
        if (isPathOnSD(path)) {
            handleSAFDialog(path) {
                if (it) {
                    removeNoMedia(path)
                    updateFolders()
                }
            }
        } else {
            removeNoMedia(path)
            updateFolders()
        }
    }

    private fun addFolder() {
        FilePickerDialog(this, config.lastFilepickerPath, false, config.shouldShowHidden, false, true) {
            config.lastFilepickerPath = it
            ensureBackgroundThread {
                addNoMedia(it) {
                    updateFolders()
                }
            }
        }
    }
}

package org.fossify.gallery.activities

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.interfaces.RefreshRecyclerViewListener
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config
import org.fossify.gallery.ui.folders.ManageFoldersScreen
import org.fossify.gallery.ui.theme.GalleryExpressiveTheme

class IncludedFoldersActivity : SimpleActivity(), RefreshRecyclerViewListener {

    private var folders by mutableStateOf<List<String>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        updateFolders()
        setContent {
            GalleryExpressiveTheme {
                ManageFoldersScreen(
                    title = getString(R.string.include_folders),
                    subtitle = getString(R.string.manage_included_folders),
                    folders = folders,
                    emptyTitle = getString(R.string.included_activity_placeholder),
                    emptyBody = null,
                    addLabel = getString(R.string.add_folder),
                    onBack = { finish() },
                    onAdd = { addFolder() },
                    onRemove = { path ->
                        config.removeIncludedFolder(path)
                        updateFolders()
                    },
                )
            }
        }
    }

    override fun refreshItems() = updateFolders()

    private fun updateFolders() {
        folders = config.includedFolders.toList().sorted()
    }

    private fun addFolder() {
        showAddIncludedFolderDialog {
            updateFolders()
        }
    }
}

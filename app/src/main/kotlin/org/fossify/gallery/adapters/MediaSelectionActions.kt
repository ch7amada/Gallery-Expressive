package org.fossify.gallery.adapters

import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.view.Menu
import android.widget.Toast
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.dialogs.PropertiesDialog
import org.fossify.commons.dialogs.RenameDialog
import org.fossify.commons.dialogs.RenameItemDialog
import org.fossify.commons.extensions.convertToBitmap
import org.fossify.commons.extensions.formatSize
import org.fossify.commons.extensions.getFilenameFromPath
import org.fossify.commons.extensions.getFormattedDuration
import org.fossify.commons.extensions.getParentPath
import org.fossify.commons.extensions.handleDeletePasswordProtection
import org.fossify.commons.extensions.internalStoragePath
import org.fossify.commons.extensions.isAStorageRootFolder
import org.fossify.commons.extensions.isAccessibleWithSAFSdk30
import org.fossify.commons.extensions.isExternalStorageManager
import org.fossify.commons.extensions.isImageFast
import org.fossify.commons.extensions.isRestrictedWithSAFSdk30
import org.fossify.commons.extensions.needsStupidWritePermissions
import org.fossify.commons.extensions.recycleBinPath
import org.fossify.commons.extensions.rescanPaths
import org.fossify.commons.extensions.toast
import org.fossify.commons.helpers.FAVORITES
import org.fossify.commons.helpers.ensureBackgroundThread
import org.fossify.commons.helpers.isRPlus
import org.fossify.commons.helpers.sumByLong
import org.fossify.commons.models.FileDirItem
import org.fossify.gallery.R
import org.fossify.gallery.activities.ViewPagerActivity
import org.fossify.gallery.dialogs.DeleteWithRememberDialog
import org.fossify.gallery.extensions.config
import org.fossify.gallery.extensions.fixDateTaken
import org.fossify.gallery.extensions.getShortcutImage
import org.fossify.gallery.extensions.handleMediaManagementPrompt
import org.fossify.gallery.extensions.launchResizeImageDialog
import org.fossify.gallery.extensions.launchResizeMultipleImagesDialog
import org.fossify.gallery.extensions.openEditor
import org.fossify.gallery.extensions.openPath
import org.fossify.gallery.extensions.rescanFolderMedia
import org.fossify.gallery.extensions.restoreRecycleBinPaths
import org.fossify.gallery.extensions.saveRotatedImageToFile
import org.fossify.gallery.extensions.setAs
import org.fossify.gallery.extensions.shareMediaPaths
import org.fossify.gallery.extensions.shareMediumPath
import org.fossify.gallery.extensions.showRestoreConfirmationDialog
import org.fossify.gallery.extensions.toggleFileVisibility
import org.fossify.gallery.extensions.tryCopyMoveFilesTo
import org.fossify.gallery.extensions.updateDBMediaPath
import org.fossify.gallery.extensions.updateFavorite
import org.fossify.gallery.extensions.updateFavoritePaths
import org.fossify.gallery.helpers.PATH
import org.fossify.gallery.helpers.RECYCLE_BIN
import org.fossify.gallery.helpers.SHOW_ALL
import org.fossify.gallery.helpers.SHOW_FAVORITES
import org.fossify.gallery.helpers.SHOW_RECYCLE_BIN
import org.fossify.gallery.interfaces.MediaOperationsListener
import org.fossify.gallery.models.Medium
import org.fossify.gallery.models.ThumbnailItem

/**
 * Media selection operations shared by the Compose browse grids and the legacy adapter.
 * It only owns action/menu logic; the caller owns selection, ordering and item rendering.
 */
class MediaSelectionActions(
    private val activity: BaseSimpleActivity,
    private val listener: MediaOperationsListener?,
    private val isAGetIntent: Boolean,
    private val allowMultiplePicks: Boolean,
    private val path: String,
    private val selectedItemsProvider: () -> ArrayList<Medium>,
    private val remainingMediaProvider: (() -> ArrayList<ThumbnailItem>)? = null,
    private val onMediaDeleted: ((ArrayList<Medium>) -> Unit)? = null,
    private val onSelectAll: () -> Unit,
    private val finishSelection: () -> Unit,
) {
    private val config = activity.config

    fun prepareMenu(menu: Menu, selectedItems: ArrayList<Medium>) {
        if (selectedItems.isEmpty()) {
            return
        }

        val isOneItemSelected = selectedItems.size == 1
        val selectedPaths = selectedItems.map { it.path } as ArrayList<String>
        val isInRecycleBin = selectedItems.firstOrNull()?.getIsInRecycleBin() == true
        menu.apply {
            findItem(R.id.cab_rename).isVisible = !isInRecycleBin
            findItem(R.id.cab_add_to_favorites).isVisible = !isInRecycleBin
            findItem(R.id.cab_fix_date_taken).isVisible = !isInRecycleBin
            findItem(R.id.cab_move_to).isVisible = !isInRecycleBin
            findItem(R.id.cab_open_with).isVisible = isOneItemSelected
            findItem(R.id.cab_edit).isVisible = isOneItemSelected
            findItem(R.id.cab_set_as).isVisible = isOneItemSelected
            findItem(R.id.cab_resize).isVisible = canResize(selectedItems)
            findItem(R.id.cab_confirm_selection).isVisible = isAGetIntent && allowMultiplePicks && selectedItems.isNotEmpty()
            findItem(R.id.cab_restore_recycle_bin_files).isVisible = selectedPaths.all { it.startsWith(activity.recycleBinPath) }
            findItem(R.id.cab_create_shortcut).isVisible = isOneItemSelected

            checkHideBtnVisibility(this, selectedItems)
            checkFavoriteBtnVisibility(this, selectedItems)
        }
    }

    fun actionItemPressed(id: Int, selectedItems: ArrayList<Medium>) {
        if (selectedItems.isEmpty()) {
            return
        }

        when (id) {
            R.id.cab_confirm_selection -> confirmSelection(selectedItems)
            R.id.cab_properties -> showProperties(selectedItems)
            R.id.cab_rename -> checkMediaManagementAndRename(selectedItems)
            R.id.cab_edit -> editFile(selectedItems)
            R.id.cab_hide -> toggleFileVisibility(selectedItems, true)
            R.id.cab_unhide -> toggleFileVisibility(selectedItems, false)
            R.id.cab_add_to_favorites -> toggleFavorites(selectedItems, true)
            R.id.cab_remove_from_favorites -> toggleFavorites(selectedItems, false)
            R.id.cab_restore_recycle_bin_files -> restoreFiles(selectedItems)
            R.id.cab_share -> shareMedia(selectedItems)
            R.id.cab_rotate_right -> rotateSelection(selectedItems, 90)
            R.id.cab_rotate_left -> rotateSelection(selectedItems, 270)
            R.id.cab_rotate_one_eighty -> rotateSelection(selectedItems, 180)
            R.id.cab_copy_to -> checkMediaManagementAndCopy(selectedItems, true)
            R.id.cab_move_to -> moveFilesTo(selectedItems)
            R.id.cab_create_shortcut -> createShortcut(selectedItems)
            R.id.cab_select_all -> onSelectAll()
            R.id.cab_open_with -> openPath(selectedItems)
            R.id.cab_fix_date_taken -> fixDateTaken(selectedItems)
            R.id.cab_set_as -> setAs(selectedItems)
            R.id.cab_resize -> resize(selectedItems)
            R.id.cab_delete -> checkDeleteConfirmation(selectedItems)
        }
    }

    private fun checkHideBtnVisibility(menu: Menu, selectedItems: ArrayList<Medium>) {
        val isInRecycleBin = selectedItems.firstOrNull()?.getIsInRecycleBin() == true
        menu.findItem(R.id.cab_hide).isVisible = (!isRPlus() || isExternalStorageManager()) && !isInRecycleBin && selectedItems.any { !it.isHidden() }
        menu.findItem(R.id.cab_unhide).isVisible = (!isRPlus() || isExternalStorageManager()) && !isInRecycleBin && selectedItems.any { it.isHidden() }
    }

    private fun checkFavoriteBtnVisibility(menu: Menu, selectedItems: ArrayList<Medium>) {
        menu.findItem(R.id.cab_add_to_favorites).isVisible = selectedItems.none { it.getIsInRecycleBin() } && selectedItems.any { !it.isFavorite }
        menu.findItem(R.id.cab_remove_from_favorites).isVisible = selectedItems.none { it.getIsInRecycleBin() } && selectedItems.any { it.isFavorite }
    }

    private fun confirmSelection(selectedItems: ArrayList<Medium>) {
        listener?.selectedPaths(selectedItems.map { it.path } as ArrayList<String>)
    }

    private fun showProperties(selectedItems: ArrayList<Medium>) {
        if (selectedItems.size <= 1) {
            val path = selectedItems.firstOrNull()?.path ?: return
            PropertiesDialog(activity, path, config.shouldShowHidden)
        } else {
            val paths = selectedItems.map { it.path } as ArrayList<String>
            PropertiesDialog(activity, paths, config.shouldShowHidden)
        }
    }

    private fun checkMediaManagementAndRename(selectedItems: ArrayList<Medium>) {
        activity.handleMediaManagementPrompt {
            renameFile(selectedItems)
        }
    }

    private fun renameFile(selectedItems: ArrayList<Medium>) {
        val firstPath = selectedItems.firstOrNull()?.path ?: return

        val isSDOrOtgRootFolder = activity.isAStorageRootFolder(firstPath.getParentPath()) && !firstPath.startsWith(activity.internalStoragePath)
        if (isRPlus() && isSDOrOtgRootFolder && !isExternalStorageManager()) {
            activity.toast(org.fossify.commons.R.string.rename_in_sd_card_system_restriction, Toast.LENGTH_LONG)
            finishSelection()
            return
        }

        if (selectedItems.size == 1) {
            RenameItemDialog(activity, firstPath) {
                ensureBackgroundThread {
                    activity.updateDBMediaPath(firstPath, it)

                    activity.runOnUiThread {
                        listener?.refreshItems()
                        finishSelection()
                    }
                }
            }
        } else {
            RenameDialog(activity, selectedItems.map { it.path } as ArrayList<String>, true) {
                listener?.refreshItems()
                finishSelection()
            }
        }
    }

    private fun editFile(selectedItems: ArrayList<Medium>) {
        val path = selectedItems.firstOrNull()?.path ?: return
        activity.openEditor(path)
    }

    private fun openPath(selectedItems: ArrayList<Medium>) {
        val path = selectedItems.firstOrNull()?.path ?: return
        activity.openPath(path, true)
    }

    private fun setAs(selectedItems: ArrayList<Medium>) {
        val path = selectedItems.firstOrNull()?.path ?: return
        activity.setAs(path)
    }

    private fun resize(selectedItems: ArrayList<Medium>) {
        val paths = selectedItems.filter { it.isImage() }.map { it.path }
        if (selectedItems.size == 1) {
            val path = paths.first()
            activity.launchResizeImageDialog(path) {
                finishSelection()
                listener?.refreshItems()
            }
        } else {
            activity.launchResizeMultipleImagesDialog(paths) {
                finishSelection()
                listener?.refreshItems()
            }
        }
    }

    private fun canResize(selectedItems: ArrayList<Medium>): Boolean {
        val selectionContainsImages = selectedItems.any { it.isImage() }
        if (!selectionContainsImages) {
            return false
        }

        val parentPath = selectedItems.first { it.isImage() }.parentPath
        val isCommonParent = selectedItems.all { parentPath == it.parentPath }
        val isRestrictedDir = activity.isRestrictedWithSAFSdk30(parentPath)
        return isExternalStorageManager() || (isCommonParent && !isRestrictedDir)
    }

    private fun toggleFileVisibility(selectedItems: ArrayList<Medium>, hide: Boolean) {
        ensureBackgroundThread {
            selectedItems.forEach {
                activity.toggleFileVisibility(it.path, hide)
            }
            activity.runOnUiThread {
                listener?.refreshItems()
                finishSelection()
            }
        }
    }

    private fun toggleFavorites(selectedItems: ArrayList<Medium>, add: Boolean) {
        ensureBackgroundThread {
            selectedItems.forEach {
                it.isFavorite = add
                activity.updateFavorite(it.path, add)
            }
            activity.runOnUiThread {
                listener?.refreshItems()
                finishSelection()
            }
        }
    }

    private fun restoreFiles(selectedItems: ArrayList<Medium>) {
        val paths = selectedItems.map { it.path } as ArrayList<String>
        if (paths.size > 1) {
            activity.showRestoreConfirmationDialog(paths.size) {
                doRestoreFiles(paths)
            }
        } else {
            doRestoreFiles(paths)
        }
    }

    private fun doRestoreFiles(paths: ArrayList<String>) {
        activity.restoreRecycleBinPaths(paths) {
            listener?.refreshItems()
            finishSelection()
        }
    }

    private fun shareMedia(selectedItems: ArrayList<Medium>) {
        if (selectedItems.size == 1) {
            activity.shareMediumPath(selectedItems.first().path)
        } else if (selectedItems.size > 1) {
            activity.shareMediaPaths(selectedItems.map { it.path } as ArrayList<String>)
        }
    }

    private fun handleRotate(paths: List<String>, degrees: Int) {
        var fileCnt = paths.size
        val rotatedImagePaths = ArrayList<String>()
        activity.toast(org.fossify.commons.R.string.saving)
        ensureBackgroundThread {
            paths.forEach {
                rotatedImagePaths.add(it)
                activity.saveRotatedImageToFile(it, it, degrees, true) {
                    fileCnt--
                    if (fileCnt == 0) {
                        activity.runOnUiThread {
                            listener?.refreshItems()
                            finishSelection()
                        }
                    }
                }
            }
        }
    }

    private fun rotateSelection(selectedItems: ArrayList<Medium>, degrees: Int) {
        val paths = selectedItems.map { it.path }.filter { it.isImageFast() }

        if (paths.any { activity.needsStupidWritePermissions(it) }) {
            activity.handleSAFDialog(paths.first { activity.needsStupidWritePermissions(it) }) {
                if (it) {
                    handleRotate(paths, degrees)
                }
            }
        } else {
            handleRotate(paths, degrees)
        }
    }

    private fun moveFilesTo(selectedItems: ArrayList<Medium>) {
        activity.handleDeletePasswordProtection {
            checkMediaManagementAndCopy(selectedItems, false)
        }
    }

    private fun checkMediaManagementAndCopy(selectedItems: ArrayList<Medium>, isCopyOperation: Boolean) {
        activity.handleMediaManagementPrompt {
            copyMoveTo(selectedItems, isCopyOperation)
        }
    }

    private fun copyMoveTo(selectedItems: ArrayList<Medium>, isCopyOperation: Boolean) {
        val paths = selectedItems.map { it.path } as ArrayList<String>

        val recycleBinPath = activity.recycleBinPath
        val fileDirItems = paths.asSequence().filter { isCopyOperation || !it.startsWith(recycleBinPath) }.map {
            FileDirItem(it, it.getFilenameFromPath())
        }.toMutableList() as ArrayList

        if (!isCopyOperation && paths.any { it.startsWith(recycleBinPath) }) {
            activity.toast(org.fossify.commons.R.string.moving_recycle_bin_items_disabled, Toast.LENGTH_LONG)
        }

        if (fileDirItems.isEmpty()) {
            return
        }

        activity.tryCopyMoveFilesTo(fileDirItems, isCopyOperation) {
            val destinationPath = it
            config.tempFolderPath = ""
            activity.applicationContext.rescanFolderMedia(destinationPath)
            activity.applicationContext.rescanFolderMedia(fileDirItems.first().getParentPath())

            val newPaths = fileDirItems.map { "$destinationPath/${it.name}" }.toMutableList() as ArrayList<String>
            activity.rescanPaths(newPaths) {
                activity.fixDateTaken(newPaths, false)
            }

            if (!isCopyOperation) {
                listener?.refreshItems()
                activity.updateFavoritePaths(fileDirItems, destinationPath)
            }
        }
    }

    private fun createShortcut(selectedItems: ArrayList<Medium>) {
        val manager = activity.getSystemService(ShortcutManager::class.java)
        if (manager.isRequestPinShortcutSupported) {
            val path = selectedItems.first().path
            val drawable = activity.resources.getDrawable(R.drawable.shortcut_image).mutate()
            activity.getShortcutImage(path, drawable) {
                val intent = Intent(activity, ViewPagerActivity::class.java).apply {
                    putExtra(PATH, path)
                    putExtra(SHOW_ALL, config.showAll)
                    putExtra(SHOW_FAVORITES, path == FAVORITES)
                    putExtra(SHOW_RECYCLE_BIN, path == RECYCLE_BIN)
                    action = Intent.ACTION_VIEW
                    flags = flags or Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }

                val shortcut = ShortcutInfo.Builder(activity, path)
                    .setShortLabel(path.getFilenameFromPath())
                    .setIcon(Icon.createWithBitmap(drawable.convertToBitmap()))
                    .setIntent(intent)
                    .build()

                manager.requestPinShortcut(shortcut, null)
            }
        }
    }

    private fun fixDateTaken(selectedItems: ArrayList<Medium>) {
        ensureBackgroundThread {
            activity.fixDateTaken(selectedItems.map { it.path } as ArrayList<String>, true) {
                listener?.refreshItems()
                finishSelection()
            }
        }
    }

    private fun checkDeleteConfirmation(selectedItems: ArrayList<Medium>) {
        activity.handleMediaManagementPrompt {
            if (config.isDeletePasswordProtectionOn) {
                activity.handleDeletePasswordProtection {
                    deleteFiles(selectedItems, config.tempSkipRecycleBin)
                }
            } else if (config.tempSkipDeleteConfirmation || config.skipDeleteConfirmation) {
                deleteFiles(selectedItems, config.tempSkipRecycleBin)
            } else {
                askConfirmDelete(selectedItems)
            }
        }
    }

    private fun askConfirmDelete(selectedItems: ArrayList<Medium>) {
        val itemsCnt = selectedItems.size
        val firstPath = selectedItems.first().path
        val fileDirItem = selectedItems.first().toFileDirItem()
        val size = fileDirItem.getProperSize(activity, countHidden = true).formatSize()
        val itemsAndSize = if (itemsCnt == 1) {
            fileDirItem.mediaStoreId = selectedItems.first().mediaStoreId
            "\"${firstPath.getFilenameFromPath()}\" ($size)"
        } else {
            val fileDirItems = ArrayList<FileDirItem>(selectedItems.size)
            selectedItems.forEach { medium ->
                val curFileDirItem = medium.toFileDirItem()
                fileDirItems.add(curFileDirItem)
            }
            val fileSize = fileDirItems.sumByLong { it.getProperSize(activity, countHidden = true) }.formatSize()
            val deleteItemsString = activity.resources.getQuantityString(org.fossify.commons.R.plurals.delete_items, itemsCnt, itemsCnt)
            "$deleteItemsString ($fileSize)"
        }

        val isRecycleBin = firstPath.startsWith(activity.recycleBinPath)
        val baseString =
            if (config.useRecycleBin && !config.tempSkipRecycleBin && !isRecycleBin) org.fossify.commons.R.string.move_to_recycle_bin_confirmation else org.fossify.commons.R.string.deletion_confirmation
        val question = String.format(activity.resources.getString(baseString), itemsAndSize)
        val showSkipRecycleBinOption = config.useRecycleBin && !isRecycleBin

        DeleteWithRememberDialog(activity, question, showSkipRecycleBinOption) { remember, skipRecycleBin ->
            config.tempSkipDeleteConfirmation = remember

            if (remember) {
                config.tempSkipRecycleBin = skipRecycleBin
            }

            deleteFiles(selectedItems, skipRecycleBin)
        }
    }

    private fun deleteFiles(selectedItems: ArrayList<Medium>, skipRecycleBin: Boolean) {
        if (selectedItems.isEmpty()) {
            return
        }

        val selectedPaths = selectedItems.map { it.path } as ArrayList<String>
        val SAFPath = selectedPaths.firstOrNull { activity.needsStupidWritePermissions(it) } ?: selectedItems.first().path
        activity.handleSAFDialog(SAFPath) {
            if (!it) {
                return@handleSAFDialog
            }

            val sdk30SAFPath = selectedPaths.firstOrNull { activity.isAccessibleWithSAFSdk30(it) } ?: selectedItems.first().path
            activity.checkManageMediaOrHandleSAFDialogSdk30(sdk30SAFPath) {
                if (!it) {
                    return@checkManageMediaOrHandleSAFDialogSdk30
                }

                val fileDirItems = ArrayList<FileDirItem>(selectedItems.size)
                val removeMedia = ArrayList<Medium>(selectedItems.size)

                selectedItems.forEach { medium ->
                    fileDirItems.add(medium.toFileDirItem())
                    removeMedia.add(medium)
                }

                onMediaDeleted?.invoke(removeMedia)
                listener?.tryDeleteFiles(fileDirItems, skipRecycleBin)
                listener?.updateMediaGridDecoration(remainingMediaProvider?.invoke() ?: ArrayList())
                finishSelection()
            }
        }
    }

    /** Exposed for the Compose selection toolbar so it can show the same operation set. */
    fun selectedItems(): ArrayList<Medium> = selectedItemsProvider()
}

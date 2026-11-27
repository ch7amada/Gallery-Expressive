package org.fossify.gallery.dialogs

import android.content.DialogInterface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.helpers.SORT_BY_COUNT
import org.fossify.commons.helpers.SORT_BY_CUSTOM
import org.fossify.commons.helpers.SORT_BY_DATE_MODIFIED
import org.fossify.commons.helpers.SORT_BY_DATE_TAKEN
import org.fossify.commons.helpers.SORT_BY_NAME
import org.fossify.commons.helpers.SORT_BY_PATH
import org.fossify.commons.helpers.SORT_BY_RANDOM
import org.fossify.commons.helpers.SORT_BY_SIZE
import org.fossify.commons.helpers.SORT_DESCENDING
import org.fossify.commons.helpers.SORT_USE_NUMERIC_VALUE
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.SHOW_ALL

class ChangeSortingDialog(
    val activity: BaseSimpleActivity,
    val isDirectorySorting: Boolean,
    val showFolderCheckbox: Boolean,
    val path: String = "",
    val callback: () -> Unit
) :
    DialogInterface.OnClickListener {
    private var currSorting = 0
    private var config = activity.config
    private var pathToUse = if (!isDirectorySorting && path.isEmpty()) SHOW_ALL else path

    private var selectedSort by mutableStateOf(SORT_BY_NAME)
    private var descending by mutableStateOf(false)
    private var numericSorting by mutableStateOf(false)
    private var useForThisFolder by mutableStateOf(false)

    init {
        currSorting = if (isDirectorySorting) {
            config.directorySorting
        } else {
            config.getFolderSorting(pathToUse)
        }

        selectedSort = when {
            currSorting and SORT_BY_PATH != 0 -> SORT_BY_PATH
            currSorting and SORT_BY_SIZE != 0 -> SORT_BY_SIZE
            currSorting and SORT_BY_COUNT != 0 -> SORT_BY_COUNT
            currSorting and SORT_BY_DATE_MODIFIED != 0 -> SORT_BY_DATE_MODIFIED
            currSorting and SORT_BY_DATE_TAKEN != 0 -> SORT_BY_DATE_TAKEN
            currSorting and SORT_BY_RANDOM != 0 -> SORT_BY_RANDOM
            currSorting and SORT_BY_CUSTOM != 0 -> SORT_BY_CUSTOM
            else -> SORT_BY_NAME
        }
        descending = currSorting and SORT_DESCENDING != 0
        numericSorting = currSorting and SORT_USE_NUMERIC_VALUE != 0
        useForThisFolder = config.hasCustomSorting(pathToUse)

        activity.showGalleryComposeDialog { dismiss ->
            val isNameOrPath = selectedSort == SORT_BY_NAME || selectedSort == SORT_BY_PATH
            val numericVisible = showFolderCheckbox && isNameOrPath
            val hideSortOrder = selectedSort == SORT_BY_CUSTOM || selectedSort == SORT_BY_RANDOM

            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(org.fossify.commons.R.string.sort_by),
                onConfirm = {
                    commit()
                    dismiss()
                },
                onDismissClick = dismiss,
            ) {
                DialogSection {
                    DialogRadioRow(stringResource(org.fossify.commons.R.string.name), selectedSort == SORT_BY_NAME) { selectedSort = SORT_BY_NAME }
                    DialogRadioRow(stringResource(org.fossify.commons.R.string.path), selectedSort == SORT_BY_PATH) { selectedSort = SORT_BY_PATH }
                    DialogRadioRow(stringResource(org.fossify.commons.R.string.size), selectedSort == SORT_BY_SIZE) { selectedSort = SORT_BY_SIZE }
                    if (isDirectorySorting) {
                        DialogRadioRow(stringResource(org.fossify.commons.R.string.number_of_items), selectedSort == SORT_BY_COUNT) { selectedSort = SORT_BY_COUNT }
                    }
                    DialogRadioRow(stringResource(org.fossify.commons.R.string.last_modified), selectedSort == SORT_BY_DATE_MODIFIED) { selectedSort = SORT_BY_DATE_MODIFIED }
                    DialogRadioRow(stringResource(org.fossify.commons.R.string.date_taken), selectedSort == SORT_BY_DATE_TAKEN) { selectedSort = SORT_BY_DATE_TAKEN }
                    DialogRadioRow(stringResource(org.fossify.commons.R.string.random), selectedSort == SORT_BY_RANDOM) { selectedSort = SORT_BY_RANDOM }
                    if (isDirectorySorting) {
                        DialogRadioRow(stringResource(org.fossify.commons.R.string.custom), selectedSort == SORT_BY_CUSTOM) { selectedSort = SORT_BY_CUSTOM }
                    }
                }
                if (!hideSortOrder) {
                    DialogSection {
                        DialogRadioRow(stringResource(org.fossify.commons.R.string.ascending), !descending) { descending = false }
                        DialogRadioRow(stringResource(org.fossify.commons.R.string.descending), descending) { descending = true }
                    }
                }
                if (numericVisible || showFolderCheckbox) {
                    DialogSection {
                        if (numericVisible) {
                            DialogCheckRow(
                                label = stringResource(org.fossify.commons.R.string.sort_numeric_parts),
                                checked = numericSorting,
                                onCheckedChange = { numericSorting = it },
                            )
                        }
                        if (showFolderCheckbox) {
                            DialogCheckRow(
                                label = stringResource(org.fossify.commons.R.string.use_for_this_folder),
                                checked = useForThisFolder,
                                onCheckedChange = { useForThisFolder = it },
                            )
                        }
                    }
                }
                if (!isDirectorySorting) {
                    Text(
                        text = stringResource(R.string.grouping_and_sorting),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    override fun onClick(dialog: DialogInterface, which: Int) {
        commit()
    }

    private fun commit() {
        var sorting = selectedSort
        if (descending) {
            sorting = sorting or SORT_DESCENDING
        }
        if (numericSorting) {
            sorting = sorting or SORT_USE_NUMERIC_VALUE
        }

        if (isDirectorySorting) {
            config.directorySorting = sorting
        } else {
            if (useForThisFolder) {
                config.saveCustomSorting(pathToUse, sorting)
            } else {
                config.removeCustomSorting(pathToUse)
                config.sorting = sorting
            }
        }

        if (currSorting != sorting) {
            callback()
        }
    }
}

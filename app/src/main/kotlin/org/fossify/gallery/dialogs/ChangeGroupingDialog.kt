package org.fossify.gallery.dialogs

import android.content.DialogInterface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.GROUP_BY_DATE_TAKEN_DAILY
import org.fossify.gallery.helpers.GROUP_BY_DATE_TAKEN_MONTHLY
import org.fossify.gallery.helpers.GROUP_BY_EXTENSION
import org.fossify.gallery.helpers.GROUP_BY_FILE_TYPE
import org.fossify.gallery.helpers.GROUP_BY_FOLDER
import org.fossify.gallery.helpers.GROUP_BY_LAST_MODIFIED_DAILY
import org.fossify.gallery.helpers.GROUP_BY_LAST_MODIFIED_MONTHLY
import org.fossify.gallery.helpers.GROUP_BY_NONE
import org.fossify.gallery.helpers.GROUP_DESCENDING
import org.fossify.gallery.helpers.GROUP_SHOW_FILE_COUNT
import org.fossify.gallery.helpers.SHOW_ALL

class ChangeGroupingDialog(val activity: BaseSimpleActivity, val path: String = "", val callback: () -> Unit) :
    DialogInterface.OnClickListener {
    private var currGrouping = 0
    private var config = activity.config
    private val pathToUse = if (path.isEmpty()) SHOW_ALL else path

    private var selectedGrouping by mutableStateOf(GROUP_BY_FOLDER)
    private var ascending by mutableStateOf(true)
    private var showFileCount by mutableStateOf(false)
    private var useForThisFolder by mutableStateOf(false)

    init {
        currGrouping = config.getFolderGrouping(pathToUse)
        selectedGrouping = when {
            currGrouping and GROUP_BY_NONE != 0 -> GROUP_BY_NONE
            currGrouping and GROUP_BY_LAST_MODIFIED_DAILY != 0 -> GROUP_BY_LAST_MODIFIED_DAILY
            currGrouping and GROUP_BY_LAST_MODIFIED_MONTHLY != 0 -> GROUP_BY_LAST_MODIFIED_MONTHLY
            currGrouping and GROUP_BY_DATE_TAKEN_DAILY != 0 -> GROUP_BY_DATE_TAKEN_DAILY
            currGrouping and GROUP_BY_DATE_TAKEN_MONTHLY != 0 -> GROUP_BY_DATE_TAKEN_MONTHLY
            currGrouping and GROUP_BY_FILE_TYPE != 0 -> GROUP_BY_FILE_TYPE
            currGrouping and GROUP_BY_EXTENSION != 0 -> GROUP_BY_EXTENSION
            else -> GROUP_BY_FOLDER
        }
        ascending = currGrouping and GROUP_DESCENDING == 0
        showFileCount = currGrouping and GROUP_SHOW_FILE_COUNT != 0
        useForThisFolder = config.hasCustomGrouping(pathToUse)

        activity.showGalleryComposeDialog { dismiss ->
            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(R.string.group_by),
                onConfirm = {
                    commit()
                    dismiss()
                },
                onDismissClick = dismiss,
            ) {
                DialogSection {
                    DialogRadioRow(stringResource(R.string.do_not_group_files), selectedGrouping == GROUP_BY_NONE) { selectedGrouping = GROUP_BY_NONE }
                    DialogRadioRow(stringResource(R.string.by_last_modified_daily), selectedGrouping == GROUP_BY_LAST_MODIFIED_DAILY) { selectedGrouping = GROUP_BY_LAST_MODIFIED_DAILY }
                    DialogRadioRow(stringResource(R.string.by_last_modified_monthly), selectedGrouping == GROUP_BY_LAST_MODIFIED_MONTHLY) { selectedGrouping = GROUP_BY_LAST_MODIFIED_MONTHLY }
                    DialogRadioRow(stringResource(R.string.by_date_taken_daily), selectedGrouping == GROUP_BY_DATE_TAKEN_DAILY) { selectedGrouping = GROUP_BY_DATE_TAKEN_DAILY }
                    DialogRadioRow(stringResource(R.string.by_date_taken_monthly), selectedGrouping == GROUP_BY_DATE_TAKEN_MONTHLY) { selectedGrouping = GROUP_BY_DATE_TAKEN_MONTHLY }
                    DialogRadioRow(stringResource(R.string.by_file_type), selectedGrouping == GROUP_BY_FILE_TYPE) { selectedGrouping = GROUP_BY_FILE_TYPE }
                    DialogRadioRow(stringResource(R.string.by_extension), selectedGrouping == GROUP_BY_EXTENSION) { selectedGrouping = GROUP_BY_EXTENSION }
                    DialogRadioRow(stringResource(R.string.by_folder), selectedGrouping == GROUP_BY_FOLDER) { selectedGrouping = GROUP_BY_FOLDER }
                }
                DialogSection {
                    DialogRadioRow(stringResource(org.fossify.commons.R.string.ascending), ascending) { ascending = true }
                    DialogRadioRow(stringResource(org.fossify.commons.R.string.descending), !ascending) { ascending = false }
                }
                DialogSection {
                    DialogCheckRow(
                        label = stringResource(R.string.show_file_count_section_header),
                        checked = showFileCount,
                        onCheckedChange = { showFileCount = it },
                    )
                    DialogCheckRow(
                        label = stringResource(org.fossify.commons.R.string.use_for_this_folder),
                        checked = useForThisFolder,
                        onCheckedChange = { useForThisFolder = it },
                    )
                }
                Text(
                    text = stringResource(R.string.grouping_and_sorting),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    override fun onClick(dialog: DialogInterface, which: Int) {
        commit()
    }

    private fun commit() {
        var grouping = selectedGrouping
        if (!ascending) {
            grouping = grouping or GROUP_DESCENDING
        }
        if (showFileCount) {
            grouping = grouping or GROUP_SHOW_FILE_COUNT
        }
        if (useForThisFolder) {
            config.saveFolderGrouping(pathToUse, grouping)
        } else {
            config.removeFolderGrouping(pathToUse)
            config.groupBy = grouping
        }
        callback()
    }
}

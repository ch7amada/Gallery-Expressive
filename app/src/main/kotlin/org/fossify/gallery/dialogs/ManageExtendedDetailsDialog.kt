package org.fossify.gallery.dialogs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.EXT_CAMERA_MODEL
import org.fossify.gallery.helpers.EXT_DATE_TAKEN
import org.fossify.gallery.helpers.EXT_EXIF_PROPERTIES
import org.fossify.gallery.helpers.EXT_GPS
import org.fossify.gallery.helpers.EXT_LAST_MODIFIED
import org.fossify.gallery.helpers.EXT_NAME
import org.fossify.gallery.helpers.EXT_PATH
import org.fossify.gallery.helpers.EXT_RESOLUTION
import org.fossify.gallery.helpers.EXT_SIZE

class ManageExtendedDetailsDialog(val activity: BaseSimpleActivity, val callback: (result: Int) -> Unit) {
    init {
        val initialDetails = activity.config.extendedDetails

        activity.showGalleryComposeDialog { dismiss ->
            var details by remember { mutableIntStateOf(initialDetails) }

            data class Option(val label: Int, val bit: Int)

            val options = listOf(
                Option(org.fossify.commons.R.string.filename, EXT_NAME),
                Option(org.fossify.commons.R.string.path, EXT_PATH),
                Option(org.fossify.commons.R.string.size, EXT_SIZE),
                Option(org.fossify.commons.R.string.resolution, EXT_RESOLUTION),
                Option(org.fossify.commons.R.string.last_modified, EXT_LAST_MODIFIED),
                Option(org.fossify.commons.R.string.date_taken, EXT_DATE_TAKEN),
                Option(org.fossify.commons.R.string.camera, EXT_CAMERA_MODEL),
                Option(org.fossify.commons.R.string.exif, EXT_EXIF_PROPERTIES),
                Option(org.fossify.commons.R.string.gps_coordinates, EXT_GPS),
            )

            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(R.string.manage_extended_details),
                onConfirm = {
                    activity.config.extendedDetails = details
                    callback(details)
                    dismiss()
                },
                onDismissClick = dismiss,
            ) {
                DialogSection {
                    options.forEach { option ->
                        DialogCheckRow(
                            label = stringResource(option.label),
                            checked = details and option.bit != 0,
                            onCheckedChange = { enabled ->
                                details = if (enabled) details or option.bit else details and option.bit.inv()
                            },
                        )
                    }
                }
            }
        }
    }
}

package org.fossify.gallery.dialogs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.BOTTOM_ACTION_CHANGE_ORIENTATION
import org.fossify.gallery.helpers.BOTTOM_ACTION_COPY
import org.fossify.gallery.helpers.BOTTOM_ACTION_DELETE
import org.fossify.gallery.helpers.BOTTOM_ACTION_EDIT
import org.fossify.gallery.helpers.BOTTOM_ACTION_MOVE
import org.fossify.gallery.helpers.BOTTOM_ACTION_PROPERTIES
import org.fossify.gallery.helpers.BOTTOM_ACTION_RENAME
import org.fossify.gallery.helpers.BOTTOM_ACTION_RESIZE
import org.fossify.gallery.helpers.BOTTOM_ACTION_ROTATE
import org.fossify.gallery.helpers.BOTTOM_ACTION_SET_AS
import org.fossify.gallery.helpers.BOTTOM_ACTION_SHARE
import org.fossify.gallery.helpers.BOTTOM_ACTION_SHOW_ON_MAP
import org.fossify.gallery.helpers.BOTTOM_ACTION_SLIDESHOW
import org.fossify.gallery.helpers.BOTTOM_ACTION_TOGGLE_FAVORITE
import org.fossify.gallery.helpers.BOTTOM_ACTION_TOGGLE_VISIBILITY

class ManageBottomActionsDialog(val activity: BaseSimpleActivity, val callback: (result: Int) -> Unit) {
    init {
        val initialActions = activity.config.visibleBottomActions

        activity.showGalleryComposeDialog { dismiss ->
            var actions by remember { mutableIntStateOf(initialActions) }

            data class Option(val label: Int, val bit: Int)

            val options = listOf(
                Option(R.string.toggle_favorite, BOTTOM_ACTION_TOGGLE_FAVORITE),
                Option(R.string.edit, BOTTOM_ACTION_EDIT),
                Option(org.fossify.commons.R.string.share, BOTTOM_ACTION_SHARE),
                Option(org.fossify.commons.R.string.delete, BOTTOM_ACTION_DELETE),
                Option(R.string.rotate, BOTTOM_ACTION_ROTATE),
                Option(org.fossify.commons.R.string.properties, BOTTOM_ACTION_PROPERTIES),
                Option(R.string.change_orientation, BOTTOM_ACTION_CHANGE_ORIENTATION),
                Option(R.string.slideshow, BOTTOM_ACTION_SLIDESHOW),
                Option(R.string.show_on_map, BOTTOM_ACTION_SHOW_ON_MAP),
                Option(R.string.toggle_file_visibility, BOTTOM_ACTION_TOGGLE_VISIBILITY),
                Option(org.fossify.commons.R.string.rename, BOTTOM_ACTION_RENAME),
                Option(org.fossify.commons.R.string.set_as, BOTTOM_ACTION_SET_AS),
                Option(org.fossify.commons.R.string.copy, BOTTOM_ACTION_COPY),
                Option(org.fossify.commons.R.string.move, BOTTOM_ACTION_MOVE),
                Option(org.fossify.commons.R.string.resize, BOTTOM_ACTION_RESIZE),
            )

            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(R.string.manage_bottom_actions),
                onConfirm = {
                    activity.config.visibleBottomActions = actions
                    callback(actions)
                    dismiss()
                },
                onDismissClick = dismiss,
            ) {
                DialogSection {
                    options.forEach { option ->
                        DialogCheckRow(
                            label = stringResource(option.label),
                            checked = actions and option.bit != 0,
                            onCheckedChange = { enabled ->
                                actions = if (enabled) actions or option.bit else actions and option.bit.inv()
                            },
                        )
                    }
                }
            }
        }
    }
}

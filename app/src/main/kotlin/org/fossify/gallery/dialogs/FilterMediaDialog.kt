package org.fossify.gallery.dialogs

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.TYPE_GIFS
import org.fossify.gallery.helpers.TYPE_IMAGES
import org.fossify.gallery.helpers.TYPE_PORTRAITS
import org.fossify.gallery.helpers.TYPE_RAWS
import org.fossify.gallery.helpers.TYPE_SVGS
import org.fossify.gallery.helpers.TYPE_VIDEOS
import org.fossify.gallery.helpers.getDefaultFileFilter

class FilterMediaDialog(val activity: BaseSimpleActivity, val callback: (result: Int) -> Unit) {
    init {
        val initialFilter = activity.config.filterMedia

        activity.showGalleryComposeDialog { dismiss ->
            var filter by remember { mutableStateOf(initialFilter) }

            fun toggle(type: Int, enabled: Boolean) {
                filter = if (enabled) filter or type else filter and type.inv()
            }

            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(R.string.filter_media),
                onConfirm = {
                    var result = filter
                    if (result == 0) {
                        result = getDefaultFileFilter()
                    }
                    if (activity.config.filterMedia != result) {
                        activity.config.filterMedia = result
                        callback(result)
                    }
                    dismiss()
                },
                onDismissClick = dismiss,
            ) {
                DialogSection {
                    DialogCheckRow(stringResource(R.string.images), filter and TYPE_IMAGES != 0) { toggle(TYPE_IMAGES, it) }
                    DialogCheckRow(stringResource(R.string.videos), filter and TYPE_VIDEOS != 0) { toggle(TYPE_VIDEOS, it) }
                    DialogCheckRow(stringResource(R.string.gifs), filter and TYPE_GIFS != 0) { toggle(TYPE_GIFS, it) }
                    DialogCheckRow(stringResource(R.string.raw_images), filter and TYPE_RAWS != 0) { toggle(TYPE_RAWS, it) }
                    DialogCheckRow(stringResource(R.string.svgs), filter and TYPE_SVGS != 0) { toggle(TYPE_SVGS, it) }
                    DialogCheckRow(stringResource(R.string.portraits), filter and TYPE_PORTRAITS != 0) { toggle(TYPE_PORTRAITS, it) }
                }
            }
        }
    }
}

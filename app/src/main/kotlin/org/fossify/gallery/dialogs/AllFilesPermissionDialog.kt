package org.fossify.gallery.dialogs

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.gallery.R

class AllFilesPermissionDialog(
    val activity: BaseSimpleActivity, message: String = "", val callback: (result: Boolean) -> Unit, val neutralPressed: () -> Unit
) {
    init {
        activity.showGalleryComposeDialog { dismiss ->
            ExpressiveDialog(
                onDismissRequest = dismiss,
                confirmText = stringResource(R.string.all_files),
                onConfirm = {
                    dismiss()
                    callback(true)
                },
                neutralText = stringResource(R.string.media_only),
                onNeutral = {
                    dismiss()
                    neutralPressed()
                },
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

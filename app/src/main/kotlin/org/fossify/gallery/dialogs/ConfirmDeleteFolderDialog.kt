package org.fossify.gallery.dialogs

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import org.fossify.commons.R

class ConfirmDeleteFolderDialog(activity: Activity, message: String, warningMessage: String, val callback: () -> Unit) {
    init {
        activity.showGalleryComposeDialog { dismiss ->
            ExpressiveDialog(
                onDismissRequest = dismiss,
                confirmText = stringResource(R.string.yes),
                onConfirm = {
                    dismiss()
                    callback()
                },
                onDismissClick = dismiss,
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (warningMessage.isNotEmpty()) {
                    Text(
                        text = warningMessage,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}

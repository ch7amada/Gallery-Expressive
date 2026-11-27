package org.fossify.gallery.dialogs

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.fossify.commons.R

class DeleteWithRememberDialog(
    private val activity: Activity,
    private val message: String,
    private val showSkipRecycleBinOption: Boolean,
    private val callback: (remember: Boolean, skipRecycleBin: Boolean) -> Unit
) {
    init {
        activity.showGalleryComposeDialog { dismiss ->
            var rememberDeletion by remember { mutableStateOf(false) }
            var skipRecycleBin by remember { mutableStateOf(false) }

            ExpressiveDialog(
                onDismissRequest = dismiss,
                confirmText = stringResource(R.string.yes),
                onConfirm = {
                    dismiss()
                    callback(rememberDeletion, skipRecycleBin)
                },
                onDismissClick = dismiss,
            ) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                DialogSection {
                    DialogCheckRow(
                        label = stringResource(R.string.do_not_ask_again),
                        checked = rememberDeletion,
                        onCheckedChange = { rememberDeletion = it },
                    )
                    if (showSkipRecycleBinOption) {
                        DialogCheckRow(
                            label = stringResource(R.string.skip_the_recycle_bin),
                            checked = skipRecycleBin,
                            onCheckedChange = { skipRecycleBin = it },
                        )
                    }
                }
            }
        }
    }
}

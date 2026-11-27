package org.fossify.gallery.dialogs

import android.content.DialogInterface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.dialogs.RadioGroupDialog
import org.fossify.commons.models.RadioItem
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config

class ChangeFileThumbnailStyleDialog(val activity: BaseSimpleActivity) : DialogInterface.OnClickListener {
    private var config = activity.config
    private var roundedCorners by mutableStateOf(config.fileRoundedCorners)
    private var showVideoDuration by mutableStateOf(config.showThumbnailVideoDuration)
    private var showFileTypes by mutableStateOf(config.showThumbnailFileTypes)
    private var markFavoriteItems by mutableStateOf(config.markFavoriteItems)
    private var thumbnailSpacing by mutableIntStateOf(config.thumbnailSpacing)

    init {
        activity.showGalleryComposeDialog { dismiss ->
            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(R.string.file_thumbnail_style),
                onConfirm = {
                    applyChanges()
                    dismiss()
                },
                onDismissClick = dismiss,
            ) {
                DialogSection {
                    DialogActionRow(
                        label = stringResource(R.string.thumbnail_spacing),
                        value = "${thumbnailSpacing}x",
                        onClick = {
                            val items = arrayListOf(
                                RadioItem(0, "0x"),
                                RadioItem(1, "1x"),
                                RadioItem(2, "2x"),
                                RadioItem(4, "4x"),
                                RadioItem(8, "8x"),
                                RadioItem(16, "16x"),
                                RadioItem(32, "32x"),
                                RadioItem(64, "64x")
                            )
                            RadioGroupDialog(activity, items, thumbnailSpacing) {
                                thumbnailSpacing = it as Int
                            }
                        },
                    )
                }
                DialogSection {
                    DialogCheckRow(
                        label = stringResource(R.string.rounded_corners),
                        checked = roundedCorners,
                        onCheckedChange = { roundedCorners = it },
                    )
                    DialogCheckRow(
                        label = stringResource(R.string.show_thumbnail_video_duration),
                        checked = showVideoDuration,
                        onCheckedChange = { showVideoDuration = it },
                    )
                    DialogCheckRow(
                        label = stringResource(R.string.show_image_file_types),
                        checked = showFileTypes,
                        onCheckedChange = { showFileTypes = it },
                    )
                    DialogCheckRow(
                        label = stringResource(R.string.mark_favorite_items),
                        checked = markFavoriteItems,
                        onCheckedChange = { markFavoriteItems = it },
                    )
                }
            }
        }
    }

    override fun onClick(dialog: DialogInterface, which: Int) {
        applyChanges()
    }

    private fun applyChanges() {
        config.fileRoundedCorners = roundedCorners
        config.showThumbnailVideoDuration = showVideoDuration
        config.showThumbnailFileTypes = showFileTypes
        config.markFavoriteItems = markFavoriteItems
        config.thumbnailSpacing = thumbnailSpacing
    }
}

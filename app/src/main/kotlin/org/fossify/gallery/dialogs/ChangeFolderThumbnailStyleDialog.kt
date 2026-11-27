package org.fossify.gallery.dialogs

import android.content.DialogInterface
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.FOLDER_MEDIA_CNT_BRACKETS
import org.fossify.gallery.helpers.FOLDER_MEDIA_CNT_LINE
import org.fossify.gallery.helpers.FOLDER_MEDIA_CNT_NONE
import org.fossify.gallery.helpers.FOLDER_STYLE_ROUNDED_CORNERS
import org.fossify.gallery.helpers.FOLDER_STYLE_SQUARE

class ChangeFolderThumbnailStyleDialog(val activity: BaseSimpleActivity, val callback: () -> Unit) : DialogInterface.OnClickListener {
    private var config = activity.config
    private var folderStyle by mutableIntStateOf(
        if (config.folderStyle == FOLDER_STYLE_SQUARE) FOLDER_STYLE_SQUARE else FOLDER_STYLE_ROUNDED_CORNERS
    )
    private var showFolderMediaCount by mutableIntStateOf(
        when (config.showFolderMediaCount) {
            FOLDER_MEDIA_CNT_LINE -> FOLDER_MEDIA_CNT_LINE
            FOLDER_MEDIA_CNT_BRACKETS -> FOLDER_MEDIA_CNT_BRACKETS
            else -> FOLDER_MEDIA_CNT_NONE
        }
    )
    private var limitFolderTitle by mutableStateOf(config.limitFolderTitle)

    init {
        activity.showGalleryComposeDialog { dismiss ->
            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(R.string.folder_thumbnail_style),
                onConfirm = {
                    applyChanges()
                    dismiss()
                },
                onDismissClick = dismiss,
            ) {
                DialogSection {
                    FolderStyleSample(
                        roundedCorners = folderStyle != FOLDER_STYLE_SQUARE,
                        countStyle = showFolderMediaCount,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                    )
                    DialogRadioRow(
                        label = stringResource(R.string.square),
                        selected = folderStyle == FOLDER_STYLE_SQUARE,
                        onSelect = { folderStyle = FOLDER_STYLE_SQUARE },
                    )
                    DialogRadioRow(
                        label = stringResource(R.string.rounded_corners),
                        selected = folderStyle != FOLDER_STYLE_SQUARE,
                        onSelect = { folderStyle = FOLDER_STYLE_ROUNDED_CORNERS },
                    )
                }
                DialogSection {
                    DialogRadioRow(
                        label = stringResource(R.string.show_file_count_line),
                        selected = showFolderMediaCount == FOLDER_MEDIA_CNT_LINE,
                        onSelect = { showFolderMediaCount = FOLDER_MEDIA_CNT_LINE },
                    )
                    DialogRadioRow(
                        label = stringResource(R.string.show_file_count_brackets),
                        selected = showFolderMediaCount == FOLDER_MEDIA_CNT_BRACKETS,
                        onSelect = { showFolderMediaCount = FOLDER_MEDIA_CNT_BRACKETS },
                    )
                    DialogRadioRow(
                        label = stringResource(R.string.show_file_count_none),
                        selected = showFolderMediaCount == FOLDER_MEDIA_CNT_NONE,
                        onSelect = { showFolderMediaCount = FOLDER_MEDIA_CNT_NONE },
                    )
                }
                DialogSection {
                    DialogCheckRow(
                        label = stringResource(R.string.limit_folder_title),
                        checked = limitFolderTitle,
                        onCheckedChange = { limitFolderTitle = it },
                    )
                }
            }
        }
    }

    override fun onClick(dialog: DialogInterface, which: Int) {
        applyChanges()
    }

    private fun applyChanges() {
        config.folderStyle = folderStyle
        config.showFolderMediaCount = showFolderMediaCount
        config.limitFolderTitle = limitFolderTitle
        callback()
    }
}

@Composable
private fun FolderStyleSample(
    roundedCorners: Boolean,
    countStyle: Int,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sampleSize = with(LocalDensity.current) {
        context.resources.getDimension(R.dimen.sample_thumbnail_size).toDp()
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(sampleSize)
                .clip(if (roundedCorners) RoundedCornerShape(24.dp) else RoundedCornerShape(0.dp)),
        ) {
            Image(
                painter = painterResource(R.drawable.sample_logo),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        val folderName = when (countStyle) {
            FOLDER_MEDIA_CNT_BRACKETS -> "Camera (36)"
            else -> "Camera"
        }
        Text(
            text = folderName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (countStyle == FOLDER_MEDIA_CNT_LINE) {
            Text(
                text = "36",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

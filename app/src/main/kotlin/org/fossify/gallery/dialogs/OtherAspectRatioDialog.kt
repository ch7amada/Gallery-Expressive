package org.fossify.gallery.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.gallery.R

class OtherAspectRatioDialog(
    val activity: BaseSimpleActivity,
    val lastOtherAspectRatio: Pair<Float, Float>?,
    val callback: (aspectRatio: Pair<Float, Float>) -> Unit
) {
    init {
        activity.showGalleryComposeDialog { dismiss ->
            val knownRatios = remember {
                listOf(
                    Pair(2f, 1f), Pair(3f, 2f), Pair(4f, 3f), Pair(5f, 3f), Pair(16f, 9f), Pair(19f, 9f),
                    Pair(1f, 2f), Pair(2f, 3f), Pair(3f, 4f), Pair(3f, 5f), Pair(9f, 16f), Pair(9f, 19f),
                )
            }
            val initial = lastOtherAspectRatio?.takeIf { it in knownRatios }

            fun choose(pair: Pair<Float, Float>) {
                callback(pair)
                dismiss()
            }

            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(R.string.other_aspect_ratio),
                onDismissClick = dismiss,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            DialogRadioRow("2:1", initial == Pair(2f, 1f)) { choose(Pair(2f, 1f)) }
                            DialogRadioRow("3:2", initial == Pair(3f, 2f)) { choose(Pair(3f, 2f)) }
                            DialogRadioRow("4:3", initial == Pair(4f, 3f)) { choose(Pair(4f, 3f)) }
                            DialogRadioRow("5:3", initial == Pair(5f, 3f)) { choose(Pair(5f, 3f)) }
                            DialogRadioRow("16:9", initial == Pair(16f, 9f)) { choose(Pair(16f, 9f)) }
                            DialogRadioRow("19:9", initial == Pair(19f, 9f)) { choose(Pair(19f, 9f)) }
                            DialogRadioRow(
                                label = stringResource(org.fossify.commons.R.string.custom),
                                selected = initial == null,
                                onSelect = {
                                    CustomAspectRatioDialog(activity, lastOtherAspectRatio) {
                                        callback(it)
                                        dismiss()
                                    }
                                },
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            DialogRadioRow("1:2", initial == Pair(1f, 2f)) { choose(Pair(1f, 2f)) }
                            DialogRadioRow("2:3", initial == Pair(2f, 3f)) { choose(Pair(2f, 3f)) }
                            DialogRadioRow("3:4", initial == Pair(3f, 4f)) { choose(Pair(3f, 4f)) }
                            DialogRadioRow("3:5", initial == Pair(3f, 5f)) { choose(Pair(3f, 5f)) }
                            DialogRadioRow("9:16", initial == Pair(9f, 16f)) { choose(Pair(9f, 16f)) }
                            DialogRadioRow("9:19", initial == Pair(9f, 19f)) { choose(Pair(9f, 19f)) }
                        }
                    }
                }
            }
        }
    }
}

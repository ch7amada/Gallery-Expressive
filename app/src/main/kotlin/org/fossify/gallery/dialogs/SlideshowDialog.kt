package org.fossify.gallery.dialogs

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.commons.dialogs.RadioGroupDialog
import org.fossify.commons.models.RadioItem
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.SLIDESHOW_ANIMATION_FADE
import org.fossify.gallery.helpers.SLIDESHOW_ANIMATION_NONE
import org.fossify.gallery.helpers.SLIDESHOW_ANIMATION_SLIDE
import org.fossify.gallery.helpers.SLIDESHOW_DEFAULT_INTERVAL

class SlideshowDialog(val activity: BaseSimpleActivity, val callback: () -> Unit) {
    init {
        val config = activity.config
        activity.showGalleryComposeDialog { dismiss ->
            val keyboard = LocalSoftwareKeyboardController.current
            val focusManager = LocalFocusManager.current
            var interval by remember {
                mutableStateOf(TextFieldValue(config.slideshowInterval.toString()))
            }
            var animation by remember { mutableStateOf(config.slideshowAnimation) }
            var includeVideos by remember { mutableStateOf(config.slideshowIncludeVideos) }
            var includeGifs by remember { mutableStateOf(config.slideshowIncludeGIFs) }
            var randomOrder by remember { mutableStateOf(config.slideshowRandomOrder) }
            var moveBackwards by remember { mutableStateOf(config.slideshowMoveBackwards) }
            var loopSlideshow by remember { mutableStateOf(config.loopSlideshow) }

            fun animationText(value: Int): String = when (value) {
                SLIDESHOW_ANIMATION_SLIDE -> activity.getString(R.string.slide)
                SLIDESHOW_ANIMATION_FADE -> activity.getString(R.string.fade)
                else -> activity.getString(R.string.no_animation)
            }

            ExpressiveDialog(
                onDismissRequest = dismiss,
                title = stringResource(R.string.slideshow),
                onConfirm = {
                    var intervalText = interval.text.toString()
                    if (intervalText.trim('0').isEmpty()) {
                        intervalText = SLIDESHOW_DEFAULT_INTERVAL.toString()
                    }
                    config.apply {
                        slideshowAnimation = animation
                        slideshowInterval = intervalText.toInt()
                        slideshowIncludeVideos = includeVideos
                        slideshowIncludeGIFs = includeGifs
                        slideshowRandomOrder = randomOrder
                        slideshowMoveBackwards = moveBackwards
                        loopSlideshow = loopSlideshow
                    }
                    callback()
                    dismiss()
                },
                onDismissClick = dismiss,
            ) {
                DialogSection(title = stringResource(R.string.interval)) {
                    OutlinedTextField(
                        value = interval,
                        onValueChange = { newValue ->
                            val digits = newValue.text.filter(Char::isDigit).take(5)
                            interval = TextFieldValue(digits, selection = TextRange(digits.length))
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) {
                                    interval = interval.copy(
                                        selection = TextRange(0, interval.text.length)
                                    )
                                } else if (focusState.isFocused.not() && interval.text.isNotEmpty()) {
                                    keyboard?.hide()
                                }
                            },
                        label = { Text(stringResource(org.fossify.commons.R.string.seconds_raw)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                DialogSection {
                    DialogActionRow(
                        label = stringResource(R.string.animation),
                        value = animationText(animation),
                        onClick = {
                            focusManager.clearFocus()
                            val items = arrayListOf(
                                RadioItem(SLIDESHOW_ANIMATION_NONE, activity.getString(R.string.no_animation)),
                                RadioItem(SLIDESHOW_ANIMATION_SLIDE, activity.getString(R.string.slide)),
                                RadioItem(SLIDESHOW_ANIMATION_FADE, activity.getString(R.string.fade))
                            )
                            RadioGroupDialog(activity, items, config.slideshowAnimation) {
                                animation = it as Int
                                config.slideshowAnimation = animation
                            }
                        },
                    )
                }
                DialogSection {
                    DialogCheckRow(
                        label = stringResource(R.string.include_videos),
                        checked = includeVideos,
                        onCheckedChange = {
                            focusManager.clearFocus()
                            keyboard?.hide()
                            includeVideos = it
                        },
                    )
                    DialogCheckRow(
                        label = stringResource(R.string.include_gifs),
                        checked = includeGifs,
                        onCheckedChange = {
                            focusManager.clearFocus()
                            keyboard?.hide()
                            includeGifs = it
                        },
                    )
                    DialogCheckRow(
                        label = stringResource(R.string.random_order),
                        checked = randomOrder,
                        onCheckedChange = {
                            focusManager.clearFocus()
                            keyboard?.hide()
                            randomOrder = it
                        },
                    )
                    DialogCheckRow(
                        label = stringResource(R.string.move_backwards),
                        checked = moveBackwards,
                        onCheckedChange = {
                            focusManager.clearFocus()
                            keyboard?.hide()
                            moveBackwards = it
                        },
                    )
                    DialogCheckRow(
                        label = stringResource(R.string.loop_slideshow),
                        checked = loopSlideshow,
                        onCheckedChange = {
                            focusManager.clearFocus()
                            keyboard?.hide()
                            loopSlideshow = it
                        },
                    )
                }
            }
        }
    }
}

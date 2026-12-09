package org.fossify.gallery.fragments

import android.graphics.drawable.LayerDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.core.content.res.ResourcesCompat
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.gallery.R
import org.fossify.gallery.extensions.config
import org.fossify.gallery.helpers.Config
import org.fossify.gallery.interfaces.PlaybackSpeedListener
import org.fossify.gallery.ui.theme.GalleryExpressiveTheme
import kotlin.math.roundToInt

class PlaybackSpeedFragment : BottomSheetDialogFragment() {
    private val MIN_PLAYBACK_SPEED = 0.25f
    private val MAX_PLAYBACK_SPEED = 3f
    private val MAX_PROGRESS = (MAX_PLAYBACK_SPEED * 100 + MIN_PLAYBACK_SPEED * 100).toInt()
    private val HALF_PROGRESS = MAX_PROGRESS / 2
    private val STEP = 0.05f

    private var listener: PlaybackSpeedListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NORMAL, R.style.CustomBottomSheetDialogTheme)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val config = requireContext().config
        if (config.playbackSpeedProgress == -1) {
            config.playbackSpeedProgress = HALF_PROGRESS
        }

        val background = ResourcesCompat.getDrawable(resources, org.fossify.commons.R.drawable.bottom_sheet_bg, requireContext().theme)
        (background as LayerDrawable).findDrawableByLayerId(org.fossify.commons.R.id.bottom_sheet_background)
            .applyColorFilter(requireContext().getProperBackgroundColor())

        return ComposeView(requireContext()).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setBackgroundDrawable(background)
            setContent {
                GalleryExpressiveTheme {
                    PlaybackSpeedSheet(config)
                }
            }
        }.also {
            (dialog as? BottomSheetDialog)?.behavior?.state = BottomSheetBehavior.STATE_EXPANDED
        }
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    private fun PlaybackSpeedSheet(config: Config) {
        val initialProgress = config.playbackSpeedProgress
        var progress by remember { mutableIntStateOf(initialProgress) }
        var speed by remember { mutableStateOf(config.playbackSpeed) }
        var lastUpdatedProgress by remember { mutableIntStateOf(initialProgress) }
        var lastUpdatedValue by remember { mutableStateOf(formatPlaybackSpeed(config.playbackSpeed)) }

        fun applyProgress(newProgress: Int) {
            val newSpeed = getPlaybackSpeed(newProgress)
            if (newSpeed.toString() != lastUpdatedValue) {
                lastUpdatedProgress = newProgress
                lastUpdatedValue = newSpeed.toString()
                config.playbackSpeed = newSpeed
                config.playbackSpeedProgress = newProgress
                speed = newSpeed
                progress = newProgress
                listener?.updatePlaybackSpeed(newSpeed)
            } else {
                progress = lastUpdatedProgress
            }
        }

        fun reduceSpeed() {
            var currentProgress = progress
            val currentSpeed = config.playbackSpeed
            while (currentProgress > 0) {
                val newSpeed = getPlaybackSpeed(--currentProgress)
                if (newSpeed != currentSpeed) {
                    applyProgress(currentProgress)
                    break
                }
            }
        }

        fun increaseSpeed() {
            var currentProgress = progress
            val currentSpeed = config.playbackSpeed
            while (currentProgress < MAX_PROGRESS) {
                val newSpeed = getPlaybackSpeed(++currentProgress)
                if (newSpeed != currentSpeed) {
                    applyProgress(currentProgress)
                    break
                }
            }
        }

        fun progressForSpeed(targetSpeed: Float): Int {
            val clamped = targetSpeed.coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)
            return if (clamped <= 1f) {
                (((clamped - MIN_PLAYBACK_SPEED) / (1f - MIN_PLAYBACK_SPEED)) * HALF_PROGRESS).roundToInt()
            } else {
                (HALF_PROGRESS + ((clamped - 1f) / (MAX_PLAYBACK_SPEED - 1f)) * HALF_PROGRESS).roundToInt()
            }.coerceIn(0, MAX_PROGRESS)
        }

        val presets = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 12.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.playback_speed),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${formatPlaybackSpeed(speed)}x",
                style = MaterialTheme.typography.displayMediumEmphasized,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(14.dp))
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                items(presets) { preset ->
                    val selected = abs(speed - preset) < 0.03f
                    FilterChip(
                        selected = selected,
                        onClick = { applyProgress(progressForSpeed(preset)) },
                        shape = CircleShape,
                        label = {
                            val label = if (preset == preset.toInt().toFloat()) {
                                "${preset.toInt()}x"
                            } else {
                                "${preset}x"
                            }
                            Text(label)
                        },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalIconButton(onClick = { reduceSpeed() }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_playback_speed_slow_vector),
                        contentDescription = stringResource(R.string.speed),
                    )
                }
                Slider(
                    value = progress.toFloat(),
                    onValueChange = { applyProgress(it.roundToInt()) },
                    valueRange = 0f..MAX_PROGRESS.toFloat(),
                    modifier = Modifier.weight(1f),
                )
                FilledTonalIconButton(onClick = { increaseSpeed() }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_playback_speed_vector),
                        contentDescription = stringResource(R.string.speed),
                    )
                }
            }
        }
    }

    private fun getPlaybackSpeed(progress: Int): Float {
        var playbackSpeed = when {
            progress < HALF_PROGRESS -> {
                val lowerProgressPercent = progress / HALF_PROGRESS.toFloat()
                val lowerProgress = (1 - MIN_PLAYBACK_SPEED) * lowerProgressPercent + MIN_PLAYBACK_SPEED
                lowerProgress
            }

            progress > HALF_PROGRESS -> {
                val upperProgressPercent = progress / HALF_PROGRESS.toFloat() - 1
                val upperDiff = MAX_PLAYBACK_SPEED - 1
                upperDiff * upperProgressPercent + 1
            }

            else -> 1f
        }
        playbackSpeed = Math.min(Math.max(playbackSpeed, MIN_PLAYBACK_SPEED), MAX_PLAYBACK_SPEED)
        val stepMultiplier = 1 / STEP
        return Math.round(playbackSpeed * stepMultiplier) / stepMultiplier
    }

    private fun formatPlaybackSpeed(value: Float) = String.format("%.2f", value)

    fun setListener(playbackSpeedListener: PlaybackSpeedListener) {
        listener = playbackSpeedListener
    }
}

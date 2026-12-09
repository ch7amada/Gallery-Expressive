package org.fossify.gallery.ui.browse

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.fossify.commons.extensions.areSystemAnimationsEnabled
import org.fossify.gallery.helpers.MAX_COLUMN_COUNT
import kotlin.math.abs
import kotlin.math.tanh

internal const val MIN_GRID_COLUMNS = 1
internal const val MIN_MEDIA_CELL_DP = 44f
internal const val MIN_FOLDER_CELL_DP = 76f
internal const val MIN_ADAPTIVE_MEDIA_COLUMNS = 6
internal const val MIN_ADAPTIVE_FOLDER_COLUMNS = 3

private const val STEP_ZOOM_IN_THRESHOLD = 1.24f
private const val STEP_ZOOM_OUT_THRESHOLD = 1f / STEP_ZOOM_IN_THRESHOLD
private const val PREVIEW_SCALE_DAMPING = 0.65f
private const val BOUNDARY_RUBBER_BAND_MAX = 0.055f
private const val BOUNDARY_RUBBER_BAND_GAIN = 2.0f
private const val BOUNDARY_RESET_TOLERANCE = 0.02f
private const val STEP_HANDOFF_IN_SCALE = 0.91f
private const val STEP_HANDOFF_OUT_SCALE = 1.09f
private const val MIN_VISUAL_SCALE = 0.82f
private const val MAX_VISUAL_SCALE = 1.22f
private const val SETTLE_EPSILON = 0.002f
private const val INDICATOR_DISMISS_DELAY_MS = 750L
private const val ZOOM_SLOP_FACTOR = 0.5f
private const val DEFAULT_PIVOT_FRACTION = 0.5f
private const val MIN_PIVOT_FRACTION = 0.12f
private const val MAX_PIVOT_FRACTION = 0.88f
private const val MIN_DENSITY_PROGRESS = 0.16f
private const val INDICATOR_ENTER_SCALE = 0.86f
private const val INDICATOR_EXIT_SCALE = 0.88f
private const val INDICATOR_SLIDE_DIVISOR = 3

internal fun computeMaxGridColumns(
    availableSpanDp: Float,
    horizontalPaddingDp: Float,
    spacingDp: Float,
    currentColumnCount: Int,
    minCellDp: Float,
    minAdaptiveColumns: Int,
): Int {
    val usable = (availableSpanDp - horizontalPaddingDp * 2f + spacingDp).coerceAtLeast(minCellDp)
    val adaptive = (usable / (minCellDp + spacingDp)).toInt()
        .coerceIn(minAdaptiveColumns, MAX_COLUMN_COUNT)
    return maxOf(adaptive, currentColumnCount.coerceIn(MIN_GRID_COLUMNS, MAX_COLUMN_COUNT))
}

internal fun computeAnchorScrollTarget(
    gridState: LazyGridState,
    pivotPx: Offset,
    horizontal: Boolean,
    newColumnCount: Int,
    newCellStridePx: Int,
): Int? {
    if (gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0) {
        return null
    }
    val visibleItems = gridState.layoutInfo.visibleItemsInfo
    if (visibleItems.isEmpty() || newCellStridePx <= 0) return null

    val focalItem = visibleItems.minByOrNull { item ->
        val centerX = item.offset.x + item.size.width / 2f
        val centerY = item.offset.y + item.size.height / 2f
        val dx = centerX - pivotPx.x
        val dy = centerY - pivotPx.y
        dx * dx + dy * dy
    } ?: return null

    val mainAxisPosition = if (horizontal) pivotPx.x else pivotPx.y
    val linesBeforePivot = (mainAxisPosition / newCellStridePx).toInt().coerceAtLeast(0)
    return (focalItem.index - linesBeforePivot * newColumnCount).coerceAtLeast(0)
}

@Stable
internal class GridPinchResizeState(
    initialColumnCount: Int,
    private val scope: CoroutineScope,
    private val hapticFeedback: HapticFeedback,
    private val springSpec: FiniteAnimationSpec<Float>,
    private val reducedMotion: Boolean,
) {
    var isPinching by mutableStateOf(false)
        private set

    var showIndicator by mutableStateOf(false)
        private set

    var displayedColumnCount by mutableIntStateOf(initialColumnCount)
        private set

    var lastStepDirection by mutableIntStateOf(0)
        private set

    var lastCentroidPx by mutableStateOf(Offset.Zero)
        private set

    var pivotFractionX by mutableFloatStateOf(DEFAULT_PIVOT_FRACTION)
        private set

    var pivotFractionY by mutableFloatStateOf(DEFAULT_PIVOT_FRACTION)
        private set

    private var liveScale by mutableFloatStateOf(1f)
    private val handoffScale = Animatable(1f)
    private var accumulatedZoom = 1f
    private var boundaryHapticFired = false
    private var handoffJob: Job? = null
    private var dismissJob: Job? = null

    internal var minColumns: Int = MIN_GRID_COLUMNS
    internal var maxColumns: Int = MAX_COLUMN_COUNT
    internal var onBeforeColumnStep: (newColumnCount: Int, centroidPx: Offset) -> Unit = { _, _ -> }
    internal var onColumnCountChange: ((Int) -> Unit)? = null

    val visualScale: Float
        get() = if (reducedMotion) {
            1f
        } else {
            (liveScale * handoffScale.value).coerceIn(MIN_VISUAL_SCALE, MAX_VISUAL_SCALE)
        }

    fun syncExternalColumnCount(columnCount: Int) {
        if (!isPinching) {
            displayedColumnCount = columnCount
        }
    }

    fun onPinchStart(centroid: Offset, containerSize: IntSize) {
        dismissJob?.cancel()
        handoffJob?.cancel()
        updatePivot(centroid, containerSize)
        accumulatedZoom = 1f
        liveScale = 1f
        boundaryHapticFired = false
        isPinching = true
        showIndicator = true
        if (!reducedMotion && abs(handoffScale.value - 1f) > SETTLE_EPSILON) {
            handoffJob = scope.launch {
                handoffScale.animateTo(1f, springSpec)
            }
        }
    }

    fun onPinchDelta(
        zoomChange: Float,
        centroid: Offset,
        containerSize: IntSize,
    ) {
        val columnChangeCallback = onColumnCountChange ?: return
        if (!isPinching) return
        updatePivot(centroid, containerSize)
        accumulatedZoom *= zoomChange

        val stepped = applyThresholdSteps(centroid, columnChangeCallback)
        if (stepped) {
            boundaryHapticFired = false
        }
        updateLiveScale()
    }

    private fun applyThresholdSteps(
        centroid: Offset,
        columnChangeCallback: (Int) -> Unit,
    ): Boolean {
        var stepped = false
        while (accumulatedZoom >= STEP_ZOOM_IN_THRESHOLD && displayedColumnCount > minColumns) {
            commitStep(
                oldColumns = displayedColumnCount,
                newColumns = displayedColumnCount - 1,
                centroid = centroid,
                onBeforeColumnStep = onBeforeColumnStep,
                onColumnCountChange = columnChangeCallback,
            )
            accumulatedZoom /= STEP_ZOOM_IN_THRESHOLD
            stepped = true
        }
        while (accumulatedZoom <= STEP_ZOOM_OUT_THRESHOLD && displayedColumnCount < maxColumns) {
            commitStep(
                oldColumns = displayedColumnCount,
                newColumns = displayedColumnCount + 1,
                centroid = centroid,
                onBeforeColumnStep = onBeforeColumnStep,
                onColumnCountChange = columnChangeCallback,
            )
            accumulatedZoom /= STEP_ZOOM_OUT_THRESHOLD
            stepped = true
        }
        return stepped
    }

    private fun updateLiveScale() {
        val pushingMinBound = displayedColumnCount <= minColumns && accumulatedZoom > 1f
        val pushingMaxBound = displayedColumnCount >= maxColumns && accumulatedZoom < 1f
        liveScale = if (pushingMinBound || pushingMaxBound) {
            val overshoot = abs(accumulatedZoom - 1f)
            if (!boundaryHapticFired && overshoot > BOUNDARY_RESET_TOLERANCE) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                boundaryHapticFired = true
            }
            val damped = tanh((accumulatedZoom - 1f) * BOUNDARY_RUBBER_BAND_GAIN) * BOUNDARY_RUBBER_BAND_MAX
            (1f + damped).coerceIn(MIN_VISUAL_SCALE, MAX_VISUAL_SCALE)
        } else {
            if (abs(accumulatedZoom - 1f) <= BOUNDARY_RESET_TOLERANCE) {
                boundaryHapticFired = false
            }
            (1f + (accumulatedZoom - 1f) * PREVIEW_SCALE_DAMPING).coerceIn(MIN_VISUAL_SCALE, MAX_VISUAL_SCALE)
        }
    }

    fun onPinchEnd() {
        if (!isPinching) return
        val releaseScale = visualScale
        isPinching = false
        accumulatedZoom = 1f
        liveScale = 1f
        boundaryHapticFired = false

        handoffJob?.cancel()
        if (!reducedMotion && abs(releaseScale - 1f) > SETTLE_EPSILON) {
            handoffJob = scope.launch {
                handoffScale.snapTo(releaseScale)
                handoffScale.animateTo(1f, springSpec)
            }
        } else if (abs(handoffScale.value - 1f) > SETTLE_EPSILON) {
            handoffJob = scope.launch {
                handoffScale.snapTo(1f)
            }
        }

        dismissJob?.cancel()
        dismissJob = scope.launch {
            delay(INDICATOR_DISMISS_DELAY_MS)
            if (!isPinching) {
                showIndicator = false
            }
        }
    }

    private fun commitStep(
        oldColumns: Int,
        newColumns: Int,
        centroid: Offset,
        onBeforeColumnStep: (newColumnCount: Int, centroidPx: Offset) -> Unit,
        onColumnCountChange: (Int) -> Unit,
    ) {
        displayedColumnCount = newColumns
        lastStepDirection = if (newColumns > oldColumns) 1 else -1
        hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onBeforeColumnStep(newColumns, centroid)
        onColumnCountChange(newColumns)

        if (!reducedMotion) {
            val handoffStart = if (newColumns < oldColumns) STEP_HANDOFF_IN_SCALE else STEP_HANDOFF_OUT_SCALE
            handoffJob?.cancel()
            handoffJob = scope.launch {
                handoffScale.snapTo(handoffStart)
                handoffScale.animateTo(1f, springSpec)
            }
        }
    }

    private fun updatePivot(centroid: Offset, containerSize: IntSize) {
        if (centroid == Offset.Unspecified) return
        lastCentroidPx = centroid
        if (containerSize.width > 0 && containerSize.height > 0) {
            pivotFractionX = (centroid.x / containerSize.width.toFloat())
                .coerceIn(MIN_PIVOT_FRACTION, MAX_PIVOT_FRACTION)
            pivotFractionY = (centroid.y / containerSize.height.toFloat())
                .coerceIn(MIN_PIVOT_FRACTION, MAX_PIVOT_FRACTION)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun rememberGridPinchResizeState(
    columnCount: Int,
    minColumns: Int,
    maxColumns: Int,
    onBeforeColumnStep: (newColumnCount: Int, centroidPx: Offset) -> Unit,
    onColumnCountChange: ((Int) -> Unit)?,
): GridPinchResizeState {
    val scope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val springSpec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()

    val state = remember(scope, hapticFeedback, springSpec, reducedMotion) {
        GridPinchResizeState(
            initialColumnCount = columnCount,
            scope = scope,
            hapticFeedback = hapticFeedback,
            springSpec = springSpec,
            reducedMotion = reducedMotion,
        )
    }
    state.minColumns = minColumns
    state.maxColumns = maxColumns
    state.onBeforeColumnStep = onBeforeColumnStep
    state.onColumnCountChange = onColumnCountChange
    LaunchedEffect(columnCount) {
        state.syncExternalColumnCount(columnCount)
    }
    return state
}

@Composable
internal fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { !context.areSystemAnimationsEnabled }
}

/**
 * Intercepts two-finger pinch gestures on the Initial pass without disturbing single-finger
 * scrolling, pull-to-refresh, carousel swiping, or item taps. Once a pinch starts, remaining
 * pointer events are consumed until all fingers lift so releasing fingers cannot trigger a tap.
 */
internal fun Modifier.pinchToResizeGrid(
    enabled: Boolean,
    state: GridPinchResizeState,
): Modifier {
    if (!enabled) return this
    return this.pointerInput(state) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var zoomAccum = 1f
            var pinching = false
            val zoomSlop = viewConfiguration.touchSlop * ZOOM_SLOP_FACTOR

            try {
                do {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val pressedCount = event.changes.count { it.pressed }
                    if (pinching) {
                        processActivePinchEvent(event, pressedCount, size, state)
                    } else if (pressedCount < 2) {
                        zoomAccum = 1f
                    } else {
                        val zoomChange = event.calculateZoom()
                        if (zoomChange.isFinite() && zoomChange > 0f) {
                            zoomAccum *= zoomChange
                        }
                        val centroidSize = event.calculateCentroidSize(useCurrent = false)
                        if (centroidSize > 0f && abs(1f - zoomAccum) * centroidSize > zoomSlop) {
                            pinching = true
                            startPinchFromEvent(event, zoomAccum, size, state)
                        }
                    }
                } while (event.changes.any { it.pressed })
            } finally {
                if (pinching) {
                    state.onPinchEnd()
                }
            }
        }
    }
}

private fun startPinchFromEvent(
    event: PointerEvent,
    zoomAccum: Float,
    containerSize: IntSize,
    state: GridPinchResizeState,
) {
    val centroid = event.calculateCentroid(useCurrent = true)
    state.onPinchStart(centroid = centroid, containerSize = containerSize)
    state.onPinchDelta(zoomChange = zoomAccum, centroid = centroid, containerSize = containerSize)
    event.changes.forEach { it.consume() }
}

private fun processActivePinchEvent(
    event: PointerEvent,
    pressedCount: Int,
    containerSize: IntSize,
    state: GridPinchResizeState,
) {
    event.changes.forEach { it.consume() }
    if (pressedCount < 2) return
    val zoomChange = event.calculateZoom()
    if (zoomChange.isFinite() && zoomChange > 0f && zoomChange != 1f) {
        val centroid = event.calculateCentroid(useCurrent = true)
        state.onPinchDelta(zoomChange = zoomChange, centroid = centroid, containerSize = containerSize)
    }
}

internal fun Modifier.gridPinchVisualScale(state: GridPinchResizeState): Modifier =
    graphicsLayer {
        val scale = state.visualScale
        if (scale != 1f) {
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(state.pivotFractionX, state.pivotFractionY)
        }
    }

/**
 * Floating Material 3 Expressive capsule showing the live grid density during pinch-to-resize.
 * Uses semantic theme tokens, official motionScheme specs, localized plurals, and reduced-motion
 * fallbacks.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GridDensityIndicatorPill(
    visible: Boolean,
    columnCount: Int,
    stepDirection: Int,
    minColumns: Int,
    maxColumns: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val enterTransition = if (reducedMotion) {
        EnterTransition.None
    } else {
        fadeIn(motion.fastEffectsSpec()) +
            scaleIn(motion.fastSpatialSpec(), initialScale = INDICATOR_ENTER_SCALE) +
            slideInVertically(motion.fastSpatialSpec()) { -it / INDICATOR_SLIDE_DIVISOR }
    }
    val exitTransition = if (reducedMotion) {
        ExitTransition.None
    } else {
        fadeOut(motion.fastEffectsSpec()) +
            scaleOut(motion.fastSpatialSpec(), targetScale = INDICATOR_EXIT_SCALE) +
            slideOutVertically(motion.fastSpatialSpec()) { -it / INDICATOR_SLIDE_DIVISOR }
    }

    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enterTransition,
        exit = exitTransition,
    ) {
        val countText = pluralStringResource(
            org.fossify.commons.R.plurals.column_counts,
            columnCount,
            columnCount,
        )
        val span = (maxColumns - minColumns).coerceAtLeast(1)
        val rawFraction = ((columnCount - minColumns).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        val targetProgress = MIN_DENSITY_PROGRESS + rawFraction * (1f - MIN_DENSITY_PROGRESS)
        val densityProgress by animateFloatAsState(
            targetValue = targetProgress,
            animationSpec = if (reducedMotion) snap() else motion.fastSpatialSpec(),
            label = "grid-density-progress",
        )

        Surface(
            shape = CircleShape,
            color = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer,
            border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.28f)),
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = countText
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.GridView,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                AnimatedContent(
                    targetState = columnCount,
                    transitionSpec = {
                        if (reducedMotion) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            val dir = if (stepDirection >= 0) 1 else -1
                            (fadeIn(motion.fastEffectsSpec()) +
                                slideInVertically(motion.fastSpatialSpec()) { height -> dir * height })
                                .togetherWith(
                                    fadeOut(motion.fastEffectsSpec()) +
                                        slideOutVertically(motion.fastSpatialSpec()) { height -> -dir * height }
                                )
                                .using(SizeTransform(clip = true))
                        }
                    },
                    label = "grid-column-count-text",
                ) { count ->
                    Text(
                        text = pluralStringResource(
                            org.fossify.commons.R.plurals.column_counts,
                            count,
                            count,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                    )
                }
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(colors.onPrimaryContainer.copy(alpha = 0.2f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(densityProgress)
                            .clip(CircleShape)
                            .background(colors.primary),
                    )
                }
            }
        }
    }
}

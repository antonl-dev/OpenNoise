package io.github.antonldev.opennoise.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.dp
import io.github.antonldev.opennoise.platform.HapticKind
import io.github.antonldev.opennoise.platform.rememberHapticPerformer

private const val SCRUB_HAPTIC_STEPS = 25
private const val SCRUB_HAPTIC_COOLDOWN_MS = 30L

@Composable
internal fun SeekableProgressLine(
    progress: Float,
    accentColor: Color,
    trackColor: Color,
    enabled: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    val performHaptic = rememberHapticPerformer()
    val barHeight by animateDpAsState(
        targetValue = if (isScrubbing) 11.dp else 3.5.dp,
        animationSpec = tween(durationMillis = 140),
        label = "seekBarHeight",
    )
    val smoothProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 60, easing = LinearEasing),
        label = "seekBarProgress",
    )
    val displayFraction = if (isScrubbing) scrubFraction.coerceIn(0f, 1f) else smoothProgress

    Box(
        contentAlignment = Alignment.BottomStart,
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val width = size.width.coerceAtLeast(1).toFloat()
                    isScrubbing = true
                    scrubFraction = (down.position.x / width).coerceIn(0f, 1f)
                    var lastStep = (scrubFraction * SCRUB_HAPTIC_STEPS).toInt()
                    var lastHapticMs = down.uptimeMillis
                    performHaptic(HapticKind.TICK)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        if (change.positionChanged()) {
                            change.consume()
                            val nextFraction = (change.position.x / width).coerceIn(0f, 1f)
                            scrubFraction = nextFraction
                            val step = (nextFraction * SCRUB_HAPTIC_STEPS).toInt()
                            if (step != lastStep && change.uptimeMillis - lastHapticMs >= SCRUB_HAPTIC_COOLDOWN_MS) {
                                lastStep = step
                                lastHapticMs = change.uptimeMillis
                                performHaptic(HapticKind.DRAG_TICK)
                            }
                        }
                    }
                    isScrubbing = false
                    onSeek(scrubFraction)
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .background(trackColor),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(displayFraction)
                    .fillMaxHeight()
                    .background(accentColor),
            )
        }
    }
}

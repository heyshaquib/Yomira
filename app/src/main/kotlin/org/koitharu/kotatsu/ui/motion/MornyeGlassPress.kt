/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.motion

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/** Standard Mornye button compression scale (`1.0x -> 0.945x -> 1.0x`). */
const val MORNYE_PRESS_COMPRESS_SCALE = 0.945f

/** Floating Liquid Glass pill swell scale (`1.0x -> 1.045x -> 1.0x`). */
const val MORNYE_GLASS_SWELL_SCALE = 1.045f

/**
 * Tactile Mornye press & elastic release using [MornyeMotion.fastSpring] on press-in
 * and [MornyeMotion.glassPressSpring] (300ms, 0.25 bounce) on release.
 */
fun Modifier.mornyeGlassPress(
	pressedScale: Float = MORNYE_PRESS_COMPRESS_SCALE,
	enabled: Boolean = true,
): Modifier = composed {
	val reduceMotion = rememberReduceMotion()
	val pace = rememberMotionPace()
	var pressed by remember { mutableStateOf(false) }

	val targetScale = if (pressed && enabled && !reduceMotion) pressedScale else 1f
	val scale by animateFloatAsState(
		targetValue = targetScale,
		animationSpec = if (reduceMotion) {
			snap()
		} else if (pressed) {
			MornyeMotion.fastSpring(pace, visibilityThreshold = PROGRESS_VISIBILITY_THRESHOLD)
		} else {
			MornyeMotion.glassPressSpring(pace, visibilityThreshold = PROGRESS_VISIBILITY_THRESHOLD)
		},
		label = "mornyeGlassPress",
	)

	this
		.pointerInput(enabled) {
			if (!enabled) {
				pressed = false
				return@pointerInput
			}
			awaitEachGesture {
				awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
				pressed = true
				waitForUpOrCancellation(pass = PointerEventPass.Initial)
				pressed = false
			}
		}
		.graphicsLayer {
			scaleX = scale
			scaleY = scale
		}
}

/** Early label fade-out curve completing by 45% of tab-bar collapse morph progress. */
fun computeEarlyTabLabelFadeOut(collapseProgress: Float): Float {
	val p = if (collapseProgress.isFinite()) collapseProgress.coerceIn(0f, 1f) else 1f
	return (1f - p / 0.45f).coerceIn(0f, 1f)
}

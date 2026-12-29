/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalView

/** Maximum wall time a transition holds at 0 before starting regardless (`SteadyStartTicks.holdLimit`). */
const val STEADY_START_HOLD_LIMIT_MS = 200L

@Composable
fun rememberFrameDurationMs(): Float {
	val view = LocalView.current
	return remember(view) {
		@Suppress("DEPRECATION")
		val rate = view.display?.refreshRate ?: 0f
		if (rate > 0f) 1000f / rate else 1000f / 60f
	}
}

private const val LATE_FRAME_THRESHOLD = 2.5f
private const val MAX_ABSORBED_LATE_FRAMES = 3

/**
 * Waits out up to 3 slow Frame 0 shader/layout frames (strictly capped at [maxHoldMs])
 * before launching heavy entrance `Animatable`s so cold opens don't drop frames.
 */
suspend fun awaitSteadyTransitionStart(
	frameDurationMs: Float = 16.6667f,
	maxHoldMs: Long = STEADY_START_HOLD_LIMIT_MS,
	holdWhile: () -> Boolean = { false },
) {
	val startNanos = withFrameNanos { it }
	val limitNanos = maxHoldMs.coerceAtLeast(0L) * 1_000_000L
	val lateStepNanos = (frameDurationMs * LATE_FRAME_THRESHOLD * 1_000_000f).toLong()
	var prevNanos = startNanos
	var absorbedLate = 0

	while (true) {
		if (prevNanos - startNanos >= limitNanos) break
		val waitingOnReady = holdWhile()
		val shouldCheckSettledFrame = waitingOnReady || absorbedLate == 0
		if (!shouldCheckSettledFrame) break

		val nowNanos = withFrameNanos { it }
		val stepNanos = nowNanos - prevNanos
		prevNanos = nowNanos

		if (!waitingOnReady) {
			if (stepNanos > lateStepNanos && absorbedLate < MAX_ABSORBED_LATE_FRAMES) {
				absorbedLate++
			} else {
				break
			}
		}
	}
}

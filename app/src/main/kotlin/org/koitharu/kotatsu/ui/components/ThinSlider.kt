/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.koitharu.kotatsu.ui.motion.MornyeMotion
import org.koitharu.kotatsu.ui.motion.rememberMotionPace
import org.koitharu.kotatsu.ui.motion.rememberReduceMotion

fun computeThinSliderFraction(
	touchX: Float,
	widthPx: Float,
	isRtl: Boolean = false,
): Float {
	if (!touchX.isFinite() || !widthPx.isFinite() || widthPx <= 0f) return 0f
	val raw = (touchX / widthPx).coerceIn(0f, 1f)
	return if (isRtl) 1f - raw else raw
}

/**
 * Crisp Apple Music / iOS 26 hairline capsule scrubber: swells organically under the finger and
 * settles back cleanly when released, without Material thumb clutter.
 */
@Composable
fun ThinSlider(
	value: Float,
	onValueChange: (Float) -> Unit,
	modifier: Modifier = Modifier,
	onValueChangeFinished: (() -> Unit)? = null,
	isRtl: Boolean = LocalLayoutDirection.current == LayoutDirection.Rtl,
	idleHeight: Dp = 6.dp,
	activeHeight: Dp = 11.dp,
	activeColor: Color = Color.White.copy(alpha = 0.94f),
	inactiveColor: Color = Color.White.copy(alpha = 0.24f),
	tickCount: Int = 0,
	tickColor: Color = Color.White.copy(alpha = 0.35f),
	enabled: Boolean = true,
) {
	var dragging by remember { mutableStateOf(false) }
	LaunchedEffect(enabled) {
		if (!enabled) dragging = false
	}
	val reduceMotion = rememberReduceMotion()
	val pace = rememberMotionPace()
	val currentOnValueChange by rememberUpdatedState(onValueChange)
	val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
	val currentValue = value.coerceIn(0f, 1f)

	val height by animateDpAsState(
		targetValue = if (dragging) activeHeight else idleHeight,
		animationSpec = if (reduceMotion) snap() else MornyeMotion.snappySpring(pace),
		label = "thinSliderHeight",
	)

	Box(
		modifier = modifier
			.fillMaxWidth()
			.height(activeHeight + 20.dp)
			.pointerInput(enabled, isRtl) {
				if (!enabled) return@pointerInput
				awaitEachGesture {
					val down = awaitFirstDown(requireUnconsumed = false)
					dragging = true
					currentOnValueChange(
						computeThinSliderFraction(
							touchX = down.position.x,
							widthPx = size.width.toFloat(),
							isRtl = isRtl,
						),
					)
					while (true) {
						val event = awaitPointerEvent()
						val pointer = event.changes.firstOrNull { it.id == down.id } ?: break
						if (!pointer.pressed) {
							pointer.consume()
							break
						}
						if (pointer.positionChanged()) {
							currentOnValueChange(
								computeThinSliderFraction(
									touchX = pointer.position.x,
									widthPx = size.width.toFloat(),
									isRtl = isRtl,
								),
							)
							pointer.consume()
						}
					}
					dragging = false
					currentOnFinished?.invoke()
				}
			},
		contentAlignment = Alignment.Center,
	) {
		Canvas(
			modifier = Modifier
				.fillMaxWidth()
				.height(height),
		) {
			val w = size.width
			val h = size.height
			if (w <= 0f || h <= 0f) return@Canvas
			val radius = CornerRadius(h / 2f, h / 2f)
			drawRoundRect(
				color = inactiveColor,
				size = size,
				cornerRadius = radius,
			)
			val clamped = currentValue.coerceIn(0f, 1f)
			if (clamped > 0f) {
				val fillW = (w * clamped).coerceIn(h.coerceAtMost(w), w)
				val topLeftX = if (isRtl) (w - fillW).coerceAtLeast(0f) else 0f
				drawRoundRect(
					color = activeColor,
					topLeft = Offset(topLeftX, 0f),
					size = Size(fillW, h),
					cornerRadius = radius,
				)
			}
			if (tickCount in 2..36 && w > h * tickCount) {
				val stepRadius = (h * 0.16f).coerceIn(1f, 3f)
				for (i in 1 until tickCount - 1) {
					val frac = i / (tickCount - 1f)
					val cx = if (isRtl) w * (1f - frac) else w * frac
					if ((isRtl && cx < w * (1f - clamped)) || (!isRtl && cx > w * clamped)) {
						drawCircle(
							color = tickColor,
							radius = stepRadius,
							center = Offset(cx, h / 2f),
						)
					}
				}
			}
		}
	}
}

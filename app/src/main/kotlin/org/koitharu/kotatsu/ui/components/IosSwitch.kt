/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.koitharu.kotatsu.ui.haptics.Haptic
import org.koitharu.kotatsu.ui.haptics.rememberHaptics
import org.koitharu.kotatsu.ui.motion.MornyeMotion
import org.koitharu.kotatsu.ui.motion.PROGRESS_VISIBILITY_THRESHOLD
import org.koitharu.kotatsu.ui.motion.rememberMotionPace
import org.koitharu.kotatsu.ui.motion.rememberReduceMotion
import kotlin.math.abs

/**
 * iOS 26 green capsule toggle with stretching white pill thumb on press/drag scrub and haptics.
 */
@Composable
fun IosSwitch(
	checked: Boolean,
	onCheckedChange: ((Boolean) -> Unit)?,
	modifier: Modifier = Modifier,
	@Suppress("UNUSED_PARAMETER") thumbContent: (@Composable () -> Unit)? = null,
	enabled: Boolean = true,
	@Suppress("UNUSED_PARAMETER") colors: SwitchColors? = null,
) {
	val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
	val reduceMotion = rememberReduceMotion()
	val pace = rememberMotionPace()
	val viewConfig = LocalViewConfiguration.current
	val interaction = remember { MutableInteractionSource() }
	val pressed by interaction.collectIsPressedAsState()
	var dragging by remember { mutableStateOf(false) }
	var dragFraction by remember { mutableStateOf<Float?>(null) }

	val effectiveFraction = dragFraction ?: if (checked) 1f else 0f
	val position by animateFloatAsState(
		targetValue = effectiveFraction,
		animationSpec = when {
			reduceMotion || dragging -> snap()
			else -> MornyeMotion.snappySpring(pace, visibilityThreshold = PROGRESS_VISIBILITY_THRESHOLD)
		},
		label = "iosSwitchThumb",
	)
	val stretch by animateFloatAsState(
		targetValue = if ((pressed || dragging) && enabled && !reduceMotion) 1.20f else 1f,
		animationSpec = if (reduceMotion) snap() else MornyeMotion.glassPressSpring(pace),
		label = "iosSwitchStretch",
	)
	val visualChecked = (dragFraction?.let { it >= 0.5f }) ?: checked
	val track by animateColorAsState(
		targetValue = when {
			visualChecked && dark -> Color(0xFF30D158)
			visualChecked -> Color(0xFF34C759)
			else -> Color(0xFF8E8E93).copy(alpha = if (dark) 0.36f else 0.22f)
		},
		animationSpec = if (reduceMotion) snap() else MornyeMotion.effectsFastSpring(pace),
		label = "iosSwitchTrack",
	)
	val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr

	val haptics = rememberHaptics()
	var settled by remember { mutableStateOf(false) }
	LaunchedEffect(checked) {
		if (settled) haptics.play(if (checked) Haptic.ToggleOn else Haptic.ToggleOff)
		settled = true
	}

	Box(
		modifier = modifier
			.graphicsLayer { alpha = if (enabled) 1f else 0.45f }
			.then(
				if (onCheckedChange != null) {
					Modifier
						.minimumInteractiveComponentSize()
						.toggleable(
							value = checked,
							enabled = enabled,
							interactionSource = interaction,
							indication = null,
							role = Role.Switch,
							onValueChange = onCheckedChange,
						)
				} else {
					Modifier
				},
			)
			.size(TrackWidth, TrackHeight)
			.clip(CircleShape)
			.background(track)
			.pointerInput(enabled, onCheckedChange, checked, ltr) {
				if (!enabled || onCheckedChange == null) return@pointerInput
				val travel = (TrackWidth - ThumbWidth - ThumbPadding * 2).toPx().coerceAtLeast(1f)
				val slop = viewConfig.touchSlop
				awaitEachGesture {
					val down = awaitFirstDown(requireUnconsumed = false)
					var totalDx = 0f
					var totalDy = 0f
					var dragStarted = false
					var lastTicked = checked
					while (true) {
						val event = awaitPointerEvent()
						val change = event.changes.firstOrNull { it.id == down.id } ?: break
						if (!change.pressed) {
							if (dragStarted) {
								change.consume()
								val finalChecked = (dragFraction ?: effectiveFraction) >= 0.5f
								dragging = false
								dragFraction = null
								if (finalChecked != checked) {
									onCheckedChange(finalChecked)
								}
							}
							break
						}
						val delta = change.positionChange()
						if (!dragStarted) {
							totalDx += delta.x
							totalDy += delta.y
							if (abs(totalDy) > slop && abs(totalDy) > abs(totalDx)) break
							if (abs(totalDx) > slop) {
								dragStarted = true
								dragging = true
								change.consume()
							}
						} else {
							totalDx += delta.x
							change.consume()
						}
						if (dragStarted) {
							val dir = if (ltr) 1f else -1f
							val next = ((if (checked) 1f else 0f) + (totalDx * dir) / travel).coerceIn(0f, 1f)
							dragFraction = next
							val nextChecked = next >= 0.5f
							if (nextChecked != lastTicked) {
								haptics.play(Haptic.Tick)
								lastTicked = nextChecked
							}
						}
					}
				}
			},
		contentAlignment = Alignment.CenterStart,
	) {
		Box(
			Modifier
				.graphicsLayer {
					val travel = (TrackWidth - ThumbWidth - ThumbPadding * 2).toPx()
					val x = ThumbPadding.toPx() + travel * position
					translationX = if (ltr) x else -x
					transformOrigin = TransformOrigin(
						if (dragging) 0.5f else if (checked == ltr) 1f else 0f,
						0.5f,
					)
					scaleX = stretch
				}
				.size(ThumbWidth, ThumbHeight)
				.shadow(2.dp, CircleShape)
				.background(Color.White, CircleShape),
		)
	}
}

private val TrackWidth = 64.dp
private val TrackHeight = 28.dp
private val ThumbWidth = 40.dp
private val ThumbHeight = 24.dp
private val ThumbPadding = 2.dp

/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import org.koitharu.kotatsu.ui.motion.MornyeMotion
import org.koitharu.kotatsu.ui.motion.rememberMotionPace
import org.koitharu.kotatsu.ui.motion.rememberReduceMotion

const val MORNYE_DIALOG_ENTER_INITIAL_SCALE: Float = 0.92f
const val MORNYE_MENU_PANEL_INITIAL_SCALE: Float = 0.84f

data class MornyeDialogPose(
	val scale: Float,
	val contentAlpha: Float,
	val scrimAlpha: Float,
)

fun computeMornyeDialogPose(
	progress: Float,
	reduceMotion: Boolean,
	initialScale: Float = MORNYE_DIALOG_ENTER_INITIAL_SCALE,
): MornyeDialogPose {
	val p = progress.coerceIn(0f, 1f)
	val scale = if (reduceMotion) 1f else lerp(initialScale, 1f, p)
	return MornyeDialogPose(
		scale = scale,
		contentAlpha = p,
		scrimAlpha = p,
	)
}

@Composable
fun rememberMornyeDialogProgress(
	visible: Boolean,
	reduceMotion: Boolean = rememberReduceMotion(),
	pace: Float = rememberMotionPace(),
): Float {
	val progress = remember { Animatable(if (visible && reduceMotion) 1f else 0f) }
	LaunchedEffect(visible, reduceMotion) {
		if (visible) {
			if (reduceMotion) {
				progress.animateTo(1f, tween(durationMillis = 120, easing = LinearEasing))
			} else {
				progress.animateTo(1f, MornyeMotion.glassMorphSpring(pace))
			}
		} else {
			progress.animateTo(
				0f,
				if (reduceMotion) {
					tween(durationMillis = 90, easing = LinearEasing)
				} else {
					MornyeMotion.fastLeavingSpec(pace)
				},
			)
		}
	}
	return progress.value
}

/**
 * Animated modal dialog scrim + card container using Mornye's [MornyeMotion.glassMorphSpring]
 * entrance (0.92x -> 1.0x) and [MornyeMotion.fastLeavingSpec] exit.
 */
@Composable
fun MornyeDialogOverlay(
	visible: Boolean,
	onDismissRequest: () -> Unit,
	modifier: Modifier = Modifier,
	scrimColor: Color = Color.Black.copy(alpha = 0.45f),
	dismissOnClickOutside: Boolean = true,
	contentAlignment: Alignment = Alignment.Center,
	initialScale: Float = MORNYE_DIALOG_ENTER_INITIAL_SCALE,
	content: @Composable BoxScope.() -> Unit,
) {
	var retainedVisible by remember { mutableStateOf(visible) }
	if (visible) retainedVisible = true
	if (!retainedVisible && !visible) return

	val reduceMotion = rememberReduceMotion()
	val pace = rememberMotionPace()
	val frameMs = rememberFrameDurationMs()
	val progress = remember { Animatable(0f) }
	ObserveOverlayUnderlay(key = "mornye_dialog", transitionActive = progress.isRunning)

	LaunchedEffect(visible, reduceMotion) {
		if (visible) {
			if (!reduceMotion && progress.value == 0f) {
				awaitSteadyTransitionStart(frameDurationMs = frameMs, maxHoldMs = 60L)
			}
			progress.animateTo(
				1f,
				if (reduceMotion) tween(durationMillis = 120, easing = LinearEasing)
				else MornyeMotion.glassMorphSpring(pace),
			)
		} else {
			progress.animateTo(
				0f,
				if (reduceMotion) tween(durationMillis = 90, easing = LinearEasing)
				else MornyeMotion.fastLeavingSpec(pace),
			)
			retainedVisible = false
		}
	}

	BackHandler(enabled = visible, onBack = onDismissRequest)

	val pose = computeMornyeDialogPose(
		progress = progress.value,
		reduceMotion = reduceMotion,
		initialScale = initialScale,
	)

	Box(
		modifier = modifier.fillMaxSize(),
		contentAlignment = contentAlignment,
	) {
		Box(
			modifier = Modifier
				.fillMaxSize()
				.graphicsLayer { alpha = pose.scrimAlpha }
				.background(scrimColor)
				.then(
					if (dismissOnClickOutside && visible) {
						Modifier.clickable(
							interactionSource = remember { MutableInteractionSource() },
							indication = null,
							onClick = onDismissRequest,
						)
					} else {
						Modifier
					},
				),
		)
		Box(
			modifier = Modifier
				.mornyeDialogCardEntrance(
					progress = progress.value,
					reduceMotion = reduceMotion,
					initialScale = initialScale,
				),
			content = content,
		)
	}
}

fun Modifier.mornyeDialogCardEntrance(
	progress: Float,
	reduceMotion: Boolean,
	initialScale: Float = MORNYE_DIALOG_ENTER_INITIAL_SCALE,
	transformOrigin: TransformOrigin = TransformOrigin.Center,
): Modifier = graphicsLayer {
	val pose = computeMornyeDialogPose(
		progress = progress,
		reduceMotion = reduceMotion,
		initialScale = initialScale,
	)
	this.transformOrigin = transformOrigin
	scaleX = pose.scale
	scaleY = pose.scale
	alpha = pose.contentAlpha
}

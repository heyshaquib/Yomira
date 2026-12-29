/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

private const val UNDERLAY_REST_SCALE = 1.0f
private const val UNDERLAY_DEPTH_SCALE = 0.94f
private const val UNDERLAY_MAX_CORNER_DP = 18f
private const val UNDERLAY_MAX_SCRIM_ALPHA = 0.48f

@Immutable
data class UnderlayVisualState(
	val scale: Float,
	val cornerDp: Float,
	val scrimAlpha: Float,
)

fun computeUnderlayVisualState(depth: Float, reduceMotion: Boolean): UnderlayVisualState {
	val clamped = if (depth.isFinite()) depth.coerceIn(0f, 1f) else 0f
	val scale = if (reduceMotion || clamped <= 0f) {
		UNDERLAY_REST_SCALE
	} else {
		lerp(UNDERLAY_REST_SCALE, UNDERLAY_DEPTH_SCALE, clamped)
	}
	val cornerDp = if (reduceMotion || clamped <= 0.001f) {
		0f
	} else {
		lerp(0f, UNDERLAY_MAX_CORNER_DP, clamped)
	}
	val scrimAlpha = (clamped * UNDERLAY_MAX_SCRIM_ALPHA).coerceIn(0f, UNDERLAY_MAX_SCRIM_ALPHA)
	return UnderlayVisualState(
		scale = scale,
		cornerDp = cornerDp,
		scrimAlpha = scrimAlpha,
	)
}

fun computeUnderlayTranslationYPx(
	visualScale: Float,
	heightPx: Float,
	statusBarPx: Float,
	extraGapPx: Float,
): Float {
	val shiftFactor = ((UNDERLAY_REST_SCALE - visualScale) / (UNDERLAY_REST_SCALE - UNDERLAY_DEPTH_SCALE))
		.coerceIn(0f, 1f)
	if (shiftFactor <= 0f || statusBarPx <= 0f) return 0f
	val naturalTop = heightPx * (1f - visualScale) * 0.5f
	val desiredTop = (statusBarPx + extraGapPx) * shiftFactor
	return (desiredTop - naturalTop).coerceAtLeast(0f)
}

@Stable
class OverlayUnderlayController {
	private data class OverlayEntry(
		val depth: Float,
		val transitionActive: Boolean,
		val depthProvider: (() -> Float)? = null,
	)

	private val entries = LinkedHashMap<Any, OverlayEntry>()
	private var hasLiveProviders by mutableStateOf(false)

	var depthProgress by mutableFloatStateOf(0f)
		private set

	var isTransitionActive by mutableStateOf(false)
		private set

	var userTouchedUnderlay by mutableStateOf(false)
		private set

	val pauseBars: Boolean
		get() = isTransitionActive && !userTouchedUnderlay

	fun liveDepthProgress(): Float {
		if (!hasLiveProviders) return depthProgress
		var maxDepth = depthProgress
		for (entry in entries.values) {
			val raw = entry.depthProvider?.invoke() ?: continue
			val normalized = if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0f
			if (normalized > maxDepth) maxDepth = normalized
		}
		return maxDepth
	}

	fun update(
		key: Any,
		depth: Float = 0f,
		transitionActive: Boolean = false,
		depthProvider: (() -> Float)? = null,
	) {
		val normalizedDepth = if (depth.isFinite()) depth.coerceIn(0f, 1f) else 0f
		if (depthProvider == null && normalizedDepth <= 0f && !transitionActive) {
			remove(key)
			return
		}
		val next = OverlayEntry(
			depth = normalizedDepth,
			transitionActive = transitionActive,
			depthProvider = depthProvider,
		)
		if (entries[key] != next) {
			entries[key] = next
			recompute()
		}
	}

	fun remove(key: Any) {
		if (entries.remove(key) != null) {
			recompute()
		}
	}

	fun onUnderlayTouch() {
		if (isTransitionActive && !userTouchedUnderlay) {
			userTouchedUnderlay = true
		}
	}

	private fun recompute() {
		var maxDepth = 0f
		var active = false
		var live = false
		for (entry in entries.values) {
			if (entry.depth > maxDepth) maxDepth = entry.depth
			if (entry.transitionActive) active = true
			if (entry.depthProvider != null) live = true
		}
		hasLiveProviders = live
		depthProgress = maxDepth
		isTransitionActive = active
		if (!active) {
			userTouchedUnderlay = false
		}
	}
}

val LocalOverlayUnderlayController = compositionLocalOf<OverlayUnderlayController?> { null }

@Composable
fun ObserveOverlayUnderlay(
	key: Any,
	depth: Float = 0f,
	transitionActive: Boolean = false,
) {
	val controller = LocalOverlayUnderlayController.current ?: return
	SideEffect {
		controller.update(key = key, depth = depth, transitionActive = transitionActive)
	}
	DisposableEffect(controller, key) {
		onDispose { controller.remove(key) }
	}
}

@Composable
fun OverlayUnderlayContainer(
	controller: OverlayUnderlayController,
	reduceMotion: Boolean,
	modifier: Modifier = Modifier,
	enabled: Boolean = true,
	content: @Composable () -> Unit,
) {
	val density = LocalDensity.current
	val statusBarPx = stableStatusBarInsets().getTop(density).toFloat()

	Box(
		modifier = modifier
			.pointerInput(controller, enabled) {
				if (!enabled) return@pointerInput
				awaitPointerEventScope {
					while (true) {
						val event = awaitPointerEvent(PointerEventPass.Initial)
						if (controller.isTransitionActive && event.changes.any { it.pressed }) {
							controller.onUnderlayTouch()
						}
					}
				}
			}
			.graphicsLayer {
				val depth = if (enabled) controller.liveDepthProgress() else 0f
				val visual = computeUnderlayVisualState(
					depth = depth,
					reduceMotion = reduceMotion,
				)
				scaleX = visual.scale
				scaleY = visual.scale
				transformOrigin = TransformOrigin.Center
				translationY = computeUnderlayTranslationYPx(
					visualScale = visual.scale,
					heightPx = size.height,
					statusBarPx = statusBarPx,
					extraGapPx = 1.dp.toPx(),
				)
				if (visual.cornerDp > 0.01f) {
					shape = RoundedCornerShape(visual.cornerDp.dp)
					clip = true
					compositingStrategy = CompositingStrategy.Offscreen
				} else {
					clip = false
					compositingStrategy = CompositingStrategy.Auto
				}
			},
	) {
		content()
		Box(
			Modifier
				.fillMaxSize()
				.drawBehind {
					if (!enabled) return@drawBehind
					val alpha = computeUnderlayVisualState(
						depth = controller.liveDepthProgress(),
						reduceMotion = reduceMotion,
					).scrimAlpha
					if (alpha > 0.001f) {
						drawRect(Color.Black.copy(alpha = alpha))
					}
				},
		)
	}
}

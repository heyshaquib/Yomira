/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import dev.chrisbanes.haze.HazeState
import org.koitharu.kotatsu.ui.motion.MornyeMotion
import org.koitharu.kotatsu.ui.motion.PROGRESS_VISIBILITY_THRESHOLD
import org.koitharu.kotatsu.ui.motion.rememberMotionPace
import org.koitharu.kotatsu.ui.motion.rememberReduceMotion

const val LATCHED_POPUP_MIN_SCALE: Float = 0.84f
private const val LATCHED_PIVOT_EDGE_FRACTION: Float = 0.86f
private const val REDUCE_ENTER_MS = 120
private const val REDUCE_EXIT_MS = 100

data class LatchedPopupPose(
	val alpha: Float,
	val scale: Float,
	val pivotX: Float,
	val pivotY: Float,
)

fun computeLatchedPopupPose(
	progress: Float,
	placedAbove: Boolean,
	alignEnd: Boolean = true,
	isRtl: Boolean = false,
	reduceMotion: Boolean,
): LatchedPopupPose {
	val p = progress.coerceIn(0f, 1f)
	val alpha = if (reduceMotion) p else (p * 1.45f).coerceIn(0f, 1f)
	val scale = if (reduceMotion) 1f else lerp(LATCHED_POPUP_MIN_SCALE, 1f, p)
	val rawPivotX = if (alignEnd) LATCHED_PIVOT_EDGE_FRACTION else 1f - LATCHED_PIVOT_EDGE_FRACTION
	return LatchedPopupPose(
		alpha = alpha,
		scale = scale,
		pivotX = if (isRtl) 1f - rawPivotX else rawPivotX,
		pivotY = if (placedAbove) 1f else 0f,
	)
}

fun resolveLatchedPopupPosition(
	anchorBounds: IntRect,
	windowSize: IntSize,
	layoutDirection: LayoutDirection,
	popupContentSize: IntSize,
	alignEnd: Boolean = true,
	gapPx: Int = 18,
	marginPx: Int = 16,
): Pair<IntOffset, Boolean> {
	val safeMarginX = marginPx.coerceAtLeast(0)
	val maxLeft = (windowSize.width - safeMarginX - popupContentSize.width).coerceAtLeast(safeMarginX)
	val useLeftEdge = if (layoutDirection == LayoutDirection.Rtl) alignEnd else !alignEnd
	val rawX = if (useLeftEdge) {
		anchorBounds.left
	} else {
		anchorBounds.right - popupContentSize.width
	}
	val x = rawX.coerceIn(safeMarginX, maxLeft)
	val aboveY = anchorBounds.top - gapPx - popupContentSize.height
	val placedAbove = aboveY >= safeMarginX
	val maxBottomY = (windowSize.height - safeMarginX - popupContentSize.height).coerceAtLeast(safeMarginX)
	val y = if (placedAbove) {
		aboveY
	} else {
		(anchorBounds.bottom + gapPx).coerceIn(safeMarginX, maxBottomY)
	}
	return IntOffset(x, y) to placedAbove
}

private class LatchedPopupPositionProvider(
	private val alignEnd: Boolean,
	private val gapPx: Int,
	private val marginPx: Int,
) : PopupPositionProvider {
	@Volatile
	var placedAbove: Boolean = true
		private set

	override fun calculatePosition(
		anchorBounds: IntRect,
		windowSize: IntSize,
		layoutDirection: LayoutDirection,
		popupContentSize: IntSize,
	): IntOffset {
		val (offset, above) = resolveLatchedPopupPosition(
			anchorBounds = anchorBounds,
			windowSize = windowSize,
			layoutDirection = layoutDirection,
			popupContentSize = popupContentSize,
			alignEnd = alignEnd,
			gapPx = gapPx,
			marginPx = marginPx,
		)
		placedAbove = above
		return offset
	}
}

/**
 * Anchored reader control popup that **latches** [state] through exit animations and scales/fades
 * smoothly back toward the tapped anchor button via [MornyeMotion.fastLeavingSpec] so closing popups
 * never collapse to `0x0` or snap off to the side.
 */
@Composable
fun <T : Any> LatchedReaderPopup(
	state: T?,
	onDismissRequest: () -> Unit,
	modifier: Modifier = Modifier,
	alignEnd: Boolean = true,
	hazeState: HazeState? = null,
	content: @Composable BoxScope.(target: T, interactive: Boolean) -> Unit,
) {
	var shownState by remember { mutableStateOf<T?>(null) }
	if (state != null) {
		SideEffect { shownState = state }
	}
	val wantPopup = state != null
	var mounted by remember { mutableStateOf(false) }
	if (wantPopup && !mounted) {
		mounted = true
	}

	val progress = remember { Animatable(0f) }
	val reduceMotion = rememberReduceMotion()
	val pace = rememberMotionPace()
	val layoutDirection = LocalLayoutDirection.current
	val density = LocalDensity.current
	val gapPx = with(density) { 10.dp.roundToPx() }
	val marginPx = with(density) { 12.dp.roundToPx() }

	LaunchedEffect(wantPopup, reduceMotion, pace) {
		if (wantPopup) {
			val spec = if (reduceMotion) {
				tween<Float>(durationMillis = REDUCE_ENTER_MS, easing = LinearEasing)
			} else {
				MornyeMotion.fastSpring(pace, PROGRESS_VISIBILITY_THRESHOLD)
			}
			progress.animateTo(1f, spec)
		} else if (mounted) {
			if (progress.value > 0f) {
				val spec = if (reduceMotion) {
					tween<Float>(durationMillis = REDUCE_EXIT_MS, easing = LinearEasing)
				} else {
					MornyeMotion.fastLeavingSpec<Float>(pace)
				}
				progress.animateTo(0f, spec)
			}
			mounted = false
			shownState = null
		}
	}

	val target = shownState ?: return
	if (!mounted) return

	val positionProvider = remember(alignEnd, gapPx, marginPx) {
		LatchedPopupPositionProvider(alignEnd = alignEnd, gapPx = gapPx, marginPx = marginPx)
	}
	val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
	val menuColors = iosMenuColors()
	val panelShape = remember { ContinuousCornerShape(24.dp) }
	val shadowShape = remember { RoundedCornerShape(24.dp) }
	val backdrop = LocalAppBackdrop.current
	val useGlass = LocalLiquidGlassEnabled.current && isGlassSupported()
	val reduceBlur = rememberReduceDynamicBlur()

	Popup(
		popupPositionProvider = positionProvider,
		onDismissRequest = onDismissRequest,
		properties = PopupProperties(focusable = true, clippingEnabled = false),
	) {
		var popupHeightPx by remember { mutableIntStateOf(0) }
		val panelFill = menuColors.fill.copy(
			alpha = when {
				reduceBlur -> 0.96f
				backdrop != null && useGlass -> if (dark) 0.78f else 0.84f
				hazeState != null -> if (dark) 0.78f else 0.84f
				else -> 0.95f
			},
		)
		val surfaceMod = when {
			!reduceBlur && hazeState != null -> Modifier
				.clip(panelShape)
				.liveMenuFrost(state = hazeState, fill = menuColors.fill, alpha = panelFill.alpha)
			!reduceBlur && useGlass && backdrop != null -> Modifier
				.menuBackdropFrost(backdrop = backdrop, shape = panelShape, fill = panelFill)
				.liquidGlassRim(panelShape)
			else -> Modifier
				.clip(panelShape)
				.background(panelFill)
				.then(if (useGlass && !reduceBlur) Modifier.liquidGlassRim(panelShape) else Modifier)
		}
		Box(
			modifier = modifier
				.onGloballyPositioned { popupHeightPx = it.size.height }
				.graphicsLayer {
					// Keep pivot stable even if content hasn't laid out on frame 0
					val pose = computeLatchedPopupPose(
						progress = progress.value,
						placedAbove = positionProvider.placedAbove,
						alignEnd = alignEnd,
						isRtl = layoutDirection == LayoutDirection.Rtl,
						reduceMotion = reduceMotion,
					)
					alpha = pose.alpha
					if (popupHeightPx > 0 || reduceMotion) {
						scaleX = pose.scale
						scaleY = pose.scale
						transformOrigin = TransformOrigin(pose.pivotX, pose.pivotY)
					}
				}
				.iosMenuShadow(shadowShape)
				.then(surfaceMod)
				.border(0.5.dp, menuColors.rim, panelShape),
		) {
			content(target, wantPopup)
		}
	}
}

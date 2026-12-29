/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.koitharu.kotatsu.ui.motion.CardZoomAnchor
import org.koitharu.kotatsu.ui.motion.MornyeMotion
import org.koitharu.kotatsu.ui.motion.rememberMotionPace
import org.koitharu.kotatsu.ui.motion.rememberReduceMotion
import kotlin.math.abs

private val CUPERTINO_LEADING_SHADOW_WIDTH = 12.dp
private val CUPERTINO_EDGE_SWIPE_WIDTH = 24.dp
private val CUPERTINO_EDGE_FLING_VELOCITY = 900.dp
private const val CUPERTINO_PARALLAX_FRACTION = 0.33f
private const val CUPERTINO_UNDERLAY_SCRIM_ALPHA = 0.14f
private const val CUPERTINO_LEADING_SHADOW_ALPHA = 0.18f
private const val CUPERTINO_PREDICTIVE_BACK_MAX_SCRUB = 0.85f
private const val CUPERTINO_SWIPE_COMMIT_THRESHOLD = 0.35f
private const val NAV_SLIDE_SETTLE_THRESHOLD = 0.002f
private const val NAV_ZOOM_SETTLE_THRESHOLD = 0.0035f

enum class CupertinoTransitionKind {
	HORIZONTAL,
	CARD_ZOOM,
	FADE,
	INSTANT,
}

@Immutable
data class CupertinoSlideLayout(
	val underneathOffsetPx: Float,
	val topOffsetPx: Float,
	val underneathScrimAlpha: Float,
	val leadingShadowAlpha: Float,
	val topAlpha: Float,
)

private data class ActiveSlidePair<T>(
	val underneath: T,
	val top: T,
	val kind: CupertinoTransitionKind,
	val isPop: Boolean,
	val zoomAnchor: CardZoomAnchor? = null,
	val pairIdentity: String = "",
)

private class NavStackTracker<T>(
	var committedStack: List<T>,
	var committedKeys: List<Any>,
)

fun computeCupertinoSlideLayout(
	topPresence: Float,
	containerWidthPx: Float,
	rtlSign: Float,
	kind: CupertinoTransitionKind = CupertinoTransitionKind.HORIZONTAL,
): CupertinoSlideLayout {
	val clamped = if (topPresence.isFinite()) topPresence.coerceIn(0f, 1f) else 1f
	return when (kind) {
		CupertinoTransitionKind.INSTANT, CupertinoTransitionKind.CARD_ZOOM -> CupertinoSlideLayout(
			underneathOffsetPx = 0f,
			topOffsetPx = 0f,
			underneathScrimAlpha = 0f,
			leadingShadowAlpha = 0f,
			topAlpha = 1f,
		)

		CupertinoTransitionKind.FADE -> CupertinoSlideLayout(
			underneathOffsetPx = 0f,
			topOffsetPx = 0f,
			underneathScrimAlpha = 0f,
			leadingShadowAlpha = 0f,
			topAlpha = clamped,
		)

		CupertinoTransitionKind.HORIZONTAL -> {
			val topOffset = containerWidthPx * rtlSign * (1f - clamped)
			val underOffset = -containerWidthPx * CUPERTINO_PARALLAX_FRACTION * rtlSign * clamped
			val activeShadow = if (clamped in 0.002f..0.998f) {
				CUPERTINO_LEADING_SHADOW_ALPHA * (1f - clamped * 0.25f)
			} else {
				0f
			}
			CupertinoSlideLayout(
				underneathOffsetPx = underOffset,
				topOffsetPx = topOffset,
				underneathScrimAlpha = CUPERTINO_UNDERLAY_SCRIM_ALPHA * clamped,
				leadingShadowAlpha = activeShadow,
				topAlpha = 1f,
			)
		}
	}
}

fun computeCupertinoPredictivePresence(backProgress: Float): Float {
	val clamped = if (backProgress.isFinite()) backProgress.coerceIn(0f, 1f) else 0f
	return (1f - clamped * CUPERTINO_PREDICTIVE_BACK_MAX_SCRUB).coerceIn(0f, 1f)
}

fun isInLeadingEdgeZone(
	pointerX: Float,
	containerWidthPx: Float,
	edgeZonePx: Float,
	isRtl: Boolean,
): Boolean = if (isRtl) {
	pointerX >= (containerWidthPx - edgeZonePx)
} else {
	pointerX <= edgeZonePx
}

fun shouldCommitLeadingEdgeSwipe(
	topPresence: Float,
	velocityXPxPerSec: Float,
	rtlSign: Float,
	velocityThresholdPx: Float,
): Boolean {
	val directionalVelocity = velocityXPxPerSec * rtlSign
	if (directionalVelocity < -velocityThresholdPx * 0.5f) return false
	if (directionalVelocity >= velocityThresholdPx && topPresence < 0.96f) return true
	return (1f - topPresence) >= CUPERTINO_SWIPE_COMMIT_THRESHOLD
}

@Composable
fun <T> CupertinoSlideNavHost(
	stack: List<T>,
	itemKey: (T) -> Any,
	modifier: Modifier = Modifier,
	transitionKindBetween: (underneath: T, top: T) -> CupertinoTransitionKind = { _, _ ->
		CupertinoTransitionKind.HORIZONTAL
	},
	resolveZoomAnchor: (top: T, isPop: Boolean) -> CardZoomAnchor? = { _, _ -> null },
	canInteractivePop: (top: T) -> Boolean = { true },
	canBackPop: Boolean = true,
	underlayPauseKey: Any = "cupertino_slide_nav",
	onBackAttempt: () -> Unit,
	onVisualTopChanged: ((T) -> Unit)? = null,
	onTransitionActiveChanged: ((Boolean) -> Unit)? = null,
	onActiveKeysChanged: ((Set<Any>) -> Unit)? = null,
	pageBackground: @Composable (T) -> Color = { MaterialTheme.colorScheme.background },
	content: @Composable (T) -> Unit,
) {
	if (stack.isEmpty()) return

	val scope = rememberCoroutineScope()
	val density = LocalDensity.current
	val layoutDirection = LocalLayoutDirection.current
	val isRtl = layoutDirection == LayoutDirection.Rtl
	val rtlSign = if (isRtl) -1f else 1f
	val viewConfig = LocalViewConfiguration.current
	val reduceMotion = rememberReduceMotion()
	val pace = rememberMotionPace()

	val currentTop = stack.last()
	val currentKey = itemKey(currentTop)
	val currentUnderneath = stack.getOrNull(stack.lastIndex - 1)
	val stackKeys = stack.map(itemKey)

	val stackTracker = remember { NavStackTracker(stack, stackKeys) }
	var activePair by remember { mutableStateOf<ActiveSlidePair<T>?>(null) }
	var interactiveScrubActive by remember { mutableStateOf(false) }
	var skipPopKey by remember { mutableStateOf<Any?>(null) }
	val topPresence = remember { Animatable(1f) }
	val zoomSwipePreview = remember { Animatable(0f) }
	var hostOriginInWindow by remember { mutableStateOf(Offset.Zero) }
	var hostSize by remember { mutableStateOf(IntSize.Zero) }

	val latestStack by rememberUpdatedState(stack)
	val latestOnBackAttempt by rememberUpdatedState(onBackAttempt)
	val latestOnVisualTopChanged by rememberUpdatedState(onVisualTopChanged)
	val latestOnTransitionActiveChanged by rememberUpdatedState(onTransitionActiveChanged)
	val latestOnActiveKeysChanged by rememberUpdatedState(onActiveKeysChanged)
	val latestContent by rememberUpdatedState(content)

	val stackChanged = stackTracker.committedKeys != stackKeys
	val isSkippedPopFrame = stackChanged && skipPopKey != null && skipPopKey == currentKey
	val pendingPair: ActiveSlidePair<T>? = if (
		stackChanged &&
		!isSkippedPopFrame &&
		!interactiveScrubActive &&
		!reduceMotion
	) {
		val oldStack = stackTracker.committedStack
		val oldKeys = stackTracker.committedKeys
		val prevTop = oldStack.lastOrNull()
		val prevKey = prevTop?.let(itemKey)
		val prevIndexOfNewTop = oldKeys.indexOf(currentKey)
		val isPop = prevTop != null &&
			prevKey != currentKey &&
			prevIndexOfNewTop in 0 until oldKeys.lastIndex
		if (prevTop == null || prevKey == currentKey) {
			null
		} else {
			val underItem = if (isPop) currentTop else prevTop
			val topItem = if (isPop) prevTop else currentTop
			val kind = transitionKindBetween(underItem, topItem)
			if (kind == CupertinoTransitionKind.INSTANT) {
				null
			} else {
				val anchor = if (kind == CupertinoTransitionKind.CARD_ZOOM) {
					resolveZoomAnchor(topItem, isPop)
				} else {
					null
				}
				ActiveSlidePair(
					underneath = underItem,
					top = topItem,
					kind = kind,
					isPop = isPop,
					zoomAnchor = anchor,
					pairIdentity = "${itemKey(underItem)}->${itemKey(topItem)}",
				)
			}
		}
	} else {
		null
	}

	val renderPair: ActiveSlidePair<T>? = when {
		isSkippedPopFrame -> null
		pendingPair != null -> pendingPair
		else -> activePair
	}
	val hasCommittedRenderPair = renderPair != null &&
		activePair?.pairIdentity == renderPair.pairIdentity &&
		activePair?.isPop == renderPair.isPop
	val samePairReversal = renderPair != null &&
		activePair?.pairIdentity == renderPair.pairIdentity &&
		activePair?.isPop != renderPair.isPop

	fun resolveFramePresence(): Float = when {
		renderPair == null -> 1f
		hasCommittedRenderPair || samePairReversal -> topPresence.value
		renderPair.isPop -> 1f
		else -> 0f
	}

	SideEffect {
		val keep = HashSet<Any>(stackKeys.size + 4)
		keep.addAll(stackKeys)
		renderPair?.let {
			keep.add(itemKey(it.underneath))
			keep.add(itemKey(it.top))
		}
		activePair?.let {
			keep.add(itemKey(it.underneath))
			keep.add(itemKey(it.top))
		}
		latestOnActiveKeysChanged?.invoke(keep)
	}

	val isTransitionActive = renderPair != null || interactiveScrubActive
	ObserveOverlayUnderlay(
		key = underlayPauseKey,
		depth = 0f,
		transitionActive = isTransitionActive,
	)
	LaunchedEffect(currentKey, isTransitionActive) {
		latestOnTransitionActiveChanged?.invoke(isTransitionActive)
	}

	val navVisualTop by remember(currentTop, renderPair, hasCommittedRenderPair, samePairReversal) {
		derivedStateOf {
			val pair = renderPair ?: return@derivedStateOf currentTop
			val p = resolveFramePresence()
			when (pair.kind) {
				CupertinoTransitionKind.INSTANT -> if (pair.isPop) pair.underneath else pair.top
				CupertinoTransitionKind.CARD_ZOOM -> {
					val threshold = if (pair.isPop) 0.22f else 0.25f
					if (p >= threshold) pair.top else pair.underneath
				}
				else -> if (p >= 0.45f) pair.top else pair.underneath
			}
		}
	}
	LaunchedEffect(navVisualTop) {
		latestOnVisualTopChanged?.invoke(navVisualTop)
	}

	LaunchedEffect(stackKeys) {
		val oldKeys = stackTracker.committedKeys
		if (oldKeys == stackKeys) return@LaunchedEffect

		if (skipPopKey != null && skipPopKey == currentKey) {
			skipPopKey = null
			activePair = null
			zoomSwipePreview.snapTo(0f)
			topPresence.snapTo(1f)
			stackTracker.committedStack = stack
			stackTracker.committedKeys = stackKeys
			return@LaunchedEffect
		}
		skipPopKey = null

		val targetPair = pendingPair
		val continueMidFlight = targetPair != null &&
			activePair?.pairIdentity == targetPair.pairIdentity
		stackTracker.committedStack = stack
		stackTracker.committedKeys = stackKeys

		if (targetPair == null || reduceMotion) {
			activePair = null
			zoomSwipePreview.snapTo(0f)
			topPresence.snapTo(1f)
			return@LaunchedEffect
		}

		if (!continueMidFlight) {
			zoomSwipePreview.snapTo(0f)
			topPresence.snapTo(if (targetPair.isPop) 1f else 0f)
		}
		activePair = targetPair
		if (!continueMidFlight) {
			withFrameNanos { }
		}
		val spec = when (targetPair.kind) {
			CupertinoTransitionKind.FADE -> if (targetPair.isPop) {
				MornyeMotion.effectsFastSpring(pace, NAV_ZOOM_SETTLE_THRESHOLD)
			} else {
				MornyeMotion.effectsSpring(pace, NAV_ZOOM_SETTLE_THRESHOLD)
			}
			CupertinoTransitionKind.CARD_ZOOM -> MornyeMotion.standardSpring(pace, NAV_ZOOM_SETTLE_THRESHOLD)
			else -> MornyeMotion.standardSpring(pace, NAV_SLIDE_SETTLE_THRESHOLD)
		}
		topPresence.animateTo(
			targetValue = if (targetPair.isPop) 0f else 1f,
			animationSpec = spec,
		)
		activePair = null
		zoomSwipePreview.snapTo(0f)
		topPresence.snapTo(1f)
	}

	val topKind = if (stack.size > 1 && currentUnderneath != null) {
		transitionKindBetween(currentUnderneath, currentTop)
	} else {
		CupertinoTransitionKind.INSTANT
	}

	val allowHorizontalScrub = canBackPop &&
		stack.size > 1 &&
		currentUnderneath != null &&
		topKind == CupertinoTransitionKind.HORIZONTAL &&
		canInteractivePop(currentTop)

	val allowZoomPredictive = canBackPop &&
		stack.size > 1 &&
		currentUnderneath != null &&
		topKind == CupertinoTransitionKind.CARD_ZOOM &&
		canInteractivePop(currentTop)

	val allowAnyPredictive = allowHorizontalScrub || allowZoomPredictive

	BackHandler(enabled = canBackPop && stack.size > 1 && !allowAnyPredictive && !interactiveScrubActive) {
		latestOnBackAttempt()
	}

	PredictiveBackHandler(enabled = allowAnyPredictive && (!interactiveScrubActive || activePair != null)) { events: Flow<BackEventCompat> ->
		val under = latestStack.getOrNull(latestStack.lastIndex - 1) ?: return@PredictiveBackHandler
		val top = latestStack.last()
		val kind = transitionKindBetween(under, top)
		if (reduceMotion) {
			events.collect { }
			latestOnBackAttempt()
			return@PredictiveBackHandler
		}
		interactiveScrubActive = true
		var receivedPreviewEvent = false
		if (kind == CupertinoTransitionKind.CARD_ZOOM) {
			val anchor = resolveZoomAnchor(top, true)
			activePair = ActiveSlidePair(
				underneath = under,
				top = top,
				kind = CupertinoTransitionKind.CARD_ZOOM,
				isPop = true,
				zoomAnchor = anchor,
				pairIdentity = "${itemKey(under)}->${itemKey(top)}",
			)
			topPresence.snapTo(1f)
			zoomSwipePreview.snapTo(0f)
			try {
				events.collect { event ->
					receivedPreviewEvent = true
					zoomSwipePreview.snapTo(computeCardZoomPredictivePreview(event.progress))
				}
				val liveReturnAnchor = resolveZoomAnchor(top, true)
				if (liveReturnAnchor != null && liveReturnAnchor != anchor) {
					activePair = activePair?.copy(zoomAnchor = liveReturnAnchor)
				}
				if (!receivedPreviewEvent) {
					withFrameNanos { }
				}
				topPresence.animateTo(
					targetValue = 0f,
					animationSpec = MornyeMotion.standardSpring(pace, NAV_ZOOM_SETTLE_THRESHOLD),
				)
				zoomSwipePreview.snapTo(0f)
				skipPopKey = itemKey(under)
				interactiveScrubActive = false
				latestOnBackAttempt()
			} catch (e: CancellationException) {
				scope.launch {
					if (zoomSwipePreview.value > 0f) {
						zoomSwipePreview.animateTo(
							targetValue = 0f,
							animationSpec = MornyeMotion.standardSpring(pace, NAV_ZOOM_SETTLE_THRESHOLD),
						)
					}
					interactiveScrubActive = false
					activePair = null
				}
				throw e
			}
		} else {
			activePair = ActiveSlidePair(
				underneath = under,
				top = top,
				kind = CupertinoTransitionKind.HORIZONTAL,
				isPop = true,
				pairIdentity = "${itemKey(under)}->${itemKey(top)}",
			)
			topPresence.snapTo(1f)
			zoomSwipePreview.snapTo(0f)
			try {
				events.collect { event ->
					receivedPreviewEvent = true
					topPresence.snapTo(computeCupertinoPredictivePresence(event.progress))
				}
				if (!receivedPreviewEvent) {
					withFrameNanos { }
				}
				topPresence.animateTo(
					targetValue = 0f,
					animationSpec = MornyeMotion.standardSpring(pace, NAV_SLIDE_SETTLE_THRESHOLD),
				)
				skipPopKey = itemKey(under)
				interactiveScrubActive = false
				latestOnBackAttempt()
			} catch (e: CancellationException) {
				scope.launch {
					if (topPresence.value < 1f) {
						topPresence.animateTo(
							targetValue = 1f,
							animationSpec = MornyeMotion.standardSpring(pace, NAV_SLIDE_SETTLE_THRESHOLD),
						)
					}
					interactiveScrubActive = false
					activePair = null
				}
				throw e
			}
		}
	}

	val edgeZonePx = with(density) { CUPERTINO_EDGE_SWIPE_WIDTH.toPx() }
	val flingVelocityPx = with(density) { CUPERTINO_EDGE_FLING_VELOCITY.toPx() }
	val touchSlop = viewConfig.touchSlop

	Box(
		modifier = modifier
			.fillMaxSize()
			.onPlaced {
				hostOriginInWindow = it.positionInWindow()
				hostSize = it.size
			}
			.pointerInput(allowHorizontalScrub, reduceMotion, pace, isRtl, currentKey) {
				if (!allowHorizontalScrub) return@pointerInput
				val containerWidthPx = size.width.toFloat().coerceAtLeast(1f)
				awaitEachGesture {
					val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
					if (!isInLeadingEdgeZone(down.position.x, containerWidthPx, edgeZonePx, isRtl)) {
						return@awaitEachGesture
					}
					val under = latestStack.getOrNull(latestStack.lastIndex - 1) ?: return@awaitEachGesture
					val top = latestStack.last()

					var dragStarted = false
					var totalDx = 0f
					var totalDy = 0f
					val velocityTracker = VelocityTracker()
					velocityTracker.addPosition(down.uptimeMillis, down.position)

					while (true) {
						val event = awaitPointerEvent(PointerEventPass.Initial)
						val change = event.changes.firstOrNull { it.id == down.id } ?: break
						if (!change.pressed) {
							if (dragStarted) {
								val velocityX = velocityTracker.calculateVelocity().x
								val commit = shouldCommitLeadingEdgeSwipe(
									topPresence = topPresence.value,
									velocityXPxPerSec = velocityX,
									rtlSign = rtlSign,
									velocityThresholdPx = flingVelocityPx,
								)
								scope.launch {
									if (commit) {
										if (!reduceMotion) {
											val initialVel = -(abs(velocityX) / containerWidthPx).coerceIn(0f, 8f)
											topPresence.animateTo(
												targetValue = 0f,
												animationSpec = MornyeMotion.standardSpring(pace, NAV_SLIDE_SETTLE_THRESHOLD),
												initialVelocity = initialVel,
											)
										} else {
											topPresence.snapTo(0f)
										}
										skipPopKey = itemKey(under)
										interactiveScrubActive = false
										latestOnBackAttempt()
									} else {
										if (!reduceMotion) {
											topPresence.animateTo(
												1f,
												MornyeMotion.standardSpring(pace, NAV_SLIDE_SETTLE_THRESHOLD),
											)
										} else {
											topPresence.snapTo(1f)
										}
										interactiveScrubActive = false
										activePair = null
									}
								}
							}
							break
						}

						val delta = change.positionChange()
						velocityTracker.addPosition(change.uptimeMillis, change.position)
						if (!dragStarted) {
							totalDx += delta.x
							totalDy += delta.y
							val directionalDx = totalDx * rtlSign
							if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx)) {
								break
							}
							if (directionalDx > touchSlop && abs(totalDx) > abs(totalDy) * 1.15f) {
								dragStarted = true
								interactiveScrubActive = true
								activePair = ActiveSlidePair(
									underneath = under,
									top = top,
									kind = CupertinoTransitionKind.HORIZONTAL,
									isPop = true,
									pairIdentity = "${itemKey(under)}->${itemKey(top)}",
								)
								change.consume()
								scope.launch {
									val presence = (1f - directionalDx / containerWidthPx).coerceIn(0f, 1f)
									topPresence.snapTo(presence)
								}
							}
						} else {
							totalDx += delta.x
							change.consume()
							val presence = (1f - (totalDx * rtlSign) / containerWidthPx).coerceIn(0f, 1f)
							scope.launch { topPresence.snapTo(presence) }
						}
					}
				}
			},
	) {
		val widthPx = hostSize.width.toFloat().coerceAtLeast(1f)
		val heightPx = hostSize.height.toFloat().coerceAtLeast(1f)
		val pair = renderPair
		val mountedItems = remember(pair, currentTop) {
			if (pair == null) {
				listOf(currentTop)
			} else {
				listOf(pair.underneath, pair.top).distinctBy(itemKey)
			}
		}

		mountedItems.forEach { item ->
			val k = itemKey(item)
			key(k) {
				val isPairTop = pair != null && itemKey(pair.top) == k
				val isPairUnder = pair != null && itemKey(pair.underneath) == k
				val pairKind = pair?.kind ?: CupertinoTransitionKind.HORIZONTAL
				val isCardZoom = pair != null && pairKind == CupertinoTransitionKind.CARD_ZOOM
				val anchor = if (isCardZoom) pair.zoomAnchor else null
				val cardInHost = remember(anchor, hostOriginInWindow) {
					anchor?.boundsInWindow?.translate(-hostOriginInWindow.x, -hostOriginInWindow.y)
				}
				val cardCornerPx = remember(anchor, density) { resolveCardZoomCornerPx(anchor, density) }
				val hostSizeFloat = Size(widthPx, heightPx)
				val isClosingZoom = isCardZoom && pair.isPop

				fun currentZoomPose(): CardZoomPose = computeCardZoomPose(
					topPresence = resolveFramePresence(),
					hostSize = hostSizeFloat,
					cardInHost = cardInHost,
					cardCornerPx = cardCornerPx,
					swipePreview = zoomSwipePreview.value,
					rtlSign = rtlSign,
					isClosing = isClosingZoom,
				)

				fun currentSlideLayout(): CupertinoSlideLayout = computeCupertinoSlideLayout(
					topPresence = resolveFramePresence(),
					containerWidthPx = widthPx,
					rtlSign = rtlSign,
					kind = pairKind,
				)

				val pageBg = if (!isPairTop) Color.Transparent else pageBackground(item)
				Box(
					modifier = Modifier
						.fillMaxSize()
						.graphicsLayer {
							if (pair == null) {
								scaleX = 1f
								scaleY = 1f
								translationX = 0f
								translationY = 0f
								clip = false
								alpha = 1f
							} else if (isCardZoom) {
								if (isPairTop) {
									val pose = currentZoomPose()
									scaleX = pose.scale
									scaleY = pose.scale
									translationX = pose.translationX
									translationY = pose.translationY
									transformOrigin = TransformOrigin(0.5f, 0f)
									shape = if (pose.clipActive) {
										CardZoomClipShape(
											heightFraction = pose.clipHeightFraction,
											cornerRadiusPx = pose.cornerRadiusPx,
										)
									} else {
										RectangleShape
									}
									clip = pose.clipActive
									alpha = pose.contentAlpha
								} else {
									scaleX = 1f
									scaleY = 1f
									translationX = 0f
									translationY = 0f
									clip = false
									alpha = 1f
								}
							} else {
								val layout = currentSlideLayout()
								scaleX = 1f
								scaleY = 1f
								clip = false
								if (isPairTop) {
									translationX = layout.topOffsetPx
									alpha = layout.topAlpha
								} else if (isPairUnder) {
									translationX = layout.underneathOffsetPx
									alpha = 1f
								} else {
									translationX = 0f
									alpha = 1f
								}
							}
						}
						.background(pageBg)
						.drawWithContent {
							drawContent()
							if (isPairUnder) {
								val a = if (isCardZoom) {
									currentZoomPose().scrimAlpha
								} else {
									currentSlideLayout().underneathScrimAlpha
								}
								if (a > 0.001f) {
									drawRect(Color.Black.copy(alpha = a))
								}
							}
						},
				) {
					latestContent(item)
				}
			}
		}

		if (pair != null && pair.kind != CupertinoTransitionKind.CARD_ZOOM) {
			val pairKind = pair.kind
			val shadowWidthPx = with(density) { CUPERTINO_LEADING_SHADOW_WIDTH.toPx() }
			val shadowBrush = remember(isRtl) {
				val colors = if (isRtl) {
					listOf(Color.Black.copy(alpha = CUPERTINO_LEADING_SHADOW_ALPHA), Color.Transparent)
				} else {
					listOf(Color.Transparent, Color.Black.copy(alpha = CUPERTINO_LEADING_SHADOW_ALPHA))
				}
				Brush.horizontalGradient(colors)
			}
			Box(
				Modifier
					.width(CUPERTINO_LEADING_SHADOW_WIDTH)
					.fillMaxHeight()
					.graphicsLayer {
						val layout = computeCupertinoSlideLayout(
							topPresence = resolveFramePresence(),
							containerWidthPx = widthPx,
							rtlSign = rtlSign,
							kind = pairKind,
						)
						alpha = (layout.leadingShadowAlpha / CUPERTINO_LEADING_SHADOW_ALPHA).coerceIn(0f, 1f)
						translationX = if (isRtl) {
							widthPx + layout.topOffsetPx
						} else {
							layout.topOffsetPx - shadowWidthPx
						}
					}
					.background(shadowBrush),
			)
		}
	}
}

/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Indication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Snapshot of a held card or row in window coordinates, lifted onto a frosted plate in [HeldContextMenu].
 */
@Stable
class HeldItem internal constructor(
	val bounds: Rect,
) {
	var image: ImageBitmap? by mutableStateOf(null)
		internal set
}

object LongPressOrigin {
	private var held: HeldItem? = null
	private var recordedAt = 0L

	internal var capturing: Rect? by mutableStateOf(null)

	internal fun record(item: HeldItem) {
		held = item
		recordedAt = System.nanoTime()
	}

	fun consume(): HeldItem? {
		val item = held?.takeIf { System.nanoTime() - recordedAt < FRESH_NANOS }
		held = null
		return item
	}

	private const val FRESH_NANOS = 600_000_000L
}

@Composable
fun rememberHeldItemCapture(
	liftPadding: PaddingValues = NoLiftPadding,
): HeldItemCapture {
	val capture = remember { HoldCaptureState() }
	val graphicsContext = LocalGraphicsContext.current
	val scope = rememberCoroutineScope()
	val density = LocalDensity.current
	val layoutDirection = LocalLayoutDirection.current
	return remember(capture, graphicsContext, scope, density, layoutDirection, liftPadding) {
		HeldItemCapture(
			state = capture,
			captureNow = {
				capture.coordinates?.takeIf { it.isAttached }?.let { coordinates ->
					val whole = Rect(coordinates.positionInWindow(), coordinates.size.toSize())
					with(density) {
						capture.trimLeft = liftPadding.calculateLeftPadding(layoutDirection).toPx()
						capture.trimRight = liftPadding.calculateRightPadding(layoutDirection).toPx()
					}
					val item = HeldItem(
						Rect(whole.left + capture.trimLeft, whole.top, whole.right - capture.trimRight, whole.bottom),
					)
					LongPressOrigin.record(item)
					LongPressOrigin.capturing = item.bounds
					capture.pending = item
					capture.requests++
				}
			},
			finishDraw = { contentScope ->
				val request = capture.requests
				if (request != capture.handled) {
					capture.handled = request
					val item = capture.pending
					capture.pending = null
					if (item != null) {
						val layer = graphicsContext.createGraphicsLayer()
						val trimLeft = capture.trimLeft
						val width = (contentScope.size.width - trimLeft - capture.trimRight).roundToInt().coerceAtLeast(1)
						val height = contentScope.size.height.roundToInt().coerceAtLeast(1)
						layer.record(
							density = density,
							layoutDirection = layoutDirection,
							size = IntSize(width, height),
						) {
							// Bind layer's Canvas, Size, Density, and GraphicsLayer into contentScope so
							// nested graphicsLayer/RenderNode modifiers draw into the offscreen layer
							// instead of back onto the screen canvas.
							val recordContext = drawContext
							val hostContext = contentScope.drawContext
							val prevCanvas = hostContext.canvas
							val prevSize = hostContext.size
							val prevLayer = hostContext.graphicsLayer
							val prevDensity = hostContext.density
							val prevDirection = hostContext.layoutDirection
							hostContext.canvas = recordContext.canvas
							hostContext.size = recordContext.size
							hostContext.graphicsLayer = layer
							hostContext.density = recordContext.density
							hostContext.layoutDirection = recordContext.layoutDirection
							try {
								translate(left = -trimLeft) { contentScope.drawContent() }
							} finally {
								hostContext.canvas = prevCanvas
								hostContext.size = prevSize
								hostContext.graphicsLayer = prevLayer
								hostContext.density = prevDensity
								hostContext.layoutDirection = prevDirection
							}
						}
						scope.launch {
							try {
								item.image = layer.toImageBitmap()
							} finally {
								graphicsContext.releaseGraphicsLayer(layer)
								if (LongPressOrigin.capturing == item.bounds) LongPressOrigin.capturing = null
							}
						}
					}
				}
			},
		)
	}
}

class HeldItemCapture internal constructor(
	internal val state: HoldCaptureState,
	private val captureNow: () -> Unit,
	private val finishDraw: (contentScope: ContentDrawScope) -> Unit,
) {
	fun capture() = captureNow()

	internal fun handleDraw(contentScope: ContentDrawScope) {
		val request = state.requests
		if (request == state.handled) return
		finishDraw(contentScope)
	}
}

/**
 * Passive capture modifier for components that already drive long-press with their own gesture detector
 * (e.g., drag-and-drop manga cards): captures the visual preview cleanly without consuming events.
 */
@Composable
fun Modifier.longPressHoldCapture(
	key: Any? = Unit,
	liftPadding: PaddingValues = NoLiftPadding,
	enabled: Boolean = true,
): Modifier {
	if (!enabled) return this
	val capture = rememberHeldItemCapture(liftPadding = liftPadding)
	return this
		.onPlaced { capture.state.coordinates = it }
		.pointerInput(key, enabled) {
			awaitEachGesture {
				val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
				val captureDelayMs = (viewConfiguration.longPressTimeoutMillis - 40L).coerceAtLeast(80L)
				val touchSlop = viewConfiguration.touchSlop
				var cancelled = false
				withTimeoutOrNull(captureDelayMs) {
					while (true) {
						val event = awaitPointerEvent(PointerEventPass.Initial)
						val change = event.changes.firstOrNull { it.id == down.id }
						if (change == null || !change.pressed) {
							cancelled = true
							break
						}
						val d = change.position - down.position
						if (hypot(d.x, d.y) > touchSlop) {
							cancelled = true
							break
						}
					}
				}
				if (!cancelled) {
					capture.capture()
				}
			}
		}
		.drawWithContent {
			drawContent()
			capture.handleDraw(this)
		}
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.longPressMenuClickable(
	onClick: () -> Unit,
	onLongClick: (() -> Unit)?,
	enabled: Boolean = true,
	liftPadding: PaddingValues = NoLiftPadding,
	interactionSource: MutableInteractionSource? = null,
	indication: Indication? = null,
	useDefaultIndication: Boolean = true,
): Modifier {
	val capture = rememberHeldItemCapture(liftPadding = liftPadding)
	val longClick = onLongClick?.let { held ->
		{
			capture.capture()
			held()
		}
	}
	val clickableModifier = if (useDefaultIndication) {
		Modifier.combinedClickable(enabled = enabled, onClick = onClick, onLongClick = longClick)
	} else {
		Modifier.combinedClickable(
			interactionSource = interactionSource ?: remember { MutableInteractionSource() },
			indication = indication,
			enabled = enabled,
			onClick = onClick,
			onLongClick = longClick,
		)
	}
	return this
		.onPlaced { capture.state.coordinates = it }
		.then(clickableModifier)
		.drawWithContent {
			drawContent()
			capture.handleDraw(this)
		}
}

internal class HoldCaptureState {
	var coordinates: LayoutCoordinates? = null
	var pending: HeldItem? = null
	var trimLeft = 0f
	var trimRight = 0f
	var requests by mutableIntStateOf(0)
	var handled = 0
}

private val NoLiftPadding = PaddingValues()

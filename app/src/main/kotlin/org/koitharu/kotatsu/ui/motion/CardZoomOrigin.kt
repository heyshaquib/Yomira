/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.motion

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.abs

fun mangaZoomKey(mangaId: Long): String = "manga:$mangaId"

/** Window-space origin geometry captured from a card that launches a Series Details screen. */
@Immutable
data class CardZoomAnchor(
	val browseId: String,
	val boundsInWindow: Rect,
	val cornerRadiusDp: Float,
	val isCircle: Boolean = false,
	val recordedAtNanos: Long = System.nanoTime(),
)

private class LiveCardSlot(
	val token: Any,
	var coordinates: LayoutCoordinates?,
	var cornerRadiusDp: Float,
	var isCircle: Boolean,
)

private class CardCoordHolder {
	var coordinates: LayoutCoordinates? = null
}

/**
 * Coordinates tapped cover card bounds (`boundsInWindow` + corner radius) across Compose lists/shelves
 * so `DetailsExpressiveScreen` expands directly from the tapped card and shrinks back into it.
 */
object CardZoomOrigin {
	private const val FRESH_NANOS = 3_000_000_000L

	private val liveSlots = LinkedHashMap<String, MutableList<LiveCardSlot>>()
	private var lastTapped: CardZoomAnchor? = null

	fun registerSlot(
		token: Any,
		browseId: String,
		coordinates: LayoutCoordinates,
		cornerRadiusDp: Float,
		isCircle: Boolean,
	) {
		val list = liveSlots.getOrPut(browseId) { mutableListOf() }
		val existing = list.firstOrNull { it.token === token }
		if (existing != null) {
			existing.coordinates = coordinates
			existing.cornerRadiusDp = cornerRadiusDp
			existing.isCircle = isCircle
		} else {
			list += LiveCardSlot(token, coordinates, cornerRadiusDp, isCircle)
		}
	}

	fun unregisterSlot(token: Any, browseId: String) {
		val list = liveSlots[browseId] ?: return
		list.removeAll { it.token === token }
		if (list.isEmpty()) liveSlots.remove(browseId)
	}

	fun recordTap(
		browseId: String,
		boundsInWindow: Rect,
		cornerRadiusDp: Float,
		isCircle: Boolean = false,
	) {
		if (boundsInWindow.width <= 0f || boundsInWindow.height <= 0f) return
		lastTapped = CardZoomAnchor(
			browseId = browseId,
			boundsInWindow = boundsInWindow,
			cornerRadiusDp = cornerRadiusDp,
			isCircle = isCircle,
		)
	}

	fun recordTapFromView(mangaId: Long, view: android.view.View?, cornerRadiusDp: Float = 14f) {
		if (view == null || !view.isAttachedToWindow || view.width <= 0 || view.height <= 0) return
		val loc = IntArray(2)
		view.getLocationInWindow(loc)
		val left = loc[0].toFloat()
		val top = loc[1].toFloat()
		recordTap(
			browseId = mangaZoomKey(mangaId),
			boundsInWindow = Rect(left, top, left + view.width, top + view.height),
			cornerRadiusDp = cornerRadiusDp,
			isCircle = false,
		)
	}

	fun consumeTap(browseId: String): CardZoomAnchor? {
		val tap = lastTapped ?: return null
		if (tap.browseId != browseId) return null
		if (System.nanoTime() - tap.recordedAtNanos > FRESH_NANOS) {
			lastTapped = null
			return null
		}
		lastTapped = null
		return tap
	}

	fun peekTap(browseId: String): CardZoomAnchor? {
		val tap = lastTapped ?: return null
		if (tap.browseId != browseId) return null
		if (System.nanoTime() - tap.recordedAtNanos > FRESH_NANOS) {
			lastTapped = null
			return null
		}
		return tap
	}

	fun resolveReturnTarget(browseId: String, fallback: CardZoomAnchor?): CardZoomAnchor? {
		val live = liveSlots[browseId].orEmpty().lastOrNull { slot ->
			slot.coordinates?.unclippedWindowBounds() != null
		}
		val bounds = live?.coordinates?.unclippedWindowBounds()
		if (live != null && bounds != null) {
			return CardZoomAnchor(
				browseId = browseId,
				boundsInWindow = bounds,
				cornerRadiusDp = live.cornerRadiusDp,
				isCircle = live.isCircle,
			)
		}
		return fallback
	}

	fun clearIfTappedFor(browseId: String) {
		if (lastTapped?.browseId == browseId) {
			lastTapped = null
		}
	}
}

private fun LayoutCoordinates.unclippedWindowBounds(): Rect? {
	if (!isAttached) return null
	val visible = boundsInWindow()
	if (visible.width <= 4f || visible.height <= 4f) return null
	val topLeft = positionInWindow()
	val sz = size.toSize()
	if (sz.width <= 1f || sz.height <= 1f) return null
	return Rect(topLeft, sz)
}

@Composable
fun Modifier.cardZoomSource(
	mangaId: Long?,
	cornerRadius: Dp = 14.dp,
	isCircle: Boolean = false,
): Modifier = cardZoomSource(
	browseId = mangaId?.let(::mangaZoomKey),
	cornerRadius = cornerRadius,
	isCircle = isCircle,
)

@Composable
fun Modifier.cardZoomSource(
	browseId: String?,
	cornerRadius: Dp = 14.dp,
	isCircle: Boolean = false,
): Modifier {
	val cleanId = browseId?.takeIf { it.isNotBlank() } ?: return this
	val token = remember(cleanId) { Any() }
	val coordHolder = remember(cleanId) { CardCoordHolder() }
	val touchSlop = LocalViewConfiguration.current.touchSlop

	DisposableEffect(cleanId, token) {
		onDispose { CardZoomOrigin.unregisterSlot(token, cleanId) }
	}

	return this
		.onGloballyPositioned { coords ->
			coordHolder.coordinates = coords
			if (coords.isAttached) {
				CardZoomOrigin.registerSlot(
					token = token,
					browseId = cleanId,
					coordinates = coords,
					cornerRadiusDp = cornerRadius.value,
					isCircle = isCircle,
				)
			}
		}
		.recordCardZoomTapGesture(
			browseId = cleanId,
			touchSlop = touchSlop,
			resolveAnchor = {
				coordHolder.coordinates?.unclippedWindowBounds()?.let { bounds ->
					CardZoomAnchor(
						browseId = cleanId,
						boundsInWindow = bounds,
						cornerRadiusDp = cornerRadius.value,
						isCircle = isCircle,
					)
				}
			},
		)
}

@Composable
fun Modifier.cardZoomTapTarget(mangaId: Long?): Modifier =
	cardZoomTapTarget(mangaId?.let(::mangaZoomKey))

@Composable
fun Modifier.cardZoomTapTarget(browseId: String?): Modifier {
	val cleanId = browseId?.takeIf { it.isNotBlank() } ?: return this
	val touchSlop = LocalViewConfiguration.current.touchSlop
	return recordCardZoomTapGesture(
		browseId = cleanId,
		touchSlop = touchSlop,
		resolveAnchor = { CardZoomOrigin.resolveReturnTarget(cleanId, fallback = null) },
	)
}

private fun Modifier.recordCardZoomTapGesture(
	browseId: String,
	touchSlop: Float,
	resolveAnchor: () -> CardZoomAnchor?,
): Modifier = pointerInput(browseId, touchSlop) {
	awaitEachGesture {
		val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
		resolveAnchor()?.let { anchor ->
			CardZoomOrigin.recordTap(
				browseId = anchor.browseId,
				boundsInWindow = anchor.boundsInWindow,
				cornerRadiusDp = anchor.cornerRadiusDp,
				isCircle = anchor.isCircle,
			)
		}
		var totalDx = 0f
		var totalDy = 0f
		var dragged = false
		while (true) {
			val event = awaitPointerEvent(PointerEventPass.Initial)
			val change = event.changes.firstOrNull { it.id == down.id } ?: break
			if (!change.pressed) {
				if (!dragged) {
					resolveAnchor()?.let { anchor ->
						CardZoomOrigin.recordTap(
							browseId = anchor.browseId,
							boundsInWindow = anchor.boundsInWindow,
							cornerRadiusDp = anchor.cornerRadiusDp,
							isCircle = anchor.isCircle,
						)
					}
				}
				break
			}
			val delta = change.positionChange()
			totalDx += delta.x
			totalDy += delta.y
			if (!dragged && (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop)) {
				dragged = true
				CardZoomOrigin.clearIfTappedFor(browseId)
			}
		}
	}
}

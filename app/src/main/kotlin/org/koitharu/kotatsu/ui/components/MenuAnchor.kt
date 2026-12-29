/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import org.koitharu.kotatsu.ui.motion.MORNYE_MENU_RETURN_COMPRESS_MS
import org.koitharu.kotatsu.ui.motion.MORNYE_MENU_RETURN_MIN_SCALE
import org.koitharu.kotatsu.ui.motion.MornyeMotion
import org.koitharu.kotatsu.ui.motion.rememberMotionPace
import org.koitharu.kotatsu.ui.motion.rememberReduceMotion

@Immutable
data class ConsumedMenuAnchor(
	val bounds: Rect,
	val id: Long,
)

/**
 * Tracks the button or overflow icon bounds that opened a contextual menu so [IosMenuPopover]
 * can grow directly out of its edge and compress back on close.
 */
object MenuAnchor {
	private var bounds: Rect? = null
	private var anchorId: Long = 0L
	private var recordedAt = 0L
	private var nextAnchorId = 1L

	internal var returningAnchorId by mutableLongStateOf(0L)
		private set
	internal var returningSeq by mutableIntStateOf(0)
		private set

	internal fun nextId(): Long = synchronized(this) { nextAnchorId++ }

	internal fun record(bounds: Rect, id: Long = 0L) {
		this.bounds = bounds
		this.anchorId = id
		recordedAt = System.nanoTime()
	}

	fun consumeAnchored(): ConsumedMenuAnchor? {
		val anchor = bounds?.takeIf { System.nanoTime() - recordedAt < FRESH_NANOS }
		val id = if (anchor != null) anchorId else 0L
		bounds = null
		anchorId = 0L
		return anchor?.let { ConsumedMenuAnchor(bounds = it, id = id) }
	}

	fun consume(): Rect? = consumeAnchored()?.bounds

	fun triggerReturn(id: Long) {
		if (id <= 0L) return
		returningAnchorId = id
		returningSeq++
	}

	private const val FRESH_NANOS = 3_000_000_000L
}

@Composable
fun Modifier.menuAnchor(): Modifier {
	val anchor = remember { AnchorCoordinates() }
	val anchorId = remember { MenuAnchor.nextId() }
	val returnScale = remember { Animatable(1f) }
	val reduceMotion = rememberReduceMotion()
	val pace = rememberMotionPace()
	val shouldReturn = !reduceMotion &&
		MenuAnchor.returningAnchorId == anchorId &&
		MenuAnchor.returningSeq > 0
	LaunchedEffect(reduceMotion) {
		if (reduceMotion && returnScale.value != 1f) {
			returnScale.snapTo(1f)
		}
	}
	LaunchedEffect(if (shouldReturn) MenuAnchor.returningSeq else 0) {
		if (!shouldReturn) return@LaunchedEffect
		returnScale.snapTo(1f)
		returnScale.animateTo(
			targetValue = MORNYE_MENU_RETURN_MIN_SCALE,
			animationSpec = tween(
				durationMillis = MornyeMotion.scaleMillis(MORNYE_MENU_RETURN_COMPRESS_MS, pace),
				easing = FastOutSlowInEasing,
			),
		)
		returnScale.animateTo(1f, MornyeMotion.snappySpring(pace))
	}
	return this
		.graphicsLayer {
			val scale = if (reduceMotion) 1f else returnScale.value
			if (scale != 1f) {
				scaleX = scale
				scaleY = scale
			}
		}
		.onPlaced { anchor.coordinates = it }
		.pointerInput(anchorId) {
			awaitEachGesture {
				awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
				anchor.coordinates?.takeIf { it.isAttached }?.let { MenuAnchor.record(it.boundsInWindow(), anchorId) }
			}
		}
}

private class AnchorCoordinates {
	var coordinates: LayoutCoordinates? = null
}

/**
 * Excludes an item's trailing menu button from the picture captured by [longPressMenuClickable]
 * so the lifted preview renders cleanly without a redundant action glyph.
 */
@Composable
fun Modifier.leftOutOfHeldPicture(): Modifier {
	val position = remember { HeldPosition() }
	return this
		.layout { measurable, constraints ->
			val placeable = measurable.measure(constraints)
			val capturing = LongPressOrigin.capturing
			if (capturing != null && position.center?.let(capturing::contains) == true) {
				layout(0, placeable.height) {}
			} else {
				layout(placeable.width, placeable.height) { placeable.place(0, 0) }
			}
		}
		.onPlaced { position.center = it.boundsInWindow().center }
}

private class HeldPosition {
	var center: Offset? = null
}

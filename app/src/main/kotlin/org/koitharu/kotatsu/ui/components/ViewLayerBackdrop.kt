package org.koitharu.kotatsu.ui.components

import android.graphics.Outline
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewTreeObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Density
import org.koitharu.kotatsu.ui.components.backdrop.Backdrop
import kotlin.math.roundToInt

/**
 * Hardware-friendly [Backdrop] adapter that replays an Android [View] subtree (such as
 * `MainActivity`'s `FragmentContainerView`) into `Kyant0/backdrop`'s scaled offscreen `RenderNode`
 * whenever Liquid Glass elements sit above legacy XML/Fragment content.
 */
@Composable
fun rememberViewBackdrop(
	targetView: View?,
	fallbackColor: Color,
	enabled: Boolean = true,
): Backdrop? {
	if (targetView == null || !enabled) return null
	val tick = remember(targetView) { mutableLongStateOf(0L) }
	DisposableEffect(targetView) {
		val observer = ViewTreeObserver.OnPreDrawListener {
			tick.longValue = tick.longValue + 1L
			true
		}
		targetView.viewTreeObserver.addOnPreDrawListener(observer)
		onDispose {
			val vto = targetView.viewTreeObserver
			if (vto.isAlive) {
				vto.removeOnPreDrawListener(observer)
			}
		}
	}
	return remember(targetView, fallbackColor) {
		ViewLayerBackdrop(targetView = targetView, fallbackColor = fallbackColor, tick = tick)
	}
}

@Immutable
private class ViewLayerBackdrop(
	private val targetView: View,
	private val fallbackColor: Color,
	private val tick: MutableLongState,
) : Backdrop {

	override val isCoordinatesDependent: Boolean = true

	override fun DrawScope.drawBackdrop(
		density: Density,
		coordinates: LayoutCoordinates?,
		layerBlock: (GraphicsLayerScope.() -> Unit)?,
	) {
		// Subscribe only the draw scope to target view redraws without forcing recomposition.
		@Suppress("UNUSED_VARIABLE")
		val frame = tick.longValue
		drawRect(fallbackColor)
		if (!targetView.isAttachedToWindow || targetView.width <= 0 || targetView.height <= 0) return
		val coords = coordinates ?: return
		if (!coords.isAttached) return
		val loc = IntArray(2)
		targetView.getLocationInWindow(loc)
		val selfPos = coords.positionInWindow()
		val dx = loc[0].toFloat() - selfPos.x
		val dy = loc[1].toFloat() - selfPos.y
		withTransform({
			translate(dx, dy)
		}) {
			drawContext.canvas.nativeCanvas.let { native ->
				targetView.draw(native)
			}
		}
	}
}

/**
 * Mirrors Option 1B [UnderlayVisualState] (`1.0x -> 0.94x`, `18.dp` top corners, top offset below
 * status bar) onto an Android [View] shell (e.g., `MainActivity` Fragment shell) when no Compose
 * pushed route sits above it under `SettingsSheetHost`.
 */
fun applyUnderlayToView(
	view: View,
	visual: UnderlayVisualState,
	statusBarPx: Float,
) {
	val density = view.resources.displayMetrics.density
	val restScale = 1.0f
	if (visual.scale >= 0.9999f && visual.cornerDp <= 0.01f) {
		if (view.scaleX != restScale) view.scaleX = restScale
		if (view.scaleY != restScale) view.scaleY = restScale
		if (view.translationY != 0f) view.translationY = 0f
		if (view.clipToOutline) {
			view.clipToOutline = false
			view.outlineProvider = ViewOutlineProvider.BACKGROUND
		}
		return
	}
	view.scaleX = visual.scale
	view.scaleY = visual.scale
	view.pivotX = view.width * 0.5f
	view.pivotY = view.height * 0.5f
	view.translationY = computeUnderlayTranslationYPx(
		visualScale = visual.scale,
		heightPx = view.height.toFloat(),
		statusBarPx = statusBarPx,
		extraGapPx = density,
	)
	val radiusPx = visual.cornerDp * density
	val provider = view.outlineProvider as? MutableRoundedOutlineProvider
		?: MutableRoundedOutlineProvider().also { view.outlineProvider = it }
	if (provider.radiusPx != radiusPx) {
		provider.radiusPx = radiusPx
		view.invalidateOutline()
	}
	if (!view.clipToOutline) {
		view.clipToOutline = true
	}
}

private class MutableRoundedOutlineProvider : ViewOutlineProvider() {
	var radiusPx: Float = 0f

	override fun getOutline(view: View, outline: Outline) {
		outline.setRoundRect(0, 0, view.width, view.height, radiusPx)
	}
}

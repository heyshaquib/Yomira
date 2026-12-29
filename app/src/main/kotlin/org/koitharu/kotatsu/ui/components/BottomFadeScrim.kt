/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.animation.core.EaseInCubic
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

private val FADE_HEIGHT = 180.dp
private val FADE_HEIGHT_WITH_ACCESSORY = 254.dp
private const val STOPS = 16

/**
 * Multi-stop eased vertical scrim behind the floating bottom bar so scrolling content
 * softly dissolves into [pageColor] without gradient banding.
 */
@Composable
fun BottomFadeScrim(
	modifier: Modifier = Modifier,
	withAccessory: Boolean = false,
	pageColor: Color = MaterialTheme.colorScheme.background,
) {
	val inset = floatingBarInsets.asPaddingValues().calculateBottomPadding()
	val height by animateDpAsState(
		targetValue = inset + if (withAccessory) FADE_HEIGHT_WITH_ACCESSORY else FADE_HEIGHT,
		animationSpec = tween(220),
		label = "bottomScrimHeight",
	)

	val brush = remember(pageColor) {
		Brush.verticalGradient(
			colorStops = Array(STOPS) { i ->
				val t = i / (STOPS - 1f)
				t to pageColor.copy(alpha = EaseInCubic.transform(t))
			},
		)
	}

	Box(
		modifier = modifier
			.fillMaxWidth()
			.height(height)
			.background(brush),
	)
}

private val TAP_GUARD_MARGIN = 8.dp

/**
 * Intercepts near-miss taps/scrolls in the floating chrome footprint so content behind the bar
 * is not accidentally opened.
 */
@Composable
fun FloatingBarsTapGuard(
	barsHeight: () -> Int,
	modifier: Modifier = Modifier,
) {
	Box(
		modifier = modifier
			.layout { measurable, constraints ->
				val bars = barsHeight()
				val height = if (bars <= 0) 0 else (bars + TAP_GUARD_MARGIN.roundToPx())
				val placeable = measurable.measure(
					Constraints.fixed(
						width = constraints.maxWidth,
						height = height.coerceAtMost(constraints.maxHeight),
					),
				)
				layout(placeable.width, placeable.height) { placeable.place(0, 0) }
			}
			.pointerInput(Unit) {
				awaitPointerEventScope {
					while (true) {
						awaitPointerEvent().changes.forEach { it.consume() }
					}
				}
			},
	)
}

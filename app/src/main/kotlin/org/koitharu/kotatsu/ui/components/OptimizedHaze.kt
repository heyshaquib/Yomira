/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeEffectScope
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Keeps Haze's visual style while sampling at 1/3 resolution so scrolling lists stay smooth at 60-120fps.
 */
@OptIn(ExperimentalHazeApi::class)
fun Modifier.optimizedHazeEffect(
	state: HazeState,
	style: HazeStyle = HazeStyle.Unspecified,
	block: (HazeEffectScope.() -> Unit)? = null,
): Modifier = hazeEffect(state, style) {
	inputScale = HazeInputScale.Fixed(0.33f)
	block?.invoke(this)
}

/**
 * The frost of the iOS menu panel and reader HUD popups.
 */
fun menuFrost(fill: Color, alpha: Float = MENU_FROST_ALPHA): HazeStyle = HazeStyle(
	backgroundColor = fill,
	tints = listOf(HazeTint(fill.copy(alpha = alpha))),
	blurRadius = 24.dp,
	noiseFactor = 0f,
	fallbackTint = HazeTint(fill),
)

/**
 * [menuFrost] blurred live at 1/10 scale for overlays floating above actively updating surfaces.
 */
@OptIn(ExperimentalHazeApi::class)
fun Modifier.liveMenuFrost(
	state: HazeState,
	fill: Color,
	alpha: Float = MENU_FROST_ALPHA,
): Modifier = optimizedHazeEffect(state = state, style = menuFrost(fill, alpha)) {
	inputScale = HazeInputScale.Fixed(LIVE_FROST_INPUT_SCALE)
	canDrawArea = { true }
}

private const val LIVE_FROST_INPUT_SCALE = 0.10f

const val MENU_FROST_ALPHA = 0.80f

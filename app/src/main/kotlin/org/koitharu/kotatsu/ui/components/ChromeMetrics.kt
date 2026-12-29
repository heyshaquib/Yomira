/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koitharu.kotatsu.settings.compose.LocalAppSettings

val PAGE_GUTTER: Dp = 16.dp
val BAR_GUTTER: Dp = PAGE_GUTTER
val FLOATING_BAR_MAX_WIDTH: Dp = 440.dp
val SHELF_CARD_WIDTH: Dp = 150.dp
private const val TRACK_COLUMN_FRACTION = 0.88f
private val TRACK_COLUMN_MAX_WIDTH = 400.dp

fun trackColumnWidth(available: Dp): Dp =
	min(available * TRACK_COLUMN_FRACTION, TRACK_COLUMN_MAX_WIDTH)

/**
 * The top bar's own height above the status bar inset.
 */
val TopBarContentHeight: Dp = 52.dp

/**
 * Breathing room between the top bar's bottom edge and page content beneath it.
 */
val TopBarContentGap: Dp = 12.dp

/**
 * Lift of the floating navigation bar above [floatingBarInsets].
 */
internal val NAV_BAR_LIFT: Dp = 6.dp

private val GESTURE_BAR_FLOOR: Dp = 15.dp

/**
 * Status bar insets held steady even while fullscreen overlays hide the system status bar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun stableStatusBarInsets(): WindowInsets = WindowInsets.statusBarsIgnoringVisibility

/**
 * Bottom navigation insets with a 15dp floor so gesture-bar-less modes keep the floating pill
 * anchored cleanly off the bottom edge.
 */
internal val floatingBarInsets: WindowInsets
	@Composable get() = WindowInsets.navigationBars.union(WindowInsets(bottom = GESTURE_BAR_FLOOR))

@Composable
fun topBarHeight(): Dp =
	stableStatusBarInsets().asPaddingValues().calculateTopPadding() + TopBarContentHeight

@Composable
fun topBarContentPadding(): Dp = topBarHeight() + TopBarContentGap

@Composable
internal fun rememberReduceDynamicBlur(): Boolean {
	val settings = LocalAppSettings.current ?: return false
	val reduceDynamicBlur by settings.reduceDynamicBlur.collectAsStateWithLifecycle()
	return reduceDynamicBlur
}

@Composable
internal fun rememberGlassPerformance(): Boolean {
	val settings = LocalAppSettings.current ?: return false
	val glassPerformance by settings.glassPerformance.collectAsStateWithLifecycle()
	return glassPerformance
}

/*
 * Glass rendering powered by Kyant0/backdrop (Apache-2.0) and Haze (Apache-2.0).
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import org.koitharu.kotatsu.ui.components.backdrop.Backdrop
import org.koitharu.kotatsu.ui.components.backdrop.backdrops.LayerBackdrop
import org.koitharu.kotatsu.ui.components.backdrop.drawBackdrop
import org.koitharu.kotatsu.ui.components.backdrop.effects.blur
import org.koitharu.kotatsu.ui.components.backdrop.effects.colorControls
import org.koitharu.kotatsu.ui.components.backdrop.effects.lens
import org.koitharu.kotatsu.ui.components.backdrop.highlight.Highlight
import org.koitharu.kotatsu.ui.components.backdrop.highlight.HighlightElement
import org.koitharu.kotatsu.ui.components.backdrop.internal.ShapeProvider
import org.koitharu.kotatsu.ui.components.backdrop.shadow.Shadow

val LocalLiquidGlassEnabled = staticCompositionLocalOf { false }

val LocalAppBackdrop = staticCompositionLocalOf<Backdrop?> { null }

val LocalHazeState = compositionLocalOf<HazeState?> { null }

internal val LocalGlassExport = compositionLocalOf<LayerBackdrop?> { null }

fun isGlassSupported(sdkInt: Int = Build.VERSION.SDK_INT): Boolean = sdkInt >= Build.VERSION_CODES.S

private const val VIBRANCY = 1f
private const val BLUR_RADIUS_DP = 8f
private const val LENS_HEIGHT = 0.5f
private const val LENS_AMOUNT = 0.5f
private const val LENS_MAX_DP = 48f
private const val SURFACE_OPACITY = 0.4f
private const val GLASS_RESOLUTION_SCALE = 0.33f
private const val FROST_BLUR_RADIUS_DP = 16f
private const val FROST_RESOLUTION_SCALE = 0.25f

internal val GLASS_EDGE_WIDTH = 0.5.dp
internal val GLASS_EDGE_COLOR = Color.White.copy(alpha = 0.10f)

@Composable
fun glassContentColor(): Color =
	if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color.Black else Color.White

@Composable
fun glassIndicatorColor(): Color =
	if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
		Color.White.copy(alpha = 0.5f)
	} else {
		Color.White.copy(alpha = DARK_INDICATOR_OPACITY)
	}

private const val DARK_INDICATOR_OPACITY = 0.14f

@Composable
fun Modifier.lightweightLiquidGlass(
	shape: CornerBasedShape,
	fallbackColor: Color,
): Modifier {
	val useGlass = LocalLiquidGlassEnabled.current && isGlassSupported()
	val glassTint = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
		Color(0xFFFAFAFA)
	} else {
		Color(0xFF121212)
	}
	val shapeProvider = remember(shape) { ShapeProvider { shape } }

	return clip(shape)
		.background(
			color = if (useGlass) glassTint.copy(alpha = SURFACE_OPACITY) else fallbackColor,
			shape = shape,
		)
		.then(
			if (useGlass) {
				HighlightElement(
					shapeProvider = shapeProvider,
					highlight = { Highlight.Default },
				)
			} else {
				Modifier
			},
		)
		.border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
}

@Composable
fun Modifier.liquidGlassRim(shape: CornerBasedShape): Modifier {
	if (!LocalLiquidGlassEnabled.current || !isGlassSupported()) return this
	val shapeProvider = remember(shape) { ShapeProvider { shape } }
	return then(
		HighlightElement(
			shapeProvider = shapeProvider,
			highlight = { Highlight.Default },
		),
	)
}

/**
 * Returns an element-scoped `@Composable () -> Modifier` factory so distinct glass controls
 * never invalidate each other's shape/backdrop caches on frame updates.
 */
@Composable
fun rememberLiquidGlassModifierFactory(
	shape: CornerBasedShape,
	surfaceTint: Color? = null,
	fallbackTint: Color? = null,
): @Composable () -> Modifier = remember(shape, surfaceTint, fallbackTint) {
	@Composable {
		Modifier.liquidGlass(
			shape = shape,
			surfaceTint = surfaceTint,
			fallbackTint = fallbackTint,
		)
	}
}

/**
 * Renders this composable as a Liquid Glass surface sampling [LocalAppBackdrop] on API 31+,
 * or falls back cleanly to Haze / translucent surface with 1px highlight hairline on older APIs
 * or when Liquid Glass / dynamic blur is turned off.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun Modifier.liquidGlass(
	shape: CornerBasedShape,
	surfaceTint: Color? = null,
	fallbackTint: Color? = null,
): Modifier {
	val reduceDynamicBlur = rememberReduceDynamicBlur()
	val solidFallback = fallbackTint ?: MaterialTheme.colorScheme.surface
	if (reduceDynamicBlur) {
		return clip(shape)
			.background(solidFallback, shape)
			.border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
	}

	val backdrop = LocalAppBackdrop.current
	val useLiquidGlass = LocalLiquidGlassEnabled.current && isGlassSupported() && backdrop != null
	if (!useLiquidGlass) {
		val hazeState = LocalHazeState.current
		val isLight = MaterialTheme.colorScheme.surface.luminance() > 0.5f
		val frostedColor = fallbackTint ?: if (isLight) {
			Color(0xFFF7F7F9).copy(alpha = if (hazeState != null) 0.72f else 0.90f)
		} else {
			Color(0xFF1C1C1E).copy(alpha = if (hazeState != null) 0.72f else 0.90f)
		}
		val borderColor = if (isLight) Color.Black.copy(alpha = 0.08f) else GLASS_EDGE_COLOR
		val base = clip(shape)
		val frosted = if (hazeState != null) {
			base.optimizedHazeEffect(
				state = hazeState,
				style = HazeMaterials.regular(frostedColor),
			)
		} else {
			base.background(frostedColor, shape)
		}
		return frosted.border(GLASS_EDGE_WIDTH, borderColor, shape)
	}

	val glassPerformance = rememberGlassPerformance()
	val exportedBackdrop = LocalGlassExport.current
	val density = LocalDensity.current
	val resolutionScale = if (glassPerformance) FROST_RESOLUTION_SCALE else GLASS_RESOLUTION_SCALE
	val blurRadiusDp = if (glassPerformance) FROST_BLUR_RADIUS_DP else BLUR_RADIUS_DP
	val blurPx = with(density) { blurRadiusDp.dp.toPx() } * resolutionScale
	val lensHeightPx = with(density) { (LENS_HEIGHT * LENS_MAX_DP).dp.toPx() } * resolutionScale
	val lensAmountPx = with(density) { (LENS_AMOUNT * LENS_MAX_DP).dp.toPx() } * resolutionScale
	val themeTint = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) {
		Color(0xFFFAFAFA)
	} else {
		Color(0xFF121212)
	}
	val surfaceTintColor = surfaceTint ?: themeTint.copy(alpha = SURFACE_OPACITY)

	return drawBackdrop(
		backdrop = backdrop,
		shape = { shape },
		effects = {
			colorControls(saturation = 1f + 0.5f * VIBRANCY)
			blur(blurPx)
			if (!glassPerformance && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
				lens(
					refractionHeight = lensHeightPx,
					refractionAmount = lensAmountPx,
					depthEffect = true,
					chromaticAberration = true,
				)
			}
		},
		highlight = { Highlight.Default },
		shadow = { Shadow.Default },
		onDrawSurface = {
			drawRect(color = surfaceTintColor, size = size)
		},
		exportedBackdrop = exportedBackdrop,
		backdropScale = resolutionScale,
	)
}

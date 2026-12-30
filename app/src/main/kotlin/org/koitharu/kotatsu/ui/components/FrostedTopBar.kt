/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.ui.motion.MORNYE_GLASS_SWELL_SCALE
import org.koitharu.kotatsu.ui.motion.mornyeGlassPress
import kotlin.math.roundToInt

private val BackInset = 54.dp
private val WordmarkInset = 96.dp
private val ActionsInset = 56.dp
private val ACCESSORY_GAP = 8.dp
private val TOP_CONTROL_SIZE = 44.dp
private val ACTION_GAP = 10.dp
private val ACTION_EDGE_INSET = 1.5.dp

private fun leadingInset(hasBack: Boolean) = if (hasBack) BackInset else WordmarkInset

@Composable
fun FrostedTopBar(
	title: String,
	modifier: Modifier = Modifier,
	transparentBackdrop: Boolean = false,
	artworkPageChrome: Boolean = false,
	backButtonHazeState: HazeState? = LocalHazeState.current,
	actionsPillChrome: Boolean = true,
	leadingLargeTitle: Boolean = false,
	showCenterTitle: Boolean = false,
	fadeBackdropColor: Color? = null,
	actionsVisible: Boolean = true,
	onBack: (() -> Unit)? = null,
	accessory: (@Composable () -> Unit)? = null,
	actions: @Composable () -> Unit = {},
) {
	val reduceDynamicBlur = rememberReduceDynamicBlur()
	val useFloatingChrome = artworkPageChrome ||
		(LocalLiquidGlassEnabled.current && isGlassSupported())
	val dividerColor by animateColorAsState(
		targetValue = MaterialTheme.colorScheme.outline.copy(
			alpha = if (transparentBackdrop) 0f else 0.6f,
		),
		animationSpec = tween(220),
		label = "topBarDivider",
	)

	val solidHeight = topBarHeight()
	val fadeOverhang = 14.dp
	val fadeBrush = remember(fadeBackdropColor, solidHeight) {
		fadeBackdropColor?.let { bg ->
			val totalPx = solidHeight.value + fadeOverhang.value
			val stopSolid = if (totalPx > 0f) (solidHeight.value / totalPx).coerceIn(0f, 0.92f) else 0.78f
			Brush.verticalGradient(
				0f to bg,
				stopSolid to bg,
				1f to bg.copy(alpha = 0f),
			)
		}
	}

	Box(modifier = modifier.fillMaxWidth()) {
		if (fadeBrush != null) {
			Box(
				modifier = Modifier
					.fillMaxWidth()
					.height(solidHeight + fadeOverhang)
					.background(fadeBrush),
			)
		}
		Column(
			modifier = Modifier
				.fillMaxWidth()
				.then(
					if (fadeBrush == null && reduceDynamicBlur && !transparentBackdrop) {
						Modifier.background(MaterialTheme.colorScheme.surface)
					} else {
						Modifier
					},
				),
		) {
			Box(
				modifier = Modifier
					.fillMaxWidth()
					.windowInsetsPadding(stableStatusBarInsets())
					.height(TopBarContentHeight),
			) {
				if (leadingLargeTitle) {
					Text(
						text = title,
						style = MaterialTheme.typography.headlineMedium.copy(
							fontSize = 24.sp,
							fontWeight = FontWeight.Bold,
							letterSpacing = (-0.3).sp,
						),
						color = MaterialTheme.colorScheme.onBackground,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
						modifier = Modifier
							.align(Alignment.CenterStart)
							.padding(start = 20.dp, end = ActionsInset + BAR_GUTTER + 8.dp),
					)
				} else if (showCenterTitle) {
					val centerSideInset = max(leadingInset(onBack != null), ActionsInset) + BAR_GUTTER
					Text(
						text = title,
						style = MaterialTheme.typography.titleMedium.copy(
							fontSize = 17.sp,
							fontWeight = FontWeight.SemiBold,
							letterSpacing = (-0.15).sp,
						),
						color = MaterialTheme.colorScheme.onBackground,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
						textAlign = TextAlign.Center,
						modifier = Modifier
							.align(Alignment.Center)
							.fillMaxWidth()
							.padding(horizontal = centerSideInset),
					)
				}

				if (onBack != null) {
					if (useFloatingChrome) {
						ArtworkCircleAction(
							icon = Icons.AutoMirrored.Rounded.ArrowBack,
							contentDescription = stringResource(R.string.back),
							onClick = onBack,
							hazeState = backButtonHazeState,
							modifier = Modifier
								.align(Alignment.CenterStart)
								.padding(start = BAR_GUTTER),
						)
					} else {
						IconButton(
							onClick = onBack,
							modifier = Modifier
								.align(Alignment.CenterStart)
								.padding(start = 4.dp),
						) {
							Icon(
								imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
								contentDescription = stringResource(R.string.back),
								tint = MaterialTheme.colorScheme.onSurface,
							)
						}
					}
				}

				val edge = if (useFloatingChrome) BAR_GUTTER else 4.dp
				val accessoryStart = if (onBack != null) {
					edge + (if (useFloatingChrome) TOP_CONTROL_SIZE else 48.dp) + ACCESSORY_GAP
				} else {
					edge
				}
				Row(
					modifier = Modifier
						.align(Alignment.CenterEnd)
						.then(if (accessory != null) Modifier.fillMaxWidth().padding(start = accessoryStart) else Modifier)
						.padding(end = edge),
					verticalAlignment = Alignment.CenterVertically,
				) {
					if (accessory != null) {
						Box(Modifier.weight(1f)) {
							accessory()
						}
						AnimatedVisibility(
							visible = actionsVisible,
							enter = fadeIn(tween(180)) + expandHorizontally(tween(180), expandFrom = Alignment.End),
							exit = fadeOut(tween(180)) + shrinkHorizontally(tween(180), shrinkTowards = Alignment.End),
						) {
							Row(verticalAlignment = Alignment.CenterVertically) {
								Spacer(Modifier.width(ACCESSORY_GAP))
								if (useFloatingChrome && actionsPillChrome) {
									ArtworkPageActions(hazeState = backButtonHazeState, content = actions)
								} else {
									actions()
								}
							}
						}
					} else if (actionsVisible) {
						if (useFloatingChrome && actionsPillChrome) {
							ArtworkPageActions(hazeState = backButtonHazeState, content = actions)
						} else {
							actions()
						}
					}
				}
			}
			if (!transparentBackdrop) {
				HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
			}
		}
	}
}

@Composable
fun ArtworkCircleAction(
	icon: ImageVector,
	contentDescription: String,
	onClick: () -> Unit,
	hazeState: HazeState?,
	modifier: Modifier = Modifier,
) {
	val reduceDynamicBlur = rememberReduceDynamicBlur()
	val useLiquidGlass = LocalLiquidGlassEnabled.current && isGlassSupported() && LocalAppBackdrop.current != null
	val contentColor = if (useLiquidGlass && !reduceDynamicBlur) {
		glassContentColor()
	} else {
		MaterialTheme.colorScheme.onSurface
	}
	IconButton(
		onClick = onClick,
		modifier = modifier
			.size(TOP_CONTROL_SIZE)
			.mornyeGlassPress(pressedScale = MORNYE_GLASS_SWELL_SCALE)
			.artworkPageSurface(shape = CircleShape, hazeState = hazeState),
	) {
		Icon(
			imageVector = icon,
			contentDescription = contentDescription,
			tint = contentColor,
		)
	}
}

@Composable
fun AccentDoneCircleButton(
	contentDescription: String,
	onClick: () -> Unit,
	modifier: Modifier = Modifier,
) {
	Box(
		modifier = modifier
			.size(TOP_CONTROL_SIZE)
			.mornyeGlassPress(pressedScale = MORNYE_GLASS_SWELL_SCALE)
			.clip(CircleShape)
			.background(MaterialTheme.colorScheme.primary)
			.clickable(role = Role.Button, onClick = onClick),
		contentAlignment = Alignment.Center,
	) {
		Icon(
			imageVector = Icons.Rounded.Check,
			contentDescription = contentDescription,
			tint = MaterialTheme.colorScheme.onPrimary,
		)
	}
}

@Composable
fun ArtworkPageActions(
	hazeState: HazeState?,
	modifier: Modifier = Modifier,
	content: @Composable () -> Unit,
) {
	val reduceDynamicBlur = rememberReduceDynamicBlur()
	val useLiquidGlass = LocalLiquidGlassEnabled.current && isGlassSupported() && LocalAppBackdrop.current != null
	val contentColor = if (useLiquidGlass && !reduceDynamicBlur) {
		glassContentColor()
	} else {
		MaterialTheme.colorScheme.onSurface
	}
	ActionsRow(
		modifier = modifier
			.artworkPageSurface(shape = CircleShape, hazeState = hazeState)
			.animateContentSize(
				animationSpec = spring(
					dampingRatio = Spring.DampingRatioNoBouncy,
					stiffness = Spring.StiffnessMediumLow,
				),
			)
			.artworkActionEdgePadding(),
	) {
		CompositionLocalProvider(
			LocalContentColor provides contentColor,
			LocalMinimumInteractiveComponentSize provides TOP_CONTROL_SIZE,
		) {
			content()
		}
	}
}

@Composable
private fun ActionsRow(
	modifier: Modifier = Modifier,
	content: @Composable () -> Unit,
) {
	val layoutDensity = androidx.compose.ui.platform.LocalDensity.current
	Layout(content = content, modifier = modifier) { measurables, constraints ->
		val gapPx = with(layoutDensity) { ACTION_GAP.roundToPx() }
		val loose = constraints.copy(minWidth = 0)
		val placeables = measurables.map { it.measure(loose) }
		val rawWidths = placeables.map { it.width.coerceAtLeast(0) }
		val height = placeables.maxOfOrNull { it.height } ?: 0
		val xs = IntArray(placeables.size)
		var x = 0
		placeables.forEachIndexed { index, placeable ->
			if (index > 0) {
				val prevW = rawWidths[index - 1]
				val curW = rawWidths[index]
				val frac = if (prevW == 0 || curW == 0) 0f else (minOf(prevW, curW).toFloat() / maxOf(prevW, curW).toFloat()).coerceIn(0f, 1f)
				x += (gapPx * frac).roundToInt()
			}
			xs[index] = x
			x += placeable.width
		}
		layout(x.coerceIn(constraints.minWidth, constraints.maxWidth), height) {
			placeables.forEachIndexed { index, placeable ->
				placeable.placeRelative(xs[index], (height - placeable.height) / 2)
			}
		}
	}
}

private fun Modifier.artworkActionEdgePadding(): Modifier = layout { measurable, constraints ->
	val placeable = measurable.measure(constraints.copy(minWidth = 0))
	val oneActionWidth = TOP_CONTROL_SIZE.roundToPx()
	val extraActionFraction = ((placeable.width - oneActionWidth).toFloat() / oneActionWidth)
		.coerceIn(0f, 1f)
	val edgePadding = (ACTION_EDGE_INSET.roundToPx() * extraActionFraction).roundToInt()
	val width = (placeable.width + edgePadding * 2).coerceIn(constraints.minWidth, constraints.maxWidth)

	layout(width, placeable.height) {
		placeable.placeRelative(edgePadding, 0)
	}
}

@OptIn(ExperimentalHazeMaterialsApi::class, ExperimentalHazeApi::class)
@Composable
fun Modifier.artworkPageSurface(
	shape: CornerBasedShape,
	hazeState: HazeState?,
): Modifier {
	val container = MaterialTheme.colorScheme.surface
	val reduceDynamicBlur = rememberReduceDynamicBlur()
	val useLiquidGlass = LocalLiquidGlassEnabled.current && isGlassSupported() && LocalAppBackdrop.current != null

	return this
		.clip(shape)
		.then(
			when {
				useLiquidGlass -> Modifier.liquidGlass(shape)
				reduceDynamicBlur || hazeState == null -> Modifier.background(container.copy(alpha = 0.92f))
				else -> Modifier.optimizedHazeEffect(
					state = hazeState,
					style = HazeMaterials.regular(container),
				) {
					canDrawArea = { true }
				}
			},
		)
		.border(GLASS_EDGE_WIDTH, GLASS_EDGE_COLOR, shape)
}

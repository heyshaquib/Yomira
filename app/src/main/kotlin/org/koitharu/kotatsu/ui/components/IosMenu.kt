/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.flow.MutableStateFlow
import org.koitharu.kotatsu.settings.compose.LocalAppSettings
import org.koitharu.kotatsu.ui.components.backdrop.Backdrop
import org.koitharu.kotatsu.ui.components.backdrop.backdrops.SnapshotBackdrop
import org.koitharu.kotatsu.ui.components.backdrop.drawBackdrop
import org.koitharu.kotatsu.ui.components.backdrop.effects.blur
import org.koitharu.kotatsu.ui.components.backdrop.effects.colorControls
import org.koitharu.kotatsu.ui.graphics.additiveChrome
import org.koitharu.kotatsu.ui.motion.MORNYE_MENU_RETURN_AT_FRACTION
import org.koitharu.kotatsu.ui.motion.MornyeMotion
import org.koitharu.kotatsu.ui.motion.mornyeGlassPress
import org.koitharu.kotatsu.ui.motion.rememberMotionPace
import org.koitharu.kotatsu.ui.motion.rememberReduceMotion
import kotlin.math.roundToInt

@Immutable
data class IosMenuColors(
	val dark: Boolean,
	val fill: Color,
	val rim: Color,
	val label: Color,
	val secondaryLabel: Color,
	val separator: Color,
	val pressed: Color,
)

private val DarkMenu = IosMenuColors(
	dark = true,
	fill = Color(0xFF1C1C1E),
	rim = Color.White.copy(alpha = 0.10f),
	label = Color.White.copy(alpha = 0.78f),
	secondaryLabel = Color.White.copy(alpha = 0.60f),
	separator = Color.White.copy(alpha = 0.10f),
	pressed = Color.White.copy(alpha = 0.10f),
)

private val PlainDarkMenu = DarkMenu.copy(
	label = Color.White,
	secondaryLabel = Color.White.copy(alpha = 0.72f),
)

private val LightMenu = IosMenuColors(
	dark = false,
	fill = Color(0xFFF6F6F7),
	rim = Color.Black.copy(alpha = 0.06f),
	label = Color(0xFF1A1A1A),
	secondaryLabel = Color(0xFF1A1A1A).copy(alpha = 0.55f),
	separator = Color.Black.copy(alpha = 0.09f),
	pressed = Color.Black.copy(alpha = 0.07f),
)

@Composable
fun iosMenuColors(): IosMenuColors {
	val settings = LocalAppSettings.current
	val plainFlow = remember(settings) { settings?.glassPerformance ?: MutableStateFlow(false) }
	val plain by plainFlow.collectAsStateWithLifecycle()
	return when {
		MaterialTheme.colorScheme.background.luminance() >= 0.5f -> LightMenu
		plain -> PlainDarkMenu
		else -> DarkMenu
	}
}

val IosMenuShape: Shape = ContinuousCornerShape(30.dp)
private val IosMenuShadowShape: Shape = RoundedCornerShape(30.dp)
val IosMenuWidth = 256.dp

private const val MENU_BACKDROP_SCALE = 0.25f
private val MENU_BLUR = 24.dp
private const val STILL_WAIT_MS = 150L

@OptIn(ExperimentalHazeApi::class)
@Composable
fun Modifier.iosMenuPanel(
	colors: IosMenuColors = iosMenuColors(),
	translucent: Boolean = false,
	backdrop: Backdrop? = null,
	hazeState: HazeState? = null,
	fillOverride: Color? = null,
	rimOverride: Color? = null,
	castsShadow: Boolean = true,
): Modifier {
	val settings = LocalAppSettings.current
	val reduceBlur = rememberReduceDynamicBlur()
	val plainFlow = remember(settings) { settings?.glassPerformance ?: MutableStateFlow(false) }
	val plain by plainFlow.collectAsStateWithLifecycle()
	val blurs = translucent && !reduceBlur
	val backdropFrost = blurs && backdrop != null && isGlassSupported()
	val hazeFrost = blurs && !backdropFrost && hazeState != null
	val fill = fillOverride ?: if (backdropFrost || hazeFrost) {
		colors.fill.copy(alpha = if (!colors.dark) 0.72f else if (plain) 0.80f else 0.62f)
	} else {
		colors.fill
	}
	val shadowed = if (castsShadow) iosMenuShadow() else this
	val surface = if (hazeFrost) {
		val style = remember(colors, fill) { menuFrost(colors.fill, alpha = fill.alpha) }
		shadowed.clip(IosMenuShape).optimizedHazeEffect(state = hazeState, style = style) {
			canDrawArea = { true }
		}
	} else if (backdropFrost) {
		shadowed.menuBackdropFrost(backdrop, IosMenuShape, fill)
	} else {
		shadowed.clip(IosMenuShape).background(fill)
	}
	return surface
		.clip(IosMenuShape)
		.border(0.5.dp, rimOverride ?: colors.rim, IosMenuShape)
}

fun Modifier.iosMenuShadow(shape: Shape = IosMenuShape): Modifier = shadow(
	elevation = 24.dp,
	shape = shape,
	ambientColor = Color.Black.copy(alpha = 0.30f),
	spotColor = Color.Black.copy(alpha = 0.30f),
)

fun Modifier.menuBackdropFrost(backdrop: Backdrop, shape: Shape, fill: Color): Modifier = drawBackdrop(
	backdrop = backdrop,
	shape = { shape },
	effects = {
		colorControls(saturation = 1.8f)
		blur(MENU_BLUR.toPx() * MENU_BACKDROP_SCALE)
	},
	highlight = null,
	shadow = null,
	onDrawSurface = { drawRect(fill) },
	backdropScale = MENU_BACKDROP_SCALE,
)

@Composable
fun IosMenuSeparator(colors: IosMenuColors = iosMenuColors()) {
	Box(
		Modifier
			.fillMaxWidth()
			.height(17.dp)
			.padding(horizontal = 18.dp),
		contentAlignment = Alignment.Center,
	) {
		Box(
			Modifier
				.fillMaxWidth()
				.height(1.dp)
				.background(colors.separator),
		)
	}
}

@Composable
fun IosMenuQuickActions(content: @Composable RowScope.() -> Unit) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.height(66.dp)
			.padding(horizontal = 10.dp),
		horizontalArrangement = Arrangement.spacedBy(4.dp),
		content = content,
	)
}

@Composable
fun RowScope.IosMenuQuickAction(
	icon: ImageVector,
	label: String,
	tint: Color? = null,
	enabled: Boolean = true,
	onClick: () -> Unit,
) {
	val colors = iosMenuColors()
	val interaction = remember { MutableInteractionSource() }
	val pressed by interaction.collectIsPressedAsState()
	val color = if (enabled) colors.label else colors.secondaryLabel
	Column(
		modifier = Modifier
			.weight(1f)
			.fillMaxHeight()
			.clip(ContinuousCornerShape(16.dp))
			.background(if (pressed) colors.pressed else Color.Transparent)
			.mornyeGlassPress(pressedScale = 0.945f, enabled = enabled)
			.clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
			.padding(horizontal = 4.dp, vertical = 8.dp),
		horizontalAlignment = Alignment.CenterHorizontally,
		verticalArrangement = Arrangement.Center,
	) {
		Icon(
			imageVector = icon,
			contentDescription = null,
			tint = tint ?: color,
			modifier = Modifier.size(23.dp),
		)
		Spacer(Modifier.height(6.dp))
		Text(
			text = label,
			color = color,
			fontSize = 12.sp,
			lineHeight = 15.sp,
			fontWeight = FontWeight.Medium,
			maxLines = 1,
			overflow = TextOverflow.Ellipsis,
		)
	}
}

@Composable
fun IosMenuRow(
	label: String,
	icon: ImageVector? = null,
	iconPainter: Painter? = null,
	onClick: (() -> Unit)?,
	modifier: Modifier = Modifier,
	description: String? = null,
	value: String? = null,
	iconTint: Color? = null,
	labelColor: Color? = null,
	valueColor: Color? = null,
	enabled: Boolean = true,
	trailing: (@Composable () -> Unit)? = null,
) {
	val colors = iosMenuColors()
	val interaction = remember { MutableInteractionSource() }
	val pressed by interaction.collectIsPressedAsState()
	val alpha = if (enabled) 1f else 0.4f
	val foreground = labelColor ?: colors.label
	Row(
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = 8.dp)
			.clip(ContinuousCornerShape(14.dp))
			.background(if (pressed) colors.pressed else Color.Transparent)
			.then(
				if (onClick != null) {
					Modifier
						.mornyeGlassPress(pressedScale = 0.965f, enabled = enabled)
						.clickable(
							interactionSource = interaction,
							indication = null,
							enabled = enabled,
							onClick = onClick,
						)
				} else {
					Modifier
				},
			)
			.heightIn(min = 44.dp)
			.padding(start = 12.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
			if (icon != null) {
				Icon(
					imageVector = icon,
					contentDescription = null,
					tint = (iconTint ?: foreground).let { it.copy(alpha = it.alpha * alpha) },
					modifier = Modifier.size(21.dp),
				)
			} else if (iconPainter != null) {
				Icon(
					painter = iconPainter,
					contentDescription = null,
					tint = (iconTint ?: foreground).let { it.copy(alpha = it.alpha * alpha) },
					modifier = Modifier.size(21.dp),
				)
			}
		}
		Spacer(Modifier.width(10.dp))
		Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
			Text(
				text = label,
				color = foreground.copy(alpha = foreground.alpha * alpha),
				style = MaterialTheme.typography.bodyLarge.copy(
					fontSize = 17.sp,
					lineHeight = 21.sp,
					letterSpacing = (-0.3).sp,
				),
				maxLines = 2,
				overflow = TextOverflow.Ellipsis,
			)
			if (description != null) {
				Text(
					text = description,
					color = colors.secondaryLabel.copy(alpha = colors.secondaryLabel.alpha * alpha),
					fontSize = 14.sp,
					lineHeight = 17.sp,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
			}
		}
		if (value != null) {
			Spacer(Modifier.width(10.dp))
			Text(
				text = value,
				color = (valueColor ?: colors.secondaryLabel).let { it.copy(alpha = it.alpha * alpha) },
				fontSize = 15.sp,
				maxLines = 1,
			)
		}
		trailing?.invoke()
	}
}

data class IosMenuPlacement(
	val panelX: Int,
	val panelY: Int,
	val hangsDown: Boolean,
	val pivotX: Float,
	val pivotY: Float,
)

fun computeIosMenuPlacement(
	containerWidth: Int,
	containerHeight: Int,
	panelWidth: Int,
	panelHeight: Int,
	margin: Int,
	safeTop: Int,
	safeBottom: Int,
	anchorBounds: Rect?,
	isRtl: Boolean,
): IosMenuPlacement {
	val anchorOnLeft = anchorBounds != null && anchorBounds.center.x < containerWidth * 0.35f
	val rawPanelX = when {
		anchorOnLeft -> anchorBounds.left.roundToInt()
		anchorBounds != null -> anchorBounds.right.roundToInt() - panelWidth
		isRtl -> margin
		else -> containerWidth - margin - panelWidth
	}
	val maxPanelX = (containerWidth - margin - panelWidth).coerceAtLeast(margin)
	val panelX = rawPanelX.coerceIn(margin, maxPanelX)
	val lowestY = (safeBottom - panelHeight).coerceAtLeast(safeTop)
	val hangsDown = anchorBounds != null && anchorBounds.center.y < containerHeight / 2f
	val panelY = if (hangsDown) {
		anchorBounds.top.roundToInt().coerceIn(safeTop, lowestY)
	} else {
		lowestY
	}
	val pivotX = if (anchorOnLeft || (anchorBounds == null && isRtl)) 0f else 1f
	val pivotY = if (hangsDown) 0f else 1f
	return IosMenuPlacement(
		panelX = panelX,
		panelY = panelY,
		hangsDown = hangsDown,
		pivotX = pivotX,
		pivotY = pivotY,
	)
}

private data class MenuPopoverTarget<T : Any>(
	val item: T,
	val anchor: Rect?,
	val anchorId: Long,
)

@Composable
fun <T : Any> IosMenuPopover(
	item: T?,
	anchor: Rect?,
	onDismiss: () -> Unit,
	backdrop: Backdrop? = null,
	hazeState: HazeState? = null,
	anchorId: Long = 0L,
	onActiveChanged: ((Boolean) -> Unit)? = null,
	content: @Composable (T) -> Unit,
) {
	var last by remember { mutableStateOf<MenuPopoverTarget<T>?>(null) }
	val requested = item?.let { MenuPopoverTarget(it, anchor, anchorId) }
	if (requested != null && requested != last) {
		SideEffect { last = requested }
	}
	val shown = requested ?: last
	val open = item != null
	val active = shown != null

	DisposableEffect(active) {
		onActiveChanged?.invoke(active)
		onDispose {
			if (active) onActiveChanged?.invoke(false)
		}
	}

	if (shown == null) return
	val menuItem = shown.item
	val menuAnchor = shown.anchor
	val menuAnchorId = shown.anchorId

	val reduceMotion = rememberReduceMotion()
	val reduceBlur = rememberReduceDynamicBlur()
	val pace = rememberMotionPace()
	val frameMs = rememberFrameDurationMs()

	val progress = remember { Animatable(0f) }
	ObserveOverlayUnderlay(key = "ios_menu", transitionActive = progress.isRunning)
	LaunchedEffect(open) {
		if (open) {
			if (!reduceMotion && progress.value == 0f) {
				val still = (backdrop as? SnapshotBackdrop)?.takeIf {
					isGlassSupported() && !reduceBlur
				}
				awaitSteadyTransitionStart(
					frameDurationMs = frameMs,
					maxHoldMs = STILL_WAIT_MS,
					holdWhile = { still != null && !still.hasStill },
				)
			}
			progress.animateTo(
				1f,
				if (reduceMotion) {
					tween(durationMillis = 120, easing = LinearEasing)
				} else {
					MornyeMotion.glassMorphSpring(pace)
				},
			)
		} else {
			var returnTriggered = false
			progress.animateTo(
				0f,
				if (reduceMotion) {
					tween(durationMillis = 100, easing = FastOutSlowInEasing)
				} else {
					MornyeMotion.fastLeavingSpec(pace)
				},
			) {
				if (
					!reduceMotion &&
					!returnTriggered &&
					menuAnchorId > 0L &&
					value <= MORNYE_MENU_RETURN_AT_FRACTION
				) {
					returnTriggered = true
					MenuAnchor.triggerReturn(menuAnchorId)
				}
			}
			last = null
		}
	}

	BackHandler(enabled = open, onBack = onDismiss)

	val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
	val settings = LocalAppSettings.current
	val plainFlow = remember(settings) { settings?.glassPerformance ?: MutableStateFlow(false) }
	val plain by plainFlow.collectAsStateWithLifecycle()
	val scrim = Color.Black.copy(alpha = if (dark) 0.30f else 0.14f)
	val insets = WindowInsets.safeDrawing
	var overlayOffset by remember { mutableStateOf(Offset.Zero) }

	Layout(
		modifier = Modifier
			.fillMaxSize()
			.onGloballyPositioned { overlayOffset = it.positionInWindow() }
			.pointerInput(open) {
				awaitEachGesture {
					awaitFirstDown(requireUnconsumed = false)
				}
			},
		content = {
			Box(
				Modifier
					.fillMaxSize()
					.graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
					.background(scrim)
					.clickable(
						interactionSource = remember { MutableInteractionSource() },
						indication = null,
						enabled = open,
						onClick = onDismiss,
					),
			)
			Box(Modifier.iosMenuShadow(IosMenuShadowShape))
			Box(
				Modifier
					.pointerInput(Unit) {}
					.iosMenuPanel(
						translucent = true,
						backdrop = backdrop,
						hazeState = hazeState,
						castsShadow = false,
					),
				propagateMinConstraints = true,
			) {
				Column(
					Modifier
						.then(
							if (dark && !plain) {
								Modifier.additiveChrome(true)
							} else {
								Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
							},
						)
						.padding(vertical = 8.dp),
				) {
					content(menuItem)
				}
			}
		},
	) { measurables, constraints ->
		val width = constraints.maxWidth
		val height = constraints.maxHeight
		val margin = 14.dp.roundToPx()
		val top = insets.getTop(this) + 8.dp.roundToPx()
		val bottom = height - insets.getBottom(this) - 12.dp.roundToPx()

		val scrimPlaceable = measurables[0].measure(Constraints.fixed(width, height))
		val panelWidth = IosMenuWidth.roundToPx().coerceAtMost(width - margin * 2).coerceAtLeast(0)
		val panel = measurables[2].measure(
			Constraints(minWidth = panelWidth, maxWidth = panelWidth, maxHeight = (bottom - top).coerceAtLeast(0)),
		)
		val shadowPlate = measurables[1].measure(Constraints.fixed(panel.width, panel.height))
		val anchorBounds = menuAnchor?.translate(-overlayOffset)
		val placement = computeIosMenuPlacement(
			containerWidth = width,
			containerHeight = height,
			panelWidth = panel.width,
			panelHeight = panel.height,
			margin = margin,
			safeTop = top,
			safeBottom = bottom,
			anchorBounds = anchorBounds,
			isRtl = layoutDirection == LayoutDirection.Rtl,
		)

		val growth: GraphicsLayerScope.() -> Unit = {
			val p = progress.value
			alpha = (p * 2.5f).coerceIn(0f, 1f)
			if (!reduceMotion) {
				transformOrigin = TransformOrigin(placement.pivotX, placement.pivotY)
				val scale = lerp(0.3f, 1f, p)
				scaleX = scale
				scaleY = scale
			}
		}
		layout(width, height) {
			scrimPlaceable.place(0, 0)
			shadowPlate.placeWithLayer(placement.panelX, placement.panelY, layerBlock = growth)
			panel.placeWithLayer(placement.panelX, placement.panelY) {
				growth()
				compositingStrategy = CompositingStrategy.Offscreen
			}
		}
	}
}

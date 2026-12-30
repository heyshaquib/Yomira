/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.flow.MutableStateFlow
import org.koitharu.kotatsu.settings.compose.LocalAppSettings
import org.koitharu.kotatsu.ui.graphics.additiveChrome
import org.koitharu.kotatsu.ui.motion.MornyeMotion
import org.koitharu.kotatsu.ui.motion.rememberMotionPace
import org.koitharu.kotatsu.ui.motion.rememberReduceMotion
import kotlin.math.roundToInt

data class HeldContextMenuPlacement(
	val plateW: Int,
	val plateH: Int,
	val liftScale: Float,
	val visualLeft: Float,
	val visualTop: Float,
	val menuBelow: Boolean,
	val alignEnd: Boolean,
	val menuX: Int,
	val menuY: Int,
	val cardX: Int,
	val cardY: Int,
	val fromDx: Float,
	val fromDy: Float,
)

fun computeHeldContextMenuPlacement(
	containerWidth: Int,
	containerHeight: Int,
	margin: Int,
	gap: Int,
	pad: Int,
	safeTop: Int,
	safeBottom: Int,
	itemBounds: Rect,
	menuWidth: Int,
	menuHeight: Int,
): HeldContextMenuPlacement {
	val plateW = (itemBounds.width.roundToInt() + pad * 2).coerceAtLeast(1)
	val plateH = (itemBounds.height.roundToInt() + pad * 2).coerceAtLeast(1)
	val liftScale = ((containerWidth - margin * 2f) / plateW).coerceAtMost(1f)
	val visualW = plateW * liftScale
	val visualH = plateH * liftScale

	val visualLeft = (itemBounds.center.x - visualW / 2f)
		.coerceIn(margin.toFloat(), (containerWidth - margin - visualW).coerceAtLeast(margin.toFloat()))
	var visualTop = (itemBounds.center.y - visualH / 2f)
		.coerceIn(safeTop.toFloat(), (safeBottom - visualH).coerceAtLeast(safeTop.toFloat()))
	val menuBelow: Boolean
	when {
		visualTop + visualH + gap + menuHeight <= safeBottom -> menuBelow = true
		visualTop - gap - menuHeight >= safeTop -> menuBelow = false
		else -> {
			menuBelow = true
			visualTop = (safeBottom - menuHeight - gap - visualH).coerceAtLeast(safeTop.toFloat())
		}
	}
	val visualCenterX = visualLeft + visualW / 2f
	val visualCenterY = visualTop + visualH / 2f

	val alignEnd = visualCenterX > containerWidth / 2f
	val menuX = (if (alignEnd) visualLeft + visualW - menuWidth else visualLeft).roundToInt()
		.coerceIn(margin, (containerWidth - margin - menuWidth).coerceAtLeast(margin))
	val menuY = if (menuBelow) {
		(visualTop + visualH + gap).roundToInt().coerceAtMost((safeBottom - menuHeight).coerceAtLeast(safeTop))
	} else {
		(visualTop - gap - menuHeight).roundToInt().coerceAtLeast(safeTop)
	}

	val cardX = (visualCenterX - plateW / 2f).roundToInt()
	val cardY = (visualCenterY - plateH / 2f).roundToInt()
	val fromDx = itemBounds.center.x - visualCenterX
	val fromDy = itemBounds.center.y - visualCenterY
	return HeldContextMenuPlacement(
		plateW = plateW,
		plateH = plateH,
		liftScale = liftScale,
		visualLeft = visualLeft,
		visualTop = visualTop,
		menuBelow = menuBelow,
		alignEnd = alignEnd,
		menuX = menuX,
		menuY = menuY,
		cardX = cardX,
		cardY = cardY,
		fromDx = fromDx,
		fromDy = fromDy,
	)
}

/**
 * Long-press context menu that lifts the held item onto a frosted plate, blurs the page behind,
 * and pours [IosMenuRow] / [IosMenuQuickActions] out of the plate's nearest corner.
 */
@OptIn(ExperimentalHazeMaterialsApi::class, ExperimentalHazeApi::class)
@Composable
fun <T : Any> HeldContextMenu(
	item: T?,
	held: HeldItem?,
	hazeState: HazeState?,
	onDismiss: () -> Unit,
	onPreviewClick: ((T) -> Unit)? = null,
	onActiveChanged: ((Boolean) -> Unit)? = null,
	preview: (@Composable (T) -> Unit)? = null,
	actions: @Composable (T) -> Unit,
) {
	val requested = if (item != null && held != null) item to held else null
	var last by remember { mutableStateOf<Pair<T, HeldItem>?>(null) }
	var lastPreview by remember { mutableStateOf<(@Composable (T) -> Unit)?>(null) }
	if (requested != null && requested != last) {
		SideEffect {
			last = requested
			lastPreview = preview
		}
	}
	val shown = requested ?: last
	val open = requested != null
	val active = shown != null

	DisposableEffect(active) {
		onActiveChanged?.invoke(active)
		onDispose {
			if (active) onActiveChanged?.invoke(false)
		}
	}

	if (shown == null) return
	val (menuItem, heldItem) = shown

	val reduceMotion = rememberReduceMotion()
	val reduceDynamicBlur = rememberReduceDynamicBlur()
	val pace = rememberMotionPace()
	val frameMs = rememberFrameDurationMs()

	val progress = remember { Animatable(0f) }
	ObserveOverlayUnderlay(key = "held_menu", transitionActive = progress.isRunning)
	LaunchedEffect(open) {
		if (open) {
			if (!reduceMotion && progress.value == 0f) {
				awaitSteadyTransitionStart(frameDurationMs = frameMs, maxHoldMs = 90L)
			}
			progress.animateTo(
				1f,
				if (reduceMotion) {
					tween(durationMillis = 140, easing = LinearEasing)
				} else {
					MornyeMotion.glassMorphSpring(pace)
				},
			)
		} else {
			progress.animateTo(
				0f,
				if (reduceMotion) {
					tween(durationMillis = 110, easing = FastOutSlowInEasing)
				} else {
					MornyeMotion.fastLeavingSpec(pace)
				},
			)
			last = null
		}
	}

	BackHandler(enabled = open, onBack = onDismiss)

	val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
	val settings = LocalAppSettings.current
	val plainFlow = remember(settings) { settings?.glassPerformance ?: MutableStateFlow(false) }
	val plain by plainFlow.collectAsStateWithLifecycle()
	val surfaceFill = if (dark) Color(0xFF1C1C1E) else Color(0xFFF6F6F7)
	val plate = surfaceFill.copy(alpha = if (reduceDynamicBlur) 0.94f else 0.82f)
	val hairline = if (dark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
	val scrimColor = when {
		reduceDynamicBlur && dark -> Color.Black.copy(alpha = 0.62f)
		reduceDynamicBlur -> Color.Black.copy(alpha = 0.36f)
		dark -> Color.Black.copy(alpha = 0.42f)
		else -> Color.Black.copy(alpha = 0.16f)
	}
	val cardShape = ContinuousCornerShape(CARD_RADIUS)
	val platePadding = 8.dp
	val pictureShape = ContinuousCornerShape(CARD_RADIUS - platePadding)

	val insets = WindowInsets.safeDrawing
	var overlayOffset by remember { mutableStateOf(Offset.Zero) }

	Layout(
		modifier = Modifier
			.fillMaxSize()
			.onGloballyPositioned { overlayOffset = it.positionInWindow() }
			.then(if (open) Modifier else Modifier.pointerInput(Unit) { swallowAll() }),
		content = {
			val backdropAlpha = { progress.value.coerceIn(0f, 1f) }
			Spacer(
				Modifier
					.fillMaxSize()
					.then(
						if (reduceDynamicBlur || hazeState == null) {
							Modifier
						} else {
							Modifier.optimizedHazeEffect(
								state = hazeState,
								style = HazeMaterials.ultraThin(MaterialTheme.colorScheme.background),
							) {
								canDrawArea = { true }
							}
						},
					)
					.graphicsLayer { alpha = backdropAlpha() }
					.background(scrimColor)
					.clickable(
						interactionSource = remember { MutableInteractionSource() },
						indication = null,
						enabled = open,
						onClick = onDismiss,
					),
			)
			Box(
				Modifier
					.then(if (reduceMotion) Modifier else Modifier.shadow(20.dp, cardShape, clip = false))
					.pointerInput(Unit) {}
					.clip(cardShape)
					.background(plate)
					.border(0.5.dp, hairline, cardShape)
					.then(
						if (onPreviewClick != null) {
							Modifier.clickable(enabled = open) { onPreviewClick(menuItem) }
						} else {
							Modifier
						},
					)
					.padding(platePadding),
			) {
				val renderPreview = if (requested != null) preview else lastPreview
				if (renderPreview != null) {
					renderPreview(menuItem)
				} else {
					heldItem.image?.let { image ->
						Image(
							bitmap = image,
							contentDescription = null,
							contentScale = ContentScale.FillBounds,
							modifier = Modifier.fillMaxSize().clip(pictureShape),
						)
					}
				}
			}
			Column(
				Modifier
					.pointerInput(Unit) {}
					.iosMenuPanel(
						translucent = !reduceDynamicBlur,
						hazeState = hazeState,
						fillOverride = surfaceFill.copy(alpha = if (reduceDynamicBlur) 0.94f else 0.78f),
						rimOverride = hairline,
					)
					.padding(vertical = 8.dp),
			) {
				Column(Modifier.additiveChrome(dark && !plain)) {
					actions(menuItem)
				}
			}
		},
	) { measurables, constraints ->
		val width = constraints.maxWidth
		val height = constraints.maxHeight
		val margin = 12.dp.roundToPx()
		val gap = 10.dp.roundToPx()
		val pad = platePadding.roundToPx()
		val top = insets.getTop(this) + 8.dp.roundToPx()
		val bottom = height - insets.getBottom(this) - 8.dp.roundToPx()

		val backdrop = measurables[0].measure(Constraints.fixed(width, height))
		val itemBounds = heldItem.bounds.translate(-overlayOffset)
		val plateW = (itemBounds.width.roundToInt() + pad * 2).coerceAtLeast(1)
		val plateH = (itemBounds.height.roundToInt() + pad * 2).coerceAtLeast(1)
		val card = measurables[1].measure(Constraints.fixed(plateW, plateH))
		val liftScale = ((width - margin * 2f) / plateW).coerceAtMost(1f)
		val visualH = plateH * liftScale

		val menuWidth = (width - margin * 2).coerceAtMost(IosMenuWidth.roundToPx()).coerceAtLeast(0)
		val menuMaxHeight = (bottom - top - visualH.roundToInt() - gap).coerceAtLeast(0)
		val menu = measurables[2].measure(
			Constraints(minWidth = menuWidth, maxWidth = menuWidth, maxHeight = menuMaxHeight),
		)

		val placement = computeHeldContextMenuPlacement(
			containerWidth = width,
			containerHeight = height,
			margin = margin,
			gap = gap,
			pad = pad,
			safeTop = top,
			safeBottom = bottom,
			itemBounds = itemBounds,
			menuWidth = menuWidth,
			menuHeight = menu.height,
		)

		layout(width, height) {
			backdrop.place(0, 0)
			card.placeWithLayer(placement.cardX, placement.cardY) {
				val p = progress.value
				if (reduceMotion) {
					scaleX = placement.liftScale
					scaleY = placement.liftScale
					alpha = p.coerceIn(0f, 1f)
				} else {
					val scale = lerp(1f, placement.liftScale, p)
					scaleX = scale
					scaleY = scale
					translationX = lerp(placement.fromDx, 0f, p)
					translationY = lerp(placement.fromDy, 0f, p)
					alpha = (p * 3f).coerceIn(0f, 1f)
				}
			}
			menu.placeWithLayer(placement.menuX, placement.menuY) {
				val p = progress.value
				alpha = ((p - 0.1f) / 0.9f).coerceIn(0f, 1f)
				if (!reduceMotion) {
					transformOrigin = TransformOrigin(
						pivotFractionX = if (placement.alignEnd) 1f else 0f,
						pivotFractionY = if (placement.menuBelow) 0f else 1f,
					)
					val scale = lerp(0.55f, 1f, p)
					scaleX = scale
					scaleY = scale
					translationX = lerp(placement.fromDx, 0f, p)
					translationY = lerp(placement.fromDy, 0f, p)
				}
			}
		}
	}
}

private val CARD_RADIUS = 20.dp

private suspend fun PointerInputScope.swallowAll() {
	awaitPointerEventScope {
		while (true) {
			awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
		}
	}
}

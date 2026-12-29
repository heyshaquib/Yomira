/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.reader.ui

import android.graphics.Rect as AndroidRect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.prefs.ReaderMode
import org.koitharu.kotatsu.ui.components.ContinuousCornerShape
import org.koitharu.kotatsu.ui.components.LatchedReaderPopup
import org.koitharu.kotatsu.ui.components.LocalAppBackdrop
import org.koitharu.kotatsu.ui.components.LocalLiquidGlassEnabled
import org.koitharu.kotatsu.ui.components.PillSegmentedControl
import org.koitharu.kotatsu.ui.components.ThinSlider
import org.koitharu.kotatsu.ui.components.isGlassSupported
import org.koitharu.kotatsu.ui.components.liquidGlass
import org.koitharu.kotatsu.ui.components.rememberReduceDynamicBlur
import org.koitharu.kotatsu.ui.haptics.Haptic
import org.koitharu.kotatsu.ui.haptics.rememberHaptics
import org.koitharu.kotatsu.ui.motion.MornyeMotion
import org.koitharu.kotatsu.ui.motion.PROGRESS_VISIBILITY_THRESHOLD
import org.koitharu.kotatsu.ui.motion.mornyeGlassPress
import org.koitharu.kotatsu.ui.motion.rememberMornyeIconPopScale
import org.koitharu.kotatsu.ui.motion.rememberMotionPace
import org.koitharu.kotatsu.ui.motion.rememberReduceMotion
import kotlin.math.roundToInt

enum class ReaderHudPopupKind {
	DISPLAY,
	AUTOSCROLL,
	MORE,
}

@Stable
class ReaderHudState {
	var visible by mutableStateOf(false)
	var seriesTitle by mutableStateOf("")
	var chapterTitle by mutableStateOf("")
	var isIncognito by mutableStateOf(false)
	var isPeek by mutableStateOf(false)
	var currentPage by mutableIntStateOf(0)
	var totalPages by mutableIntStateOf(1)
	var isSliderEnabled by mutableStateOf(false)
	var isSliderSmooth by mutableStateOf(false)
	var isSliderReversed by mutableStateOf(false)
	var hasPrevChapter by mutableStateOf(false)
	var hasNextChapter by mutableStateOf(false)
	var isEpub by mutableStateOf(false)
	var isBookmarkAdded by mutableStateOf(false)
	var isHighlightPicking by mutableStateOf(false)
	var isAutoscrollActive by mutableStateOf(false)
	var isBrowserEnabled by mutableStateOf(false)
	var isPageCropActive by mutableStateOf(false)
	var isSearchable by mutableStateOf(false)
	var readerMode by mutableStateOf(ReaderMode.STANDARD)
	var epubReadingMode by mutableStateOf("scroll")
	var epubTheme by mutableStateOf("system")
	var epubFontFamily by mutableStateOf("serif")
	var epubFontSize by mutableIntStateOf(100)
	var brightnessOverride by mutableFloatStateOf(-1f)
	var autoscrollSpeed by mutableFloatStateOf(0.5f)
	var activePopup by mutableStateOf<ReaderHudPopupKind?>(null)

	private var topBarBounds: AndroidRect? = null
	private var bottomBarBounds: AndroidRect? = null
	private var popupBounds: AndroidRect? = null
	var bottomBarHeightPx by mutableIntStateOf(0)
		private set

	fun updateTopBounds(bounds: AndroidRect?) {
		topBarBounds = bounds
	}

	fun updateBottomBounds(bounds: AndroidRect?) {
		bottomBarBounds = bounds
		bottomBarHeightPx = bounds?.height() ?: 0
	}

	fun updatePopupBounds(bounds: AndroidRect?) {
		popupBounds = bounds
	}

	fun containsScreenPoint(rawX: Int, rawY: Int): Boolean {
		if (!visible && activePopup == null) return false
		if (visible && (topBarBounds?.contains(rawX, rawY) == true || bottomBarBounds?.contains(rawX, rawY) == true)) {
			return true
		}
		if (activePopup != null && popupBounds?.contains(rawX, rawY) == true) {
			return true
		}
		return false
	}
}

interface ReaderHudActions {
	fun onBackClick()
	fun onSearchClick()
	fun onSwitchPage(pageIndex: Int)
	fun onSwitchChapter(delta: Int)
	fun onBookmarkClick()
	fun onBookmarksSheetClick()
	fun onPagesSheetClick()
	fun onReaderModeChange(mode: ReaderMode)
	fun onEpubReadingModeChange(mode: String)
	fun onEpubThemeChange(theme: String)
	fun onEpubFontFamilyChange(family: String)
	fun onEpubFontSizeChange(size: Int)
	fun onBrightnessChange(fraction: Float)
	fun onAutoscrollToggle()
	fun onAutoscrollSpeedChange(speed: Float)
	fun onToggleCrop()
	fun onToggleRotation()
	fun onSavePage()
	fun onSharePage()
	fun onOpenInBrowser()
	fun onOpenFullSheet()
	fun onOpenSettings()
	fun onPopupOpenChanged(isOpen: Boolean)
}

@Composable
fun ReaderLiquidGlassHud(
	state: ReaderHudState,
	actions: ReaderHudActions,
	modifier: Modifier = Modifier,
) {
	val reduceMotion = rememberReduceMotion()
	val reduceBlur = rememberReduceDynamicBlur()
	val pace = rememberMotionPace()
	val haptics = rememberHaptics()
	val progress = remember { Animatable(if (state.visible) 1f else 0f) }

	LaunchedEffect(state.visible, reduceMotion, pace) {
		val target = if (state.visible) 1f else 0f
		if (progress.value == target) return@LaunchedEffect
		if (reduceMotion) {
			progress.animateTo(target, tween(durationMillis = if (state.visible) 120 else 90, easing = LinearEasing))
		} else if (state.visible) {
			progress.animateTo(1f, MornyeMotion.fastSpring(pace, PROGRESS_VISIBILITY_THRESHOLD))
		} else {
			state.activePopup = null
			actions.onPopupOpenChanged(false)
			progress.animateTo(0f, MornyeMotion.fastLeavingSpec(pace))
		}
	}

	LaunchedEffect(state.activePopup) {
		actions.onPopupOpenChanged(state.activePopup != null)
		if (state.activePopup == null) {
			state.updatePopupBounds(null)
		}
	}

	val visibleAlpha = progress.value.coerceIn(0f, 1f)
	if (visibleAlpha <= 0.002f && !state.visible) {
		state.updateTopBounds(null)
		state.updateBottomBounds(null)
		return
	}

	val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
	val useGlass = LocalLiquidGlassEnabled.current && isGlassSupported() && !reduceBlur && LocalAppBackdrop.current != null
	val surfaceFallback = if (isDark) Color(0xFF141416).copy(alpha = 0.90f) else Color(0xFFF6F6F7).copy(alpha = 0.94f)
	val readerGlassTint = if (isDark) Color(0xFF141416).copy(alpha = 0.62f) else Color(0xFFF6F6F7).copy(alpha = 0.72f)
	val contentColor = if (isDark) Color.White else Color(0xFF121214)
	val subtleColor = contentColor.copy(alpha = 0.65f)
	val accent = MaterialTheme.colorScheme.primary

	val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues()
	val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.displayCutout).asPaddingValues()

	var isScrubbing by remember { mutableStateOf(false) }
	var scrubFraction by remember(state.currentPage, state.totalPages) {
		mutableFloatStateOf(
			if (state.totalPages > 1) {
				state.currentPage.toFloat() / (state.totalPages - 1).toFloat()
			} else {
				0f
			},
		)
	}
	var lastScrubStep by remember { mutableIntStateOf(state.currentPage) }

	Box(modifier = modifier.fillMaxSize()) {
		// Top edge-to-edge translucent fade + frosted glass header
		Box(
			modifier = Modifier
				.align(Alignment.TopCenter)
				.fillMaxWidth()
				.graphicsLayer {
					alpha = visibleAlpha
					if (!reduceMotion) translationY = (1f - visibleAlpha) * -28.dp.toPx()
				}
				.background(
					Brush.verticalGradient(
						0f to MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
						0.72f to MaterialTheme.colorScheme.background.copy(alpha = 0.68f),
						1f to Color.Transparent,
					),
				)
				.padding(
					top = topInsets.calculateTopPadding() + 8.dp,
					bottom = 16.dp,
					start = 12.dp,
					end = 12.dp,
				)
				.onGloballyPositioned { coords ->
					val pos = coords.positionInWindow()
					state.updateTopBounds(
						AndroidRect(
							pos.x.roundToInt(),
							pos.y.roundToInt(),
							(pos.x + coords.size.width).roundToInt(),
							(pos.y + coords.size.height).roundToInt(),
						),
					)
				},
		) {
			Row(
				modifier = Modifier
					.fillMaxWidth()
					.pointerInput(Unit) {},
				verticalAlignment = Alignment.CenterVertically,
				horizontalArrangement = Arrangement.spacedBy(10.dp),
			) {
				GlassReaderCircleButton(
					iconRes = R.drawable.ic_arrow_back,
					contentDescription = stringResource(androidx.appcompat.R.string.abc_action_bar_up_description),
					useGlass = useGlass,
					fallbackColor = surfaceFallback,
					tint = contentColor,
					onClick = {
						haptics.play(Haptic.Tap)
						actions.onBackClick()
					},
				)

				Column(
					modifier = Modifier
						.weight(1f)
						.let { mod ->
							if (useGlass) mod.liquidGlass(CircleShape, surfaceTint = readerGlassTint, fallbackTint = surfaceFallback)
							else mod.clip(CircleShape).background(surfaceFallback, CircleShape).border(0.5.dp, contentColor.copy(alpha = 0.12f), CircleShape)
						}
						.clickable {
							haptics.play(Haptic.Tap)
							actions.onPagesSheetClick()
						}
						.padding(horizontal = 16.dp, vertical = 8.dp),
				) {
					Text(
						text = state.seriesTitle.ifBlank { stringResource(R.string.loading_) },
						style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
						color = contentColor,
						maxLines = 1,
						overflow = TextOverflow.Ellipsis,
					)
					val subtitle = when {
						state.isIncognito -> stringResource(R.string.incognito_mode)
						state.isPeek -> "${stringResource(R.string.peek_mode)} · ${state.chapterTitle}"
						else -> state.chapterTitle
					}.trim()
					if (subtitle.isNotEmpty()) {
						Text(
							text = subtitle,
							style = MaterialTheme.typography.bodySmall,
							color = if (state.isIncognito || state.isPeek) accent else subtleColor,
							maxLines = 1,
							overflow = TextOverflow.Ellipsis,
						)
					}
				}

				if (state.isSearchable) {
					GlassReaderCircleButton(
						iconRes = R.drawable.ic_search,
						contentDescription = stringResource(R.string.search),
						useGlass = useGlass,
						fallbackColor = surfaceFallback,
						tint = contentColor,
						onClick = {
							haptics.play(Haptic.Tap)
							actions.onSearchClick()
						},
					)
				}

				GlassReaderCircleButton(
					iconRes = R.drawable.ic_tune,
					contentDescription = stringResource(R.string.options),
					useGlass = useGlass,
					fallbackColor = surfaceFallback,
					tint = contentColor,
					onClick = {
						haptics.play(Haptic.Tap)
						actions.onOpenFullSheet()
					},
				)
			}
		}

		// Bottom floating Liquid Glass capsule bar + anchored latched popups
		Column(
			modifier = Modifier
				.align(Alignment.BottomCenter)
				.fillMaxWidth()
				.graphicsLayer {
					alpha = visibleAlpha
					if (!reduceMotion) translationY = (1f - visibleAlpha) * 32.dp.toPx()
				}
				.background(
					Brush.verticalGradient(
						0f to Color.Transparent,
						0.35f to MaterialTheme.colorScheme.background.copy(alpha = 0.45f),
						1f to MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
					),
				)
				.padding(
					start = 12.dp,
					end = 12.dp,
					top = 12.dp,
					bottom = bottomInsets.calculateBottomPadding() + 10.dp,
				),
			horizontalAlignment = Alignment.CenterHorizontally,
		) {
			AnimatedVisibility(
				visible = isScrubbing && state.totalPages > 1,
				enter = fadeIn(tween(90)) + scaleIn(initialScale = 0.9f),
				exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.9f),
			) {
				val maxIdx = (state.totalPages - 1).coerceAtLeast(1)
				val displayStep = (scrubFraction * maxIdx).roundToInt().coerceIn(0, maxIdx)
				val badgeText = if (state.isSliderSmooth) {
					"${(scrubFraction * 100).roundToInt()}%"
				} else {
					"${displayStep + 1} / ${state.totalPages}"
				}
				Surface(
					shape = CircleShape,
					color = surfaceFallback,
					modifier = Modifier.padding(bottom = 8.dp),
				) {
					Text(
						text = badgeText,
						style = MaterialTheme.typography.labelMedium.copy(
							fontWeight = FontWeight.SemiBold,
							fontFeatureSettings = "tnum",
						),
						color = contentColor,
						modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
					)
				}
			}

			val capsuleShape = remember { ContinuousCornerShape(26.dp) }
			Column(
				modifier = Modifier
					.widthIn(max = 520.dp)
					.fillMaxWidth()
					.onGloballyPositioned { coords ->
						val pos = coords.positionInWindow()
						state.updateBottomBounds(
							AndroidRect(
								pos.x.roundToInt(),
								pos.y.roundToInt(),
								(pos.x + coords.size.width).roundToInt(),
								(pos.y + coords.size.height).roundToInt(),
							),
						)
					}
					.pointerInput(Unit) {}
					.let { mod ->
						if (useGlass) mod.liquidGlass(capsuleShape, surfaceTint = readerGlassTint, fallbackTint = surfaceFallback)
						else mod.clip(capsuleShape).background(surfaceFallback).border(0.5.dp, contentColor.copy(alpha = 0.14f), capsuleShape)
					}
					.padding(horizontal = 12.dp, vertical = 10.dp),
				verticalArrangement = Arrangement.spacedBy(8.dp),
			) {
				// Page / progress scrubber row
				Row(
					modifier = Modifier.fillMaxWidth(),
					verticalAlignment = Alignment.CenterVertically,
					horizontalArrangement = Arrangement.spacedBy(8.dp),
				) {
					val leftChapterDelta = if (state.isSliderReversed) 1 else -1
					val rightChapterDelta = if (state.isSliderReversed) -1 else 1
					val leftEnabled = if (state.isSliderReversed) state.hasNextChapter else state.hasPrevChapter
					val rightEnabled = if (state.isSliderReversed) state.hasPrevChapter else state.hasNextChapter

					ReaderIconPill(
						iconRes = R.drawable.ic_prev,
						contentDescription = stringResource(R.string.prev_chapter),
						enabled = leftEnabled,
						tint = contentColor,
						onClick = {
							haptics.play(Haptic.Tap)
							actions.onSwitchChapter(leftChapterDelta)
						},
					)

					ThinSlider(
						value = scrubFraction,
						onValueChange = { fraction ->
							isScrubbing = true
							scrubFraction = fraction
							val maxIdx = (state.totalPages - 1).coerceAtLeast(1)
							val page = (fraction * maxIdx).roundToInt().coerceIn(0, maxIdx)
							if (state.isSliderSmooth) {
								actions.onSwitchPage(page)
							} else if (page != lastScrubStep) {
								lastScrubStep = page
								haptics.play(Haptic.Tick)
							}
						},
					onValueChangeFinished = {
						isScrubbing = false
						val maxIdx = (state.totalPages - 1).coerceAtLeast(1)
						val page = (scrubFraction * maxIdx).roundToInt().coerceIn(0, maxIdx)
						actions.onSwitchPage(page)
					},
					isRtl = state.isSliderReversed,
					activeColor = accent,
					inactiveColor = contentColor.copy(alpha = 0.22f),
					tickCount = 0,
					tickColor = contentColor.copy(alpha = 0.36f),
					enabled = state.isSliderEnabled && state.totalPages > 1,
					modifier = Modifier.weight(1f),
					)

					ReaderIconPill(
						iconRes = R.drawable.ic_action_skip,
						contentDescription = stringResource(R.string.next_chapter),
						enabled = rightEnabled,
						tint = contentColor,
						onClick = {
							haptics.play(Haptic.Tap)
							actions.onSwitchChapter(rightChapterDelta)
						},
					)
				}

				// Quick action pills + anchored LatchedReaderPopup hosts
				Row(
					modifier = Modifier.fillMaxWidth(),
					verticalAlignment = Alignment.CenterVertically,
					horizontalArrangement = Arrangement.SpaceBetween,
				) {
					val popScale = rememberMornyeIconPopScale(
						trigger = if (state.isEpub) state.isHighlightPicking else state.isBookmarkAdded,
					)
					val bookmarkActive = if (state.isEpub) state.isHighlightPicking else state.isBookmarkAdded
					ReaderIconPill(
						iconRes = when {
							state.isEpub && state.isHighlightPicking -> R.drawable.ic_ink_highlighter_filled
							state.isEpub -> R.drawable.ic_ink_highlighter
							state.isBookmarkAdded -> R.drawable.ic_bookmark_added
							else -> R.drawable.ic_bookmark
						},
						contentDescription = stringResource(
							when {
								state.isEpub -> R.string.highlight
								state.isBookmarkAdded -> R.string.bookmark_remove
								else -> R.string.bookmark_add
							},
						),
						enabled = true,
						tint = if (bookmarkActive) accent else contentColor,
						iconScale = popScale,
						onClick = {
							haptics.play(Haptic.Select)
							actions.onBookmarkClick()
						},
						onLongClick = {
							haptics.play(Haptic.Tap)
							actions.onBookmarksSheetClick()
						},
					)

					Box {
						val open = state.activePopup == ReaderHudPopupKind.DISPLAY
						ReaderIconPill(
							iconRes = R.drawable.ic_appearance,
							contentDescription = stringResource(R.string.appearance),
							enabled = true,
							tint = if (open) accent else contentColor,
							onClick = {
								haptics.play(Haptic.Tap)
								state.activePopup = if (open) null else ReaderHudPopupKind.DISPLAY
							},
						)
						LatchedReaderPopup(
							state = if (open) ReaderHudPopupKind.DISPLAY else null,
							onDismissRequest = { if (state.activePopup == ReaderHudPopupKind.DISPLAY) state.activePopup = null },
							alignEnd = false,
						) { _, interactive ->
							DisplayPopupContent(
								state = state,
								actions = actions,
								interactive = interactive,
								contentColor = contentColor,
								subtleColor = subtleColor,
								accent = accent,
								onDismiss = { state.activePopup = null },
							)
						}
					}

					Box {
						val open = state.activePopup == ReaderHudPopupKind.AUTOSCROLL
						ReaderIconPill(
							iconRes = R.drawable.ic_timer,
							contentDescription = stringResource(R.string.automatic_scroll),
							enabled = true,
							tint = if (open || state.isAutoscrollActive) accent else contentColor,
							onClick = {
								haptics.play(Haptic.Tap)
								state.activePopup = if (open) null else ReaderHudPopupKind.AUTOSCROLL
							},
						)
						LatchedReaderPopup(
							state = if (open) ReaderHudPopupKind.AUTOSCROLL else null,
							onDismissRequest = { if (state.activePopup == ReaderHudPopupKind.AUTOSCROLL) state.activePopup = null },
							alignEnd = false,
						) { _, interactive ->
							AutoscrollPopupContent(
								state = state,
								actions = actions,
								interactive = interactive,
								contentColor = contentColor,
								subtleColor = subtleColor,
								accent = accent,
							)
						}
					}

					ReaderIconPill(
						iconRes = R.drawable.ic_grid,
						contentDescription = stringResource(R.string.pages),
						enabled = true,
						tint = contentColor,
						onClick = {
							haptics.play(Haptic.Tap)
							actions.onPagesSheetClick()
						},
					)

					Box {
						val open = state.activePopup == ReaderHudPopupKind.MORE
						ReaderIconPill(
							iconRes = R.drawable.ic_more_horiz,
							contentDescription = stringResource(R.string.more),
							enabled = true,
							tint = if (open) accent else contentColor,
							onClick = {
								haptics.play(Haptic.Tap)
								state.activePopup = if (open) null else ReaderHudPopupKind.MORE
							},
						)
						LatchedReaderPopup(
							state = if (open) ReaderHudPopupKind.MORE else null,
							onDismissRequest = { if (state.activePopup == ReaderHudPopupKind.MORE) state.activePopup = null },
							alignEnd = true,
						) { _, interactive ->
							MoreActionsPopupContent(
								state = state,
								actions = actions,
								interactive = interactive,
								contentColor = contentColor,
								onDismiss = { state.activePopup = null },
							)
						}
					}
				}
			}
		}
	}
}

@Composable
private fun GlassReaderCircleButton(
	iconRes: Int,
	contentDescription: String,
	useGlass: Boolean,
	fallbackColor: Color,
	tint: Color,
	onClick: () -> Unit,
) {
	val glassTint = if (tint.luminance() > 0.5f) {
		Color(0xFF141416).copy(alpha = 0.62f)
	} else {
		Color(0xFFF6F6F7).copy(alpha = 0.72f)
	}
	Box(
		modifier = Modifier
			.size(42.dp)
			.mornyeGlassPress(pressedScale = 0.92f)
			.let { mod ->
				if (useGlass) mod.liquidGlass(CircleShape, surfaceTint = glassTint, fallbackTint = fallbackColor)
				else mod.clip(CircleShape).background(fallbackColor).border(0.5.dp, tint.copy(alpha = 0.14f), CircleShape)
			}
			.clickable(onClick = onClick),
		contentAlignment = Alignment.Center,
	) {
		Icon(
			painter = painterResource(iconRes),
			contentDescription = contentDescription,
			tint = tint,
			modifier = Modifier.size(20.dp),
		)
	}
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReaderIconPill(
	iconRes: Int,
	contentDescription: String,
	enabled: Boolean,
	tint: Color,
	onClick: () -> Unit,
	iconScale: Float = 1f,
	onLongClick: (() -> Unit)? = null,
) {
	val interactionSource = remember { MutableInteractionSource() }
	Box(
		modifier = Modifier
			.size(38.dp)
			.clip(CircleShape)
			.mornyeGlassPress(pressedScale = 0.90f, enabled = enabled)
			.combinedClickable(
				interactionSource = interactionSource,
				indication = null,
				enabled = enabled,
				onClick = onClick,
				onLongClick = onLongClick,
			),
		contentAlignment = Alignment.Center,
	) {
		Icon(
			painter = painterResource(iconRes),
			contentDescription = contentDescription,
			tint = if (enabled) tint else tint.copy(alpha = 0.35f),
			modifier = Modifier
				.size(20.dp)
				.graphicsLayer {
					if (iconScale != 1f) {
						scaleX = iconScale
						scaleY = iconScale
					}
				},
		)
	}
}

@Composable
private fun DisplayPopupContent(
	state: ReaderHudState,
	actions: ReaderHudActions,
	interactive: Boolean,
	contentColor: Color,
	subtleColor: Color,
	accent: Color,
	onDismiss: () -> Unit,
) {
	Column(
		modifier = Modifier
			.width(340.dp)
			.padding(16.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp),
	) {
		if (state.isEpub) {
			Text(
				text = stringResource(R.string.epub_read_mode),
				style = MaterialTheme.typography.labelLarge,
				color = contentColor,
			)
			val modes = listOf("scroll", "paged")
			PillSegmentedControl(
				options = listOf(stringResource(R.string.epub_mode_scroll), stringResource(R.string.epub_mode_paged)),
				selectedIndex = modes.indexOf(state.epubReadingMode).coerceAtLeast(0),
				onSelect = { idx -> if (interactive) actions.onEpubReadingModeChange(modes[idx]) },
			)
			Text(
				text = stringResource(R.string.theme),
				style = MaterialTheme.typography.labelLarge,
				color = contentColor,
			)
			val themes = listOf("system", "white", "gray", "black")
			PillSegmentedControl(
				options = listOf(
					stringResource(R.string.epub_theme_system),
					stringResource(R.string.epub_theme_light),
					stringResource(R.string.epub_theme_dark),
					stringResource(R.string.epub_theme_black),
				),
				selectedIndex = themes.indexOf(state.epubTheme).coerceAtLeast(0),
				onSelect = { idx -> if (interactive) actions.onEpubThemeChange(themes[idx]) },
			)
			Text(
				text = stringResource(R.string.epub_font_family),
				style = MaterialTheme.typography.labelLarge,
				color = contentColor,
			)
			val fonts = listOf("serif", "sans-serif", "monospace")
			PillSegmentedControl(
				options = listOf(
					stringResource(R.string.epub_font_serif),
					stringResource(R.string.epub_font_sans),
					stringResource(R.string.epub_font_mono),
				),
				selectedIndex = fonts.indexOf(state.epubFontFamily).coerceAtLeast(0),
				onSelect = { idx -> if (interactive) actions.onEpubFontFamilyChange(fonts[idx]) },
			)
			Row(
				modifier = Modifier.fillMaxWidth(),
				horizontalArrangement = Arrangement.SpaceBetween,
			) {
				Text(stringResource(R.string.epub_text_size), style = MaterialTheme.typography.labelMedium, color = contentColor)
				Text("${state.epubFontSize}%", style = MaterialTheme.typography.labelMedium, color = subtleColor)
			}
			ThinSlider(
				value = ((state.epubFontSize - 50) / 150f).coerceIn(0f, 1f),
				onValueChange = { f ->
					if (interactive) actions.onEpubFontSizeChange((50 + f * 150f).roundToInt().coerceIn(50, 200))
				},
				activeColor = accent,
				inactiveColor = contentColor.copy(alpha = 0.22f),
			)
		} else {
			Text(
				text = stringResource(R.string.read_mode),
				style = MaterialTheme.typography.labelLarge,
				color = contentColor,
			)
			val modes = listOf(ReaderMode.STANDARD, ReaderMode.REVERSED, ReaderMode.VERTICAL, ReaderMode.WEBTOON)
			PillSegmentedControl(
				options = listOf(
					stringResource(R.string.standard),
					stringResource(R.string.r_to_l),
					stringResource(R.string.vertical),
					stringResource(R.string.webtoon),
				),
				selectedIndex = modes.indexOf(state.readerMode).coerceAtLeast(0),
				onSelect = { idx -> if (interactive) actions.onReaderModeChange(modes[idx]) },
			)
		}

		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalAlignment = Alignment.CenterVertically,
		) {
			Text(stringResource(R.string.brightness), style = MaterialTheme.typography.labelMedium, color = contentColor)
			val autoLabel = if (state.brightnessOverride < 0f) {
				stringResource(R.string.epub_theme_system)
			} else {
				"${(state.brightnessOverride * 100f).roundToInt()}%"
			}
			Text(
				text = autoLabel,
				style = MaterialTheme.typography.labelMedium,
				color = accent,
				modifier = Modifier
					.clip(CircleShape)
					.clickable(enabled = interactive) { actions.onBrightnessChange(-1f) }
					.padding(horizontal = 6.dp, vertical = 2.dp),
			)
		}
		ThinSlider(
			value = if (state.brightnessOverride < 0f) 0.5f else state.brightnessOverride.coerceIn(0.05f, 1f),
			onValueChange = { f -> if (interactive) actions.onBrightnessChange(f.coerceIn(0.05f, 1f)) },
			activeColor = accent,
			inactiveColor = contentColor.copy(alpha = 0.22f),
		)

		Row(
			modifier = Modifier
				.fillMaxWidth()
				.clip(RoundedCornerShape(12.dp))
				.background(contentColor.copy(alpha = 0.10f))
				.clickable(enabled = interactive) {
					onDismiss()
					actions.onOpenFullSheet()
				}
				.padding(horizontal = 12.dp, vertical = 10.dp),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalAlignment = Alignment.CenterVertically,
		) {
			Text(stringResource(R.string.options), style = MaterialTheme.typography.labelLarge, color = contentColor)
			Icon(painterResource(R.drawable.ic_tune), null, tint = subtleColor, modifier = Modifier.size(18.dp))
		}
	}
}

@Composable
private fun AutoscrollPopupContent(
	state: ReaderHudState,
	actions: ReaderHudActions,
	interactive: Boolean,
	contentColor: Color,
	subtleColor: Color,
	accent: Color,
) {
	Column(
		modifier = Modifier
			.width(260.dp)
			.padding(16.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp),
	) {
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.SpaceBetween,
			verticalAlignment = Alignment.CenterVertically,
		) {
			Text(stringResource(R.string.automatic_scroll), style = MaterialTheme.typography.labelLarge, color = contentColor)
			Box(
				modifier = Modifier
					.clip(CircleShape)
					.background(if (state.isAutoscrollActive) accent else contentColor.copy(alpha = 0.14f))
					.clickable(enabled = interactive) { actions.onAutoscrollToggle() }
					.padding(horizontal = 12.dp, vertical = 6.dp),
			) {
				Text(
					text = stringResource(if (state.isAutoscrollActive) R.string.pause else R.string.resume),
					style = MaterialTheme.typography.labelMedium,
					color = if (state.isAutoscrollActive) MaterialTheme.colorScheme.onPrimary else contentColor,
				)
			}
		}
		Row(
			modifier = Modifier.fillMaxWidth(),
			horizontalArrangement = Arrangement.SpaceBetween,
		) {
			Text(stringResource(R.string.speed), style = MaterialTheme.typography.labelMedium, color = contentColor)
			Text("${(state.autoscrollSpeed * 100f).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = subtleColor)
		}
		ThinSlider(
			value = state.autoscrollSpeed.coerceIn(0f, 1f),
			onValueChange = { speed -> if (interactive) actions.onAutoscrollSpeedChange(speed) },
			activeColor = accent,
			inactiveColor = contentColor.copy(alpha = 0.22f),
		)
	}
}

@Composable
private fun MoreActionsPopupContent(
	state: ReaderHudState,
	actions: ReaderHudActions,
	interactive: Boolean,
	contentColor: Color,
	onDismiss: () -> Unit,
) {
	Column(
		modifier = Modifier
			.width(232.dp)
			.padding(vertical = 8.dp),
	) {
		PopupActionRow(R.drawable.ic_tune, stringResource(R.string.options), contentColor, interactive) {
			onDismiss()
			actions.onOpenFullSheet()
		}
		if (!state.isEpub) {
			PopupActionRow(
				R.drawable.ic_crop,
				stringResource(R.string.crop_pages),
				contentColor,
				interactive,
				trailingText = if (state.isPageCropActive) "✓" else null,
			) {
				onDismiss()
				actions.onToggleCrop()
			}
			PopupActionRow(R.drawable.ic_save, stringResource(R.string.save_page), contentColor, interactive) {
				onDismiss()
				actions.onSavePage()
			}
			PopupActionRow(R.drawable.ic_share, stringResource(R.string.share_page), contentColor, interactive) {
				onDismiss()
				actions.onSharePage()
			}
		}
		PopupActionRow(R.drawable.ic_screen_rotation, stringResource(R.string.screen_orientation), contentColor, interactive) {
			onDismiss()
			actions.onToggleRotation()
		}
		if (state.isBrowserEnabled) {
			PopupActionRow(R.drawable.ic_web, stringResource(R.string.open_in_browser), contentColor, interactive) {
				onDismiss()
				actions.onOpenInBrowser()
			}
		}
		PopupActionRow(R.drawable.ic_settings, stringResource(R.string.reader_settings), contentColor, interactive) {
			onDismiss()
			actions.onOpenSettings()
		}
	}
}

@Composable
private fun PopupActionRow(
	iconRes: Int,
	label: String,
	contentColor: Color,
	interactive: Boolean,
	trailingText: String? = null,
	onClick: () -> Unit,
) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.padding(horizontal = 8.dp)
			.clip(ContinuousCornerShape(12.dp))
			.clickable(enabled = interactive, onClick = onClick)
			.padding(horizontal = 12.dp, vertical = 10.dp),
		verticalAlignment = Alignment.CenterVertically,
		horizontalArrangement = Arrangement.spacedBy(10.dp),
	) {
		Icon(painterResource(iconRes), null, tint = contentColor, modifier = Modifier.size(19.dp))
		Text(label, style = MaterialTheme.typography.bodyMedium, color = contentColor, modifier = Modifier.weight(1f))
		if (trailingText != null) {
			Text(trailingText, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
		}
	}
}

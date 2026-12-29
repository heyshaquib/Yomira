/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package org.koitharu.kotatsu.main.ui.nav

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.prefs.AccentColor
import org.koitharu.kotatsu.settings.compose.LocalAccentColor
import org.koitharu.kotatsu.ui.components.FLOATING_BAR_MAX_WIDTH
import org.koitharu.kotatsu.ui.components.LocalAppBackdrop
import org.koitharu.kotatsu.ui.components.LocalLiquidGlassEnabled
import org.koitharu.kotatsu.ui.components.floatingtabbar.FloatingTabBar
import org.koitharu.kotatsu.ui.components.floatingtabbar.FloatingTabBarDefaults
import org.koitharu.kotatsu.ui.components.floatingtabbar.FloatingTabBarScrollConnection
import org.koitharu.kotatsu.ui.components.floatingtabbar.rememberFloatingTabBarScrollConnection
import org.koitharu.kotatsu.ui.components.glassContentColor
import org.koitharu.kotatsu.ui.components.glassIndicatorColor
import org.koitharu.kotatsu.ui.components.isGlassSupported
import org.koitharu.kotatsu.ui.components.liquidGlass
import org.koitharu.kotatsu.ui.components.rememberReduceDynamicBlur
import org.koitharu.kotatsu.ui.haptics.Haptic
import org.koitharu.kotatsu.ui.haptics.rememberHaptics

private val PILL_INSET = 4.dp
private val TAB_VERTICAL_PADDING = 6.5.dp
private val TAB_ICON_LABEL_GAP = 1.dp
private val TAB_ICON_SIZE = 24.dp

/**
 * Centered iOS 26 Floating Tab Bar powered by `FloatingTabBar` + `GlassSelectionPill`.
 * Samples [LocalAppBackdrop] on API 31+ when Liquid Glass is active, and falls back seamlessly
 * to Haze frost or solid tinted pills when blur/glass is off or on older OS versions.
 */
@Composable
fun GlassNavBar(
	items: List<FloatingNavBarItem>,
	selectedId: Int,
	showLabels: Boolean,
	onItemSelected: (Int) -> Unit,
	onItemReselected: (Int) -> Unit,
	modifier: Modifier = Modifier,
	showContinue: Boolean = false,
	onContinueClick: () -> Unit = {},
	onContinueLongClick: () -> Unit = {},
	scrollConnection: FloatingTabBarScrollConnection = rememberFloatingTabBarScrollConnection(),
) {
	if (items.isEmpty()) return
	val pillShape = remember { RoundedCornerShape(percent = 50) }
	val accent = LocalAccentColor.current
	val useGlass = LocalLiquidGlassEnabled.current && isGlassSupported() &&
		!rememberReduceDynamicBlur() && LocalAppBackdrop.current != null
	val contentColor = if (useGlass) glassContentColor() else MaterialTheme.colorScheme.onSurface
	val selectedColor = if (accent == AccentColor.MONOCHROME) {
		contentColor
	} else {
		MaterialTheme.colorScheme.primary
	}
	val unselectedColor = contentColor.copy(alpha = 0.65f)
	val indicatorColor = if (useGlass) {
		glassIndicatorColor()
	} else {
		MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
	}
	val haptics = rememberHaptics()
	val currentOnSelected by rememberUpdatedState(onItemSelected)
	val currentOnReselected by rememberUpdatedState(onItemReselected)
	val currentOnContinue by rememberUpdatedState(onContinueClick)
	val currentOnContinueLong by rememberUpdatedState(onContinueLongClick)

	val glassSurface: @Composable () -> Modifier = remember(pillShape) {
		@Composable {
			Modifier.liquidGlass(shape = pillShape)
		}
	}

	Box(
		modifier = modifier.fillMaxWidth(),
		contentAlignment = Alignment.Center,
	) {
		FloatingTabBar(
			selectedTabKey = selectedId,
			scrollConnection = scrollConnection,
			modifier = Modifier
				.widthIn(max = FLOATING_BAR_MAX_WIDTH)
				.fillMaxWidth(),
			tabBarContentModifier = glassSurface,
			colors = FloatingTabBarDefaults.colors(
				backgroundColor = Color.Transparent,
				accessoryBackgroundColor = Color.Transparent,
				indicatorColor = indicatorColor,
			),
			elevations = FloatingTabBarDefaults.elevations(
				inlineElevation = 0.dp,
				expandedElevation = 0.dp,
			),
			sizes = FloatingTabBarDefaults.sizes(
				tabBarContentPadding = PaddingValues(PILL_INSET),
				tabExpandedContentPadding = PaddingValues(vertical = TAB_VERTICAL_PADDING),
			),
			contentKey = remember(items, selectedId, showLabels, showContinue, contentColor, selectedColor) {
				listOf(items, selectedId, showLabels, showContinue, contentColor, selectedColor)
			},
			mergeStandaloneWhenExpanded = false,
		) {
			items.forEach { item ->
				val isSelected = item.id == selectedId
				val tint = if (isSelected) selectedColor else unselectedColor
				tab(
					key = item.id,
					icon = {
						val title = stringResource(item.titleRes)
						BadgedBox(
							badge = {
								if (item.badgeCount < 0) {
									Badge(
										containerColor = MaterialTheme.colorScheme.primary,
										modifier = Modifier.size(8.dp),
									)
								} else if (item.badgeCount > 0) {
									Badge(
										containerColor = MaterialTheme.colorScheme.primary,
										contentColor = MaterialTheme.colorScheme.onPrimary,
									) {
										Text(
											text = if (item.badgeCount > 99) "99+" else item.badgeCount.toString(),
											fontSize = 10.sp,
										)
									}
								}
							},
						) {
							Icon(
								painter = painterResource(resolveTabVectorIcon(item.icon, isSelected)),
								contentDescription = title,
								tint = tint,
								modifier = Modifier.size(TAB_ICON_SIZE),
							)
						}
					},
					title = {
						if (showLabels) {
							Text(
								text = stringResource(item.titleRes),
								style = MaterialTheme.typography.labelSmall.copy(
									fontSize = 10.sp,
									fontWeight = FontWeight.Medium,
									letterSpacing = 0.1.sp,
								),
								color = tint,
								maxLines = 1,
								overflow = TextOverflow.Ellipsis,
								modifier = Modifier.padding(top = TAB_ICON_LABEL_GAP),
							)
						}
					},
					onClick = {
						if (isSelected) {
							currentOnReselected(item.id)
						} else {
							haptics.play(Haptic.Select)
							currentOnSelected(item.id)
						}
					},
				)
			}

			if (showContinue) {
				standaloneTab(
					key = "standalone_continue",
					icon = {
						Icon(
							painter = painterResource(R.drawable.ic_read),
							contentDescription = stringResource(R.string._continue),
							tint = contentColor,
							modifier = Modifier.size(TAB_ICON_SIZE),
						)
					},
					onClick = {
						haptics.play(Haptic.Tap)
						currentOnContinue()
					},
					onLongClick = {
						haptics.play(Haptic.Select)
						currentOnContinueLong()
					},
				)
			}
		}
	}
}

@DrawableRes
private fun resolveTabVectorIcon(@DrawableRes resId: Int, selected: Boolean): Int = when (resId) {
	R.drawable.ic_history_selector -> if (selected) R.drawable.ic_history_checked else R.drawable.ic_history_normal
	R.drawable.ic_favourites_selector -> if (selected) R.drawable.ic_heart else R.drawable.ic_heart_outline
	R.drawable.ic_storage_selector -> if (selected) R.drawable.ic_storage_checked else R.drawable.ic_storage
	R.drawable.ic_explore_selector -> if (selected) R.drawable.ic_explore_checked else R.drawable.ic_explore_normal
	R.drawable.ic_suggestion_selector -> if (selected) R.drawable.ic_suggestion_checked else R.drawable.ic_suggestion
	R.drawable.ic_feed_selector -> if (selected) R.drawable.ic_feed_checked else R.drawable.ic_feed_normal
	R.drawable.ic_updated_selector -> if (selected) R.drawable.ic_updated_checked else R.drawable.ic_updated
	R.drawable.ic_bookmark_selector -> if (selected) R.drawable.ic_bookmark_checked else R.drawable.ic_bookmark
	else -> resId
}

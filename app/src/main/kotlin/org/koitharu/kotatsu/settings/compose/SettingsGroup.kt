package org.koitharu.kotatsu.settings.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.koitharu.kotatsu.core.ui.list.scrollSection
import org.koitharu.kotatsu.ui.components.ContinuousCornerShape

internal val LocalInsideSettingsGroupCard = compositionLocalOf { false }

/** Per-position corner radius — 24dp outer edges, 4dp internal seams. */
fun groupItemShape(index: Int, total: Int): Shape = when {
	total <= 1 -> RoundedCornerShape(24.dp)
	index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
	index == total - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
	else -> RoundedCornerShape(4.dp)
}

data class GroupItemPosition(val index: Int, val total: Int) {
	val shape: Shape get() = groupItemShape(index, total)
}

class SettingsGroupScope {
	internal val items = mutableListOf<@Composable (GroupItemPosition) -> Unit>()
	fun item(content: @Composable (GroupItemPosition) -> Unit) {
		items += content
	}
}

/**
 * Visual container for a stack of settings rows. Inside [LocalSettingsSheetStyle] (Melodrift modal
 * sheet), children sit inside a unified continuous-corner inset card with hairline dividers.
 */
@Composable
fun SettingsGroup(
	modifier: Modifier = Modifier,
	title: String? = null,
	content: SettingsGroupScope.() -> Unit,
) {
	val scope = SettingsGroupScope()
	scope.content()
	if (scope.items.isEmpty()) return
	val sheetStyle = LocalSettingsSheetStyle.current
	Column(modifier = modifier) {
		if (title != null) {
			SettingsGroupTitle(title, Modifier.scrollSection(title))
		}
		val total = scope.items.size
		if (sheetStyle) {
			val cardColor = MaterialTheme.colorScheme.surfaceVariant
			val dividerColor = MaterialTheme.colorScheme.outline
			Column(
				modifier = Modifier
					.fillMaxWidth()
					.clip(ContinuousCornerShape(24.dp))
					.background(cardColor),
			) {
				CompositionLocalProvider(LocalInsideSettingsGroupCard provides true) {
					scope.items.forEachIndexed { i, render ->
						render(GroupItemPosition(index = i, total = total))
						if (i < total - 1) {
							HorizontalDivider(
								modifier = Modifier.padding(horizontal = 16.dp),
								thickness = 0.5.dp,
								color = dividerColor,
							)
						}
					}
				}
			}
		} else {
			scope.items.forEachIndexed { i, render ->
				render(GroupItemPosition(index = i, total = total))
				if (i < total - 1) Spacer(Modifier.height(2.dp))
			}
		}
	}
}

/** Empty space above a title that's dropped while it stays at the top of the page. */
internal val SettingsTitleTopGap = 4.dp

@Composable
internal fun SettingsGroupTitle(
	title: String,
	modifier: Modifier = Modifier,
	topPadding: Dp = 8.dp + SettingsTitleTopGap,
) {
	if (LocalSettingsSheetStyle.current) {
		Text(
			text = title,
			style = MaterialTheme.typography.titleMedium.copy(
				fontSize = 15.sp,
				fontWeight = FontWeight.SemiBold,
			),
			color = MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = modifier.padding(start = 14.dp, top = 16.dp, bottom = 8.dp),
		)
	} else {
		Text(
			text = title,
			style = MaterialTheme.typography.titleSmall,
			fontWeight = FontWeight.SemiBold,
			color = MaterialTheme.colorScheme.primary,
			// Aligned with the title text of icon-less setting rows (12dp card padding)
			modifier = modifier.padding(start = 12.dp, top = topPadding, bottom = 8.dp),
		)
	}
}

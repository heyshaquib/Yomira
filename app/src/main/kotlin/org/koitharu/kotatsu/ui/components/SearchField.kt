/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.koitharu.kotatsu.R

val LocalSearchFieldOnSurface = staticCompositionLocalOf { false }

/**
 * Pill-shaped search field used at the top of grouped Settings and search sheets.
 */
@Composable
fun SearchField(
	query: String,
	onQueryChange: (String) -> Unit,
	onSubmit: () -> Unit,
	modifier: Modifier = Modifier,
	focusRequester: FocusRequester = remember { FocusRequester() },
	placeholder: String = stringResource(R.string.settings_search_hint),
	shape: Shape = RoundedCornerShape(11.dp),
	containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
	border: BorderStroke? = null,
	height: Dp = 46.dp,
) {
	val focusManager = LocalFocusManager.current
	val keyboardController = LocalSoftwareKeyboardController.current
	val submit = {
		onSubmit()
		focusManager.clearFocus()
	}
	Row(
		modifier = modifier
			.fillMaxWidth()
			.then(
				if (LocalSearchFieldOnSurface.current) {
					Modifier.fillMaxHeight()
				} else {
					Modifier
						.height(height)
						.clip(shape)
						.background(containerColor, shape)
						.then(if (border != null) Modifier.border(border, shape) else Modifier)
				},
			)
			.padding(start = 8.dp, end = 12.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Icon(
			imageVector = Icons.Rounded.Search,
			contentDescription = stringResource(R.string.search),
			tint = MaterialTheme.colorScheme.onSurfaceVariant,
			modifier = Modifier
				.size(32.dp)
				.clip(CircleShape)
				.clickable(enabled = query.isNotBlank(), onClick = submit)
				.padding(6.dp),
		)
		Spacer(Modifier.width(4.dp))
		Box(Modifier.weight(1f)) {
			if (query.isEmpty()) {
				Text(
					text = placeholder,
					style = MaterialTheme.typography.bodyLarge,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
			}
			BasicTextField(
				value = query,
				onValueChange = onQueryChange,
				singleLine = true,
				textStyle = MaterialTheme.typography.bodyLarge.copy(
					color = MaterialTheme.colorScheme.onBackground,
				),
				cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
				keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
				keyboardActions = KeyboardActions(onSearch = { submit() }),
				modifier = Modifier
					.fillMaxWidth()
					.focusRequester(focusRequester),
			)
		}
		if (query.isNotEmpty()) {
			Box(
				modifier = Modifier
					.size(28.dp)
					.clip(CircleShape)
					.clickable {
						onQueryChange("")
						focusRequester.requestFocus()
						keyboardController?.show()
					},
				contentAlignment = Alignment.Center,
			) {
				Icon(
					imageVector = Icons.Rounded.Close,
					contentDescription = stringResource(R.string.clear),
					tint = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.size(18.dp),
				)
			}
		}
	}
}

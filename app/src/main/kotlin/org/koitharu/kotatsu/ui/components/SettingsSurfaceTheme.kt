/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

val LocalThinSettingsIcons = staticCompositionLocalOf { false }

fun settingsCanvasColor(colorScheme: ColorScheme): Color =
	if (colorScheme.background.luminance() < 0.5f) Color.Black else Color(0xFFF2F2F7)

@Composable
fun SettingsSurfaceTheme(content: @Composable () -> Unit) {
	val scheme = MaterialTheme.colorScheme
	val dark = scheme.background.luminance() < 0.5f
	val canvas = settingsCanvasColor(scheme)
	val settingsScheme = remember(scheme, dark, canvas) {
		if (dark) {
			scheme.copy(
				background = canvas,
				surface = canvas,
				surfaceVariant = Color(0xFF1C1C1E),
				onSurfaceVariant = Color(0xFF98989F),
				outline = Color.White.copy(alpha = 0.12f),
			)
		} else {
			scheme.copy(
				background = canvas,
				surface = canvas,
				surfaceVariant = Color.White,
				onSurfaceVariant = Color(0xFF6C6C70),
				outline = Color.Black.copy(alpha = 0.10f),
			)
		}
	}
	CompositionLocalProvider(LocalThinSettingsIcons provides true) {
		MaterialTheme(
			colorScheme = settingsScheme,
			typography = MaterialTheme.typography,
			content = content,
		)
	}
}

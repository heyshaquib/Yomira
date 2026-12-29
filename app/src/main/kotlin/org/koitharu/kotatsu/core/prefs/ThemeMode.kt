package org.koitharu.kotatsu.core.prefs

import androidx.annotation.Keep
import androidx.annotation.StyleRes
import androidx.appcompat.app.AppCompatDelegate
import org.koitharu.kotatsu.R

/**
 * The 3 app-wide theme modes matched to Melodrift.
 * [DARK] uses pure OLED black (`#000000`) as its background.
 */
@Keep
enum class ThemeMode(val label: String) {
	SYSTEM("System"),
	LIGHT("Light"),
	DARK("Dark"),
	;

	val nightModeInt: Int
		get() = when (this) {
			SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
			LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
			DARK -> AppCompatDelegate.MODE_NIGHT_YES
		}
}

/**
 * The 2 app-wide accent palettes matched to Melodrift.
 */
@Keep
enum class AccentColor {
	RED,
	MONOCHROME,
	;

	@get:StyleRes
	val overlayStyleResId: Int
		get() = when (this) {
			RED -> R.style.ThemeOverlay_Yomira_Red
			MONOCHROME -> R.style.ThemeOverlay_Yomira_Monochrome
		}
}

/**
 * SF Pro Display font optical weight mode matched to Melodrift (`Theme.kt`).
 * [DEFAULT] draws each weight one cut lighter and spaces it to Apple Music's screens;
 * [LEGACY] draws the heavier, tighter cut.
 */
@Keep
enum class AppFont {
	DEFAULT,
	LEGACY,
}

/**
 * Migrates any legacy Yomira theme preference (`"-1"` / `"1"` / `"2"`, `"SYSTEM"` / `"LIGHT"` / `"DARK"`,
 * `"BLACK"`, or `isAmoled == true`) into [ThemeMode].
 */
fun migrateLegacyThemeMode(rawTheme: String?, isAmoled: Boolean = false): ThemeMode {
	val token = rawTheme?.trim()?.uppercase()
	if (isAmoled && token != "1" && token != "LIGHT") {
		return ThemeMode.DARK
	}
	return when (token) {
		"1", "LIGHT" -> ThemeMode.LIGHT
		"2", "DARK", "BLACK", "AMOLED" -> ThemeMode.DARK
		"-1", "SYSTEM", "FOLLOW_SYSTEM", null, "" -> if (isAmoled) ThemeMode.DARK else ThemeMode.SYSTEM
		else -> if (isAmoled) ThemeMode.DARK else ThemeMode.SYSTEM
	}
}

/**
 * Migrates any persisted accent string or legacy 15-scheme `ColorScheme` name into [AccentColor].
 * All old colored themes (`DEFAULT`, `EXPRESSIVE`, `MIKU`, etc.) safely map to [AccentColor.RED].
 */
fun migrateLegacyAccentColor(rawAccent: String?, rawLegacyColorScheme: String? = null): AccentColor {
	return when (rawAccent?.trim()?.uppercase()) {
		"MONOCHROME", "MONO" -> AccentColor.MONOCHROME
		"RED" -> AccentColor.RED
		else -> when (rawLegacyColorScheme?.trim()?.uppercase()) {
			"MONOCHROME" -> AccentColor.MONOCHROME
			else -> AccentColor.RED
		}
	}
}

/**
 * Migrates persisted font mode into [AppFont].
 */
fun migrateLegacyAppFont(rawFont: String?): AppFont {
	return when (rawFont?.trim()?.uppercase()) {
		"LEGACY" -> AppFont.LEGACY
		else -> AppFont.DEFAULT
	}
}

/**
 * Resolves the Android 12/13+ splash theme resource for the current [ThemeMode] + [AccentColor].
 * Uses ONLY the base [R.style.Theme_Kotatsu_Splash] (for dynamic `SYSTEM + RED`) and the 4 explicit
 * styles (`LightRed`, `LightMonochrome`, `DarkRed`, `DarkMonochrome`).
 */
@StyleRes
fun resolveSplashThemeResId(
	mode: ThemeMode,
	accent: AccentColor,
	isSystemDark: Boolean,
): Int = when (mode) {
	ThemeMode.LIGHT -> when (accent) {
		AccentColor.RED -> R.style.Theme_Kotatsu_Splash_LightRed
		AccentColor.MONOCHROME -> R.style.Theme_Kotatsu_Splash_LightMonochrome
	}
	ThemeMode.DARK -> when (accent) {
		AccentColor.RED -> R.style.Theme_Kotatsu_Splash_DarkRed
		AccentColor.MONOCHROME -> R.style.Theme_Kotatsu_Splash_DarkMonochrome
	}
	ThemeMode.SYSTEM -> when (accent) {
		AccentColor.RED -> R.style.Theme_Kotatsu_Splash
		AccentColor.MONOCHROME -> if (isSystemDark) {
			R.style.Theme_Kotatsu_Splash_DarkMonochrome
		} else {
			R.style.Theme_Kotatsu_Splash_LightMonochrome
		}
	}
}

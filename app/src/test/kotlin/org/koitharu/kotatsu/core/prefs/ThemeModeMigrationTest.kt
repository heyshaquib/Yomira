package org.koitharu.kotatsu.core.prefs

import androidx.appcompat.app.AppCompatDelegate
import org.junit.Assert.assertEquals
import org.junit.Test
import org.koitharu.kotatsu.R

class ThemeModeMigrationTest {

	@Test
	fun `legacy integer theme preferences migrate safely to 3 modes`() {
		assertEquals(ThemeMode.LIGHT, migrateLegacyThemeMode("1", isAmoled = false))
		assertEquals(ThemeMode.LIGHT, migrateLegacyThemeMode("1", isAmoled = true))
		assertEquals(ThemeMode.DARK, migrateLegacyThemeMode("2", isAmoled = false))
		assertEquals(ThemeMode.DARK, migrateLegacyThemeMode("-1", isAmoled = true))
		assertEquals(ThemeMode.SYSTEM, migrateLegacyThemeMode("-1", isAmoled = false))
		assertEquals(ThemeMode.SYSTEM, migrateLegacyThemeMode(null, isAmoled = false))
		assertEquals(ThemeMode.DARK, migrateLegacyThemeMode("BLACK", isAmoled = false))
		assertEquals(ThemeMode.DARK, migrateLegacyThemeMode("AMOLED", isAmoled = false))
		assertEquals(ThemeMode.SYSTEM, migrateLegacyThemeMode("unknown_value", isAmoled = false))
	}

	@Test
	fun `nightModeInt maps to AppCompatDelegate constants`() {
		assertEquals(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, ThemeMode.SYSTEM.nightModeInt)
		assertEquals(AppCompatDelegate.MODE_NIGHT_NO, ThemeMode.LIGHT.nightModeInt)
		assertEquals(AppCompatDelegate.MODE_NIGHT_YES, ThemeMode.DARK.nightModeInt)
	}

	@Test
	fun `legacy color schemes migrate strictly to Red or Monochrome`() {
		assertEquals(AccentColor.MONOCHROME, migrateLegacyAccentColor("MONOCHROME", null))
		assertEquals(AccentColor.MONOCHROME, migrateLegacyAccentColor("mono", null))
		assertEquals(AccentColor.MONOCHROME, migrateLegacyAccentColor(null, "MONOCHROME"))
		assertEquals(AccentColor.RED, migrateLegacyAccentColor("RED", null))
		assertEquals(AccentColor.RED, migrateLegacyAccentColor(null, "MIKU"))
		assertEquals(AccentColor.RED, migrateLegacyAccentColor(null, "EXPRESSIVE"))
		assertEquals(AccentColor.RED, migrateLegacyAccentColor(null, null))
	}

	@Test
	fun `font migration defaults to SF Pro shifted optical cut`() {
		assertEquals(AppFont.LEGACY, migrateLegacyAppFont("LEGACY"))
		assertEquals(AppFont.LEGACY, migrateLegacyAppFont("legacy"))
		assertEquals(AppFont.DEFAULT, migrateLegacyAppFont("DEFAULT"))
		assertEquals(AppFont.DEFAULT, migrateLegacyAppFont(null))
	}

	@Test
	fun `splash theme resolves strictly across 4 styles plus System Red`() {
		assertEquals(
			R.style.Theme_Kotatsu_Splash_LightRed,
			resolveSplashThemeResId(ThemeMode.LIGHT, AccentColor.RED, isSystemDark = false),
		)
		assertEquals(
			R.style.Theme_Kotatsu_Splash_LightMonochrome,
			resolveSplashThemeResId(ThemeMode.LIGHT, AccentColor.MONOCHROME, isSystemDark = false),
		)
		assertEquals(
			R.style.Theme_Kotatsu_Splash_DarkRed,
			resolveSplashThemeResId(ThemeMode.DARK, AccentColor.RED, isSystemDark = true),
		)
		assertEquals(
			R.style.Theme_Kotatsu_Splash_DarkMonochrome,
			resolveSplashThemeResId(ThemeMode.DARK, AccentColor.MONOCHROME, isSystemDark = false),
		)
		assertEquals(
			R.style.Theme_Kotatsu_Splash,
			resolveSplashThemeResId(ThemeMode.SYSTEM, AccentColor.RED, isSystemDark = true),
		)
		assertEquals(
			R.style.Theme_Kotatsu_Splash_LightMonochrome,
			resolveSplashThemeResId(ThemeMode.SYSTEM, AccentColor.MONOCHROME, isSystemDark = false),
		)
		assertEquals(
			R.style.Theme_Kotatsu_Splash_DarkMonochrome,
			resolveSplashThemeResId(ThemeMode.SYSTEM, AccentColor.MONOCHROME, isSystemDark = true),
		)
	}
}

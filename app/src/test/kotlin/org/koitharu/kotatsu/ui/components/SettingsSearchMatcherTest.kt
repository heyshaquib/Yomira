package org.koitharu.kotatsu.ui.components

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.settings.AppearanceSettingsFragment
import org.koitharu.kotatsu.settings.search.SettingsItem
import org.koitharu.kotatsu.settings.search.filterSettingsItems

class SettingsSearchMatcherTest {

	@Test
	fun settingsSearchRanksExactAndPrefixMatchesAboveKeywordMatches() {
		val items = listOf(
			SettingsItem(
				key = AppSettings.KEY_LIQUID_GLASS,
				title = "Liquid Glass",
				breadcrumbs = listOf("Appearance", "Theme"),
				searchText = "Liquid Glass liquid_glass Refracting glass blur Android 12",
				fragmentClass = AppearanceSettingsFragment::class.java,
			),
			SettingsItem(
				key = AppSettings.KEY_REDUCE_DYNAMIC_BLUR,
				title = "Blur",
				breadcrumbs = listOf("Appearance", "Theme"),
				searchText = "Blur reduce_dynamic_blur Frosted backdrop blur behind bars",
				fragmentClass = AppearanceSettingsFragment::class.java,
			),
			SettingsItem(
				key = AppSettings.KEY_MOTION_PACE,
				title = "Animation speed",
				breadcrumbs = listOf("Appearance", "Theme"),
				searchText = "Animation speed motion_pace 0.5x 1x 1.5x 2x mornye",
				fragmentClass = AppearanceSettingsFragment::class.java,
			),
			SettingsItem(
				key = AppSettings.KEY_GLASS_PERFORMANCE,
				title = "High performance mode",
				breadcrumbs = listOf("Appearance", "Theme"),
				searchText = "High performance mode glass_performance lighter blur sampling",
				fragmentClass = AppearanceSettingsFragment::class.java,
			),
		)

		val blurResults = filterSettingsItems(items, "blur")
		assertTrue(blurResults.isNotEmpty())
		assertEquals(AppSettings.KEY_REDUCE_DYNAMIC_BLUR, blurResults.first().key)
		assertTrue(blurResults.any { it.key == AppSettings.KEY_LIQUID_GLASS })

		val paceResults = filterSettingsItems(items, "mornye 2x")
		assertEquals(1, paceResults.size)
		assertEquals(AppSettings.KEY_MOTION_PACE, paceResults.first().key)

		val emptyResults = filterSettingsItems(items, "   ")
		assertEquals(items.size, emptyResults.size)
	}

	@Test
	fun settingsCanvasUsesPureBlackInDarkModeAndIosLightGreyInLightMode() {
		val dark = darkColorScheme(background = Color.Black)
		assertEquals(Color.Black, settingsCanvasColor(dark))

		val light = androidx.compose.material3.lightColorScheme(background = Color.White)
		assertEquals(Color(0xFFF2F2F7), settingsCanvasColor(light))
	}
}

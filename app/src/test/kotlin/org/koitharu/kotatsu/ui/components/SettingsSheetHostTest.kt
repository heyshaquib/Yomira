package org.koitharu.kotatsu.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koitharu.kotatsu.ui.navigation.RouteEntry
import org.koitharu.kotatsu.ui.navigation.YomiraRoute
import org.koitharu.kotatsu.ui.navigation.YomiraSettingsCategory
import org.koitharu.kotatsu.ui.navigation.YomiraSettingsChoiceKind

class SettingsSheetHostTest {

	@Test
	fun `partitionSettingsStack closed when Settings not present`() {
		val downloads = RouteEntry(1L, YomiraRoute.Downloads, 0)
		val result = partitionSettingsStack(
			entries = listOf(downloads),
			detailCount = 0,
			visibleEntry = downloads,
		)
		assertFalse(result.isOpen)
		assertTrue(result.sheetStack.isEmpty())
		assertEquals(downloads, result.underlayEntry)
		assertNull(result.underlayDetailIndex)
	}

	@Test
	fun `partitionSettingsStack captures Settings slice cleanly`() {
		val settings = RouteEntry(10L, YomiraRoute.Settings, 0)
		val section = RouteEntry(11L, YomiraRoute.SettingsSection(YomiraSettingsCategory.APPEARANCE), 0)
		val choice = RouteEntry(12L, YomiraRoute.SettingsChoice(YomiraSettingsChoiceKind.FONT), 0)
		val result = partitionSettingsStack(
			entries = listOf(settings, section, choice),
			detailCount = 0,
			visibleEntry = choice,
		)
		assertTrue(result.isOpen)
		assertEquals(listOf(settings, section, choice), result.sheetStack)
		assertNull(result.underlayEntry)
		assertNull(result.underlayDetailIndex)
	}

	@Test
	fun `partitionSettingsStack preserves route or detail underneath Settings`() {
		val sources = RouteEntry(1L, YomiraRoute.SourcesCatalog(false), 0)
		val settings = RouteEntry(2L, YomiraRoute.Settings, 0)
		val about = RouteEntry(3L, YomiraRoute.SettingsAbout, 0)
		val result = partitionSettingsStack(
			entries = listOf(sources, settings, about),
			detailCount = 0,
			visibleEntry = about,
		)
		assertTrue(result.isOpen)
		assertEquals(listOf(settings, about), result.sheetStack)
		assertEquals(sources, result.underlayEntry)
		assertNull(result.underlayDetailIndex)

		val settingsOverDetail = RouteEntry(4L, YomiraRoute.Settings, 1)
		val detailResult = partitionSettingsStack(
			entries = listOf(settingsOverDetail),
			detailCount = 1,
			visibleEntry = settingsOverDetail,
		)
		assertTrue(detailResult.isOpen)
		assertEquals(0, detailResult.underlayDetailIndex)
		assertNull(detailResult.underlayEntry)
	}

	@Test
	fun `partitionSettingsStack steps aside when Detail opens above Settings`() {
		val settings = RouteEntry(1L, YomiraRoute.Settings, 0)
		val detailResult = partitionSettingsStack(
			entries = listOf(settings),
			detailCount = 1,
			visibleEntry = null,
		)
		assertFalse(detailResult.isOpen)
	}

	@Test
	fun `predictiveBackPreview caps drop at 25 percent and clamps`() {
		assertEquals(1.0f, computePredictiveBackPreviewFraction(0f), 0.0001f)
		assertEquals(0.875f, computePredictiveBackPreviewFraction(0.5f), 0.0001f)
		assertEquals(0.75f, computePredictiveBackPreviewFraction(1.0f), 0.0001f)
		assertEquals(0.75f, computePredictiveBackPreviewFraction(2.0f), 0.0001f)
		assertEquals(1.0f, computePredictiveBackPreviewFraction(-0.5f), 0.0001f)
	}

	@Test
	fun `dragDismiss obeys downward threshold, upward fling cancel, and bounded velocity`() {
		assertTrue(
			shouldDismissSettingsDrag(
				dragOffsetPx = 300f,
				availableTravelPx = 1000f,
				velocityYPxPerSec = 100f,
				thresholdPx = 280f,
				velocityThresholdPx = 900f,
			),
		)
		assertTrue(
			shouldDismissSettingsDrag(
				dragOffsetPx = 40f,
				availableTravelPx = 1000f,
				velocityYPxPerSec = 1200f,
				thresholdPx = 280f,
				velocityThresholdPx = 900f,
			),
		)
		assertFalse(
			shouldDismissSettingsDrag(
				dragOffsetPx = 500f,
				availableTravelPx = 1000f,
				velocityYPxPerSec = -800f,
				thresholdPx = 280f,
				velocityThresholdPx = 900f,
			),
		)

		val v = computeDismissInitialVelocity(
			velocityYPxPerSec = 5000f,
			availableTravelPx = 1000f,
			startOpenFraction = 0.8f,
			pace = 1.0f,
		)
		assertTrue(v < 0f)
	}
}

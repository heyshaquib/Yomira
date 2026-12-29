package org.koitharu.kotatsu.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koitharu.kotatsu.ui.navigation.DetailStackEntry
import org.koitharu.kotatsu.ui.navigation.RouteEntry
import org.koitharu.kotatsu.ui.navigation.YomiraDestination
import org.koitharu.kotatsu.ui.navigation.YomiraRoute
import org.koitharu.kotatsu.ui.navigation.buildYomiraDestinations

class CupertinoSlideNavHostTest {

	@Test
	fun `slideLayout pushes from right in LTR and shifts underneath left 33 percent`() {
		val width = 1000f
		val start = computeCupertinoSlideLayout(topPresence = 0f, containerWidthPx = width, rtlSign = 1f)
		assertEquals(width, start.topOffsetPx, 0.01f)
		assertEquals(0f, start.underneathOffsetPx, 0.01f)

		val mid = computeCupertinoSlideLayout(topPresence = 0.5f, containerWidthPx = width, rtlSign = 1f)
		assertEquals(500f, mid.topOffsetPx, 0.01f)
		assertEquals(-165f, mid.underneathOffsetPx, 0.01f)
		assertTrue(mid.leadingShadowAlpha > 0f)
		assertTrue(mid.underneathScrimAlpha > 0f)

		val settled = computeCupertinoSlideLayout(topPresence = 1f, containerWidthPx = width, rtlSign = 1f)
		assertEquals(0f, settled.topOffsetPx, 0.01f)
		assertEquals(-330f, settled.underneathOffsetPx, 0.01f)
		assertEquals(0f, settled.leadingShadowAlpha, 0.0001f)
	}

	@Test
	fun `slideLayout mirrors push and parallax directions in RTL`() {
		val width = 1000f
		val start = computeCupertinoSlideLayout(topPresence = 0f, containerWidthPx = width, rtlSign = -1f)
		assertEquals(-width, start.topOffsetPx, 0.01f)

		val settled = computeCupertinoSlideLayout(topPresence = 1f, containerWidthPx = width, rtlSign = -1f)
		assertEquals(0f, settled.topOffsetPx, 0.01f)
		assertEquals(330f, settled.underneathOffsetPx, 0.01f)
	}

	@Test
	fun `predictiveBackPreview caps horizontal scrub at 85 percent`() {
		assertEquals(1.0f, computeCupertinoPredictivePresence(0f), 0.0001f)
		assertEquals(0.575f, computeCupertinoPredictivePresence(0.5f), 0.0001f)
		assertEquals(0.15f, computeCupertinoPredictivePresence(1.0f), 0.0001f)
	}

	@Test
	fun `edgeSwipeHelpers respect RTL zone and commit thresholds`() {
		assertTrue(isInLeadingEdgeZone(pointerX = 20f, containerWidthPx = 1000f, edgeZonePx = 60f, isRtl = false))
		assertFalse(isInLeadingEdgeZone(pointerX = 980f, containerWidthPx = 1000f, edgeZonePx = 60f, isRtl = false))

		assertTrue(isInLeadingEdgeZone(pointerX = 980f, containerWidthPx = 1000f, edgeZonePx = 60f, isRtl = true))
		assertFalse(isInLeadingEdgeZone(pointerX = 20f, containerWidthPx = 1000f, edgeZonePx = 60f, isRtl = true))

		assertTrue(shouldCommitLeadingEdgeSwipe(topPresence = 0.60f, velocityXPxPerSec = 0f, rtlSign = 1f, velocityThresholdPx = 2000f))
		assertTrue(shouldCommitLeadingEdgeSwipe(topPresence = 0.85f, velocityXPxPerSec = 2500f, rtlSign = 1f, velocityThresholdPx = 2000f))
		assertTrue(shouldCommitLeadingEdgeSwipe(topPresence = 0.85f, velocityXPxPerSec = -2500f, rtlSign = -1f, velocityThresholdPx = 2000f))
		assertFalse(shouldCommitLeadingEdgeSwipe(topPresence = 0.80f, velocityXPxPerSec = 100f, rtlSign = 1f, velocityThresholdPx = 2000f))
	}

	@Test
	fun `buildYomiraDestinations interleaves routes and details by depth`() {
		val downloads = RouteEntry(1L, YomiraRoute.Downloads, detailDepth = 0)
		val chapters = RouteEntry(2L, YomiraRoute.Chapters(42L), detailDepth = 1)
		val detail1 = DetailStackEntry("detail:42:1", 42L, null, "manga:42", null)
		val detail2 = DetailStackEntry("detail:99:2", 99L, null, "manga:99", null)
		val stack = buildYomiraDestinations(
			selectedTabId = 0,
			entries = listOf(downloads, chapters),
			details = listOf(detail1, detail2),
		)
		assertEquals(
			listOf(
				YomiraDestination.Root(0),
				YomiraDestination.Route(downloads),
				YomiraDestination.Details(detail1),
				YomiraDestination.Route(chapters),
				YomiraDestination.Details(detail2),
			),
			stack,
		)
	}
}

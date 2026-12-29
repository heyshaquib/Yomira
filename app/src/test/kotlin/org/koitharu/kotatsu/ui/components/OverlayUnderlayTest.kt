package org.koitharu.kotatsu.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayUnderlayTest {

	@Test
	fun `visualState rests flat at zero and scales to iOS depth at one`() {
		val rest = computeUnderlayVisualState(depth = 0f, reduceMotion = false)
		assertEquals(1.0f, rest.scale, 0.0001f)
		assertEquals(0f, rest.cornerDp, 0.0001f)
		assertEquals(0f, rest.scrimAlpha, 0.0001f)

		val full = computeUnderlayVisualState(depth = 1f, reduceMotion = false)
		assertEquals(0.94f, full.scale, 0.0001f)
		assertEquals(18f, full.cornerDp, 0.0001f)
		assertEquals(0.48f, full.scrimAlpha, 0.0001f)

		val quarterBack = computeUnderlayVisualState(depth = 0.75f, reduceMotion = false)
		assertEquals(0.955f, quarterBack.scale, 0.0001f)
		assertEquals(13.5f, quarterBack.cornerDp, 0.0001f)
		assertEquals(0.36f, quarterBack.scrimAlpha, 0.0001f)
	}

	@Test
	fun `visualState keeps scale flat and preserves scrim when reduceMotion enabled`() {
		val reduced = computeUnderlayVisualState(depth = 1f, reduceMotion = true)
		assertEquals(1.0f, reduced.scale, 0.0001f)
		assertEquals(0f, reduced.cornerDp, 0.0001f)
		assertEquals(0.48f, reduced.scrimAlpha, 0.0001f)
	}

	@Test
	fun `controller aggregates max depth and wakes bars on touch`() {
		val controller = OverlayUnderlayController()
		assertFalse(controller.pauseBars)
		assertEquals(0f, controller.depthProgress, 0.0001f)

		controller.update(key = "sheet", depth = 0.8f, transitionActive = true)
		controller.update(key = "menu", depth = 0.2f, transitionActive = false)
		assertEquals(0.8f, controller.depthProgress, 0.0001f)
		assertTrue(controller.isTransitionActive)
		assertTrue(controller.pauseBars)

		controller.onUnderlayTouch()
		assertFalse(controller.pauseBars)

		controller.update(key = "sheet", depth = 1f, transitionActive = false)
		assertEquals(1f, controller.depthProgress, 0.0001f)
		assertFalse(controller.isTransitionActive)
		assertFalse(controller.userTouchedUnderlay)

		controller.remove("sheet")
		controller.remove("menu")
		assertEquals(0f, controller.depthProgress, 0.0001f)
	}

	@Test
	fun `liveDepthProvider keeps entry until removed and clamps depth`() {
		val controller = OverlayUnderlayController()
		var currentDepth = 0.9f
		controller.update(
			key = "settings_sheet",
			depth = 0f,
			transitionActive = false,
			depthProvider = { currentDepth },
		)
		assertEquals(0.9f, controller.liveDepthProgress(), 0.0001f)

		currentDepth = 1.4f
		assertEquals(1.0f, controller.liveDepthProgress(), 0.0001f)

		currentDepth = -0.2f
		assertEquals(0.0f, controller.liveDepthProgress(), 0.0001f)

		controller.remove("settings_sheet")
		assertEquals(0.0f, controller.liveDepthProgress(), 0.0001f)
	}
}

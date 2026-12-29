package org.koitharu.kotatsu.ui.components

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koitharu.kotatsu.ui.motion.MORNYE_MENU_RETURN_AT_FRACTION
import org.koitharu.kotatsu.ui.motion.MORNYE_MENU_RETURN_COMPRESS_MS
import org.koitharu.kotatsu.ui.motion.MORNYE_MENU_RETURN_MIN_SCALE
import org.koitharu.kotatsu.ui.motion.MORNYE_STAR_POP_PEAK
import org.koitharu.kotatsu.ui.motion.MORNYE_STAR_UNSET_DIP
import org.koitharu.kotatsu.ui.motion.computeSeriesHeroPose
import org.koitharu.kotatsu.ui.motion.starBounceTarget

class HeldMenuAndHeroPoseTest {

	@Test
	fun starBounceTargetPeaksOnActivateAndDipsOnClear() {
		assertEquals(MORNYE_STAR_POP_PEAK, starBounceTarget(active = true), 0.0001f)
		assertTrue(starBounceTarget(active = true) > 1.2f)
		assertEquals(MORNYE_STAR_UNSET_DIP, starBounceTarget(active = false), 0.0001f)
		assertTrue(starBounceTarget(active = false) < 1f)
	}

	@Test
	fun seriesHeroPoseStretchAndScrollBlurBehaveAndRespectAccessibility() {
		val rest = computeSeriesHeroPose(
			pullDownPx = 0f,
			firstVisibleIndex = 0,
			firstVisibleOffsetPx = 0,
			artHeightPx = 600f,
			reduceMotion = false,
			reduceDynamicBlur = false,
		)
		assertEquals(1f, rest.scale, 0.0001f)
		assertEquals(0f, rest.scrollBlurAlpha, 0.0001f)

		val pulled = computeSeriesHeroPose(
			pullDownPx = 150f,
			firstVisibleIndex = 0,
			firstVisibleOffsetPx = 0,
			artHeightPx = 600f,
			reduceMotion = false,
			reduceDynamicBlur = false,
		)
		assertTrue(pulled.scale in 1.05f..1.18f)
		assertEquals(0f, pulled.scrollBlurAlpha, 0.0001f)

		val overPulled = computeSeriesHeroPose(
			pullDownPx = 1500f,
			firstVisibleIndex = 0,
			firstVisibleOffsetPx = 0,
			artHeightPx = 600f,
			reduceMotion = false,
			reduceDynamicBlur = false,
		)
		assertEquals(1.18f, overPulled.scale, 0.0001f)

		val midScroll = computeSeriesHeroPose(
			pullDownPx = 0f,
			firstVisibleIndex = 0,
			firstVisibleOffsetPx = 165,
			artHeightPx = 600f,
			reduceMotion = false,
			reduceDynamicBlur = false,
		)
		assertEquals(1f, midScroll.scale, 0.0001f)
		assertTrue(midScroll.scrollBlurAlpha in 0.45f..0.55f)

		val pastHero = computeSeriesHeroPose(
			pullDownPx = 0f,
			firstVisibleIndex = 1,
			firstVisibleOffsetPx = 40,
			artHeightPx = 600f,
			reduceMotion = false,
			reduceDynamicBlur = false,
		)
		assertEquals(1f, pastHero.scrollBlurAlpha, 0.0001f)

		val reducedMotion = computeSeriesHeroPose(
			pullDownPx = 200f,
			firstVisibleIndex = 0,
			firstVisibleOffsetPx = 300,
			artHeightPx = 600f,
			reduceMotion = true,
			reduceDynamicBlur = false,
		)
		assertEquals(1f, reducedMotion.scale, 0.0001f)
		assertEquals(0f, reducedMotion.scrollBlurAlpha, 0.0001f)

		val reducedBlur = computeSeriesHeroPose(
			pullDownPx = 150f,
			firstVisibleIndex = 1,
			firstVisibleOffsetPx = 0,
			artHeightPx = 600f,
			reduceMotion = false,
			reduceDynamicBlur = true,
		)
		assertTrue(reducedBlur.scale > 1f)
		assertEquals(0f, reducedBlur.scrollBlurAlpha, 0.0001f)
	}

	@Test
	fun mornyeDialogPoseStartsAt092AndRespectsReduceMotion() {
		val start = computeMornyeDialogPose(progress = 0f, reduceMotion = false)
		assertEquals(MORNYE_DIALOG_ENTER_INITIAL_SCALE, start.scale, 0.0001f)
		assertEquals(0f, start.contentAlpha, 0.0001f)
		assertEquals(0f, start.scrimAlpha, 0.0001f)

		val mid = computeMornyeDialogPose(progress = 0.5f, reduceMotion = false)
		assertTrue(mid.scale in 0.95f..0.97f)
		assertEquals(0.5f, mid.contentAlpha, 0.0001f)

		val reduced = computeMornyeDialogPose(progress = 0f, reduceMotion = true)
		assertEquals(1f, reduced.scale, 0.0001f)
		assertEquals(0f, reduced.contentAlpha, 0.0001f)
	}

	@Test
	fun iosMenuPlacementClampsInsideSafeBoundsAcrossEdgesAndRtl() {
		val topLeft = computeIosMenuPlacement(
			containerWidth = 1080,
			containerHeight = 2400,
			panelWidth = 700,
			panelHeight = 500,
			margin = 32,
			safeTop = 100,
			safeBottom = 2250,
			anchorBounds = Rect(0f, 120f, 80f, 180f),
			isRtl = false,
		)
		assertTrue(topLeft.hangsDown)
		assertEquals(32, topLeft.panelX)
		assertEquals(0f, topLeft.pivotX, 0.0001f)
		assertEquals(0f, topLeft.pivotY, 0.0001f)

		val bottomRight = computeIosMenuPlacement(
			containerWidth = 1080,
			containerHeight = 2400,
			panelWidth = 700,
			panelHeight = 500,
			margin = 32,
			safeTop = 100,
			safeBottom = 2250,
			anchorBounds = Rect(980f, 2000f, 1080f, 2100f),
			isRtl = false,
		)
		assertFalse(bottomRight.hangsDown)
		assertEquals(1080 - 32 - 700, bottomRight.panelX)
		assertEquals(2250 - 500, bottomRight.panelY)
		assertEquals(1f, bottomRight.pivotX, 0.0001f)
		assertEquals(1f, bottomRight.pivotY, 0.0001f)

		val noAnchorRtl = computeIosMenuPlacement(
			containerWidth = 1080,
			containerHeight = 2400,
			panelWidth = 700,
			panelHeight = 500,
			margin = 32,
			safeTop = 100,
			safeBottom = 2250,
			anchorBounds = null,
			isRtl = true,
		)
		assertEquals(32, noAnchorRtl.panelX)
		assertEquals(0f, noAnchorRtl.pivotX, 0.0001f)
	}

	@Test
	fun heldContextMenuPlacementFlipsAboveOnBottomItemsAndClampsWithinViewport() {
		val nearBottom = computeHeldContextMenuPlacement(
			containerWidth = 1080,
			containerHeight = 2400,
			margin = 32,
			gap = 24,
			pad = 20,
			safeTop = 100,
			safeBottom = 2250,
			itemBounds = Rect(60f, 1950f, 460f, 2200f),
			menuWidth = 700,
			menuHeight = 600,
		)
		assertFalse(nearBottom.menuBelow)
		assertTrue(nearBottom.menuY >= 100)
		assertTrue(nearBottom.menuX >= 32)
		assertEquals(1f, nearBottom.liftScale, 0.0001f)

		val ultraWideRow = computeHeldContextMenuPlacement(
			containerWidth = 1080,
			containerHeight = 2400,
			margin = 32,
			gap = 24,
			pad = 24,
			safeTop = 100,
			safeBottom = 2250,
			itemBounds = Rect(0f, 400f, 1080f, 600f),
			menuWidth = 700,
			menuHeight = 600,
		)
		assertTrue(ultraWideRow.liftScale < 1f)
		assertTrue(ultraWideRow.menuBelow)
		assertTrue(ultraWideRow.menuY + 600 <= 2250)
	}

	@Test
	fun menuReturnConstantsMatchMornyeSpec() {
		assertEquals(0.78f, MORNYE_MENU_RETURN_MIN_SCALE, 0.0001f)
		assertEquals(115, MORNYE_MENU_RETURN_COMPRESS_MS)
		assertEquals(0.5f, MORNYE_MENU_RETURN_AT_FRACTION, 0.0001f)
	}
}

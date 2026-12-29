package org.koitharu.kotatsu.ui.components

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderHudLayoutTest {

	@Test
	fun latchedPopupPoseScalesSmoothlyWithinSurfaceBoundsAndSettlesCleanly() {
		val closed = computeLatchedPopupPose(progress = 0f, placedAbove = true, reduceMotion = false)
		assertEquals(0f, closed.alpha, 0.0001f)
		assertEquals(LATCHED_POPUP_MIN_SCALE, closed.scale, 0.0001f)
		assertTrue(closed.scale in 0.8f..0.92f)
		assertEquals(1f, closed.pivotY, 0.0001f)

		val mid = computeLatchedPopupPose(progress = 0.5f, placedAbove = true, reduceMotion = false)
		assertTrue(mid.alpha in 0.5f..1f)
		assertTrue(mid.scale in closed.scale..1f)

		val open = computeLatchedPopupPose(progress = 1f, placedAbove = true, reduceMotion = false)
		assertEquals(1f, open.alpha, 0.0001f)
		assertEquals(1f, open.scale, 0.0001f)

		val clamped = computeLatchedPopupPose(progress = 1.15f, placedAbove = true, reduceMotion = false)
		assertEquals(1f, clamped.scale, 0.0001f)
		assertEquals(1f, clamped.alpha, 0.0001f)
	}

	@Test
	fun latchedPopupReduceMotionKeepsUnitScaleAndLinearAlpha() {
		val mid = computeLatchedPopupPose(progress = 0.4f, placedAbove = true, reduceMotion = true)
		assertEquals(1f, mid.scale, 0.0001f)
		assertEquals(0.4f, mid.alpha, 0.0001f)
	}

	@Test
	fun latchedPopupPivotAdaptsForPlacementAndRtl() {
		val aboveEndLtr = computeLatchedPopupPose(
			progress = 1f,
			placedAbove = true,
			alignEnd = true,
			isRtl = false,
			reduceMotion = false,
		)
		val belowEndRtl = computeLatchedPopupPose(
			progress = 1f,
			placedAbove = false,
			alignEnd = true,
			isRtl = true,
			reduceMotion = false,
		)
		assertEquals(1f, aboveEndLtr.pivotY, 0.0001f)
		assertEquals(0f, belowEndRtl.pivotY, 0.0001f)
		assertEquals(1f - aboveEndLtr.pivotX, belowEndRtl.pivotX, 0.0001f)
	}

	@Test
	fun resolveLatchedPopupPositionClampsInsideWindowAcrossEdgesAndRtl() {
		val window = IntSize(1080, 2400)
		val popup = IntSize(600, 420)
		val bottomRightAnchor = IntRect(left = 900, top = 2100, right = 1000, bottom = 2200)
		val (ltrOffset, ltrAbove) = resolveLatchedPopupPosition(
			anchorBounds = bottomRightAnchor,
			windowSize = window,
			layoutDirection = LayoutDirection.Ltr,
			popupContentSize = popup,
			alignEnd = true,
			gapPx = 20,
			marginPx = 24,
		)
		assertTrue(ltrAbove)
		assertEquals(IntOffset(1000 - 600, 2100 - 20 - 420), ltrOffset)

		val topAnchor = IntRect(left = 40, top = 40, right = 120, bottom = 120)
		val (belowOffset, placedAbove) = resolveLatchedPopupPosition(
			anchorBounds = topAnchor,
			windowSize = window,
			layoutDirection = LayoutDirection.Ltr,
			popupContentSize = popup,
			alignEnd = false,
			gapPx = 20,
			marginPx = 24,
		)
		assertFalse(placedAbove)
		assertEquals(IntOffset(40, 120 + 20), belowOffset)

		val rtlEndAnchor = IntRect(left = 80, top = 2100, right = 160, bottom = 2200)
		val (rtlOffset, rtlAbove) = resolveLatchedPopupPosition(
			anchorBounds = rtlEndAnchor,
			windowSize = window,
			layoutDirection = LayoutDirection.Rtl,
			popupContentSize = popup,
			alignEnd = true,
			gapPx = 20,
			marginPx = 24,
		)
		assertTrue(rtlAbove)
		assertEquals(IntOffset(80, 2100 - 20 - 420), rtlOffset)
	}

	@Test
	fun thinSliderFractionHandlesLtrRtlAndDegenerateWidths() {
		assertEquals(0f, computeThinSliderFraction(Float.NaN, 500f), 0.0001f)
		assertEquals(0f, computeThinSliderFraction(100f, 0f), 0.0001f)
		assertEquals(0.25f, computeThinSliderFraction(125f, 500f, isRtl = false), 0.0001f)
		assertEquals(0.75f, computeThinSliderFraction(125f, 500f, isRtl = true), 0.0001f)
		assertEquals(1f, computeThinSliderFraction(999f, 500f, isRtl = false), 0.0001f)
		assertEquals(0f, computeThinSliderFraction(-20f, 500f, isRtl = false), 0.0001f)
	}
}

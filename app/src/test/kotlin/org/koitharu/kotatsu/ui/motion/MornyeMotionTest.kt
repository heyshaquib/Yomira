package org.koitharu.kotatsu.ui.motion

import android.os.Build
import androidx.compose.animation.core.SnapSpec
import androidx.compose.animation.core.SpringSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koitharu.kotatsu.ui.components.isGlassSupported
import org.koitharu.kotatsu.ui.utils.IOS_RUBBER_BAND_CONSTANT
import org.koitharu.kotatsu.ui.utils.rubberBandDistance
import kotlin.math.PI
import kotlin.math.abs

class MornyeMotionTest {

	@Test
	fun `springToken matches SwiftUI duration and bounce conversion`() {
		val fast = MornyeMotion.FAST
		val expectedStiffness = (2.0 * PI / 0.25).let { it * it }.toFloat()
		assertEquals(expectedStiffness, fast.baseStiffness, 0.5f)
		assertEquals(1.0f, fast.dampingRatio, 0.0001f)

		val landing = MornyeMotion.LANDING
		assertEquals(0.78f, landing.dampingRatio, 0.0001f)

		val glassPress = MornyeMotion.GLASS_PRESS
		assertEquals(0.75f, glassPress.dampingRatio, 0.0001f)

		val morph = MornyeMotion.GLASS_MORPH
		assertEquals(480, morph.durationMs)
		assertEquals(0.78f, morph.dampingRatio, 0.0001f)
	}

	@Test
	fun `motionPace scales stiffness by pace squared and preserves bounce`() {
		val base = MornyeMotion.SNAPPY
		val spec1x = base.spec<Float>(pace = 1.0f)
		val spec2x = base.spec<Float>(pace = 2.0f)
		val specHalf = base.spec<Float>(pace = 0.5f)

		assertEquals(spec1x.dampingRatio, spec2x.dampingRatio, 0.0001f)
		assertEquals(spec1x.dampingRatio, specHalf.dampingRatio, 0.0001f)
		assertEquals(spec1x.stiffness * 4f, spec2x.stiffness, 1f)
		assertEquals(spec1x.stiffness * 0.25f, specHalf.stiffness, 0.25f)
	}

	@Test
	fun `scaleMillis scales inverse of pace and clamps minimum`() {
		assertEquals(250, MornyeMotion.scaleMillis(250, pace = 1.0f))
		assertEquals(500, MornyeMotion.scaleMillis(250, pace = 0.5f))
		assertEquals(125, MornyeMotion.scaleMillis(250, pace = 2.0f))
		assertEquals(1, MornyeMotion.scaleMillis(1, pace = 100f))
		assertEquals(250, MornyeMotion.scaleMillis(250, pace = -1f))
	}

	@Test
	fun `snapMotionPace picks nearest supported preset`() {
		assertEquals(0.5f, snapMotionPace(0.4f), 0.0001f)
		assertEquals(1.0f, snapMotionPace(1.0f), 0.0001f)
		assertEquals(1.5f, snapMotionPace(1.4f), 0.0001f)
		assertEquals(2.0f, snapMotionPace(2.5f), 0.0001f)
		assertEquals(1.0f, snapMotionPace(Float.NaN), 0.0001f)
		assertEquals("0.5×", formatMotionPaceLabel(0.5f))
		assertEquals("1×", formatMotionPaceLabel(1.0f))
		assertEquals("1.5×", formatMotionPaceLabel(1.5f))
		assertEquals("2×", formatMotionPaceLabel(2.0f))
	}

	@Test
	fun `reduceMotion swaps spring tokens and leaving curves to instant snap`() {
		val animated = MornyeMotion.STANDARD.specOrSnap<Float>(reduceMotion = false, pace = 1.5f)
		val reduced = MornyeMotion.STANDARD.specOrSnap<Float>(reduceMotion = true, pace = 1.5f)
		val leavingReduced = MornyeMotion.fastLeavingSpecOrSnap<Float>(reduceMotion = true, pace = 1.0f)

		assertTrue(animated is SpringSpec)
		assertTrue(reduced is SnapSpec)
		assertTrue(leavingReduced is SnapSpec)
	}

	@Test
	fun `fastLeavingEasing moves fastest-first and settles cleanly`() {
		val t0 = MornyeMotion.FastLeavingEasing.transform(0f)
		val tQuarter = MornyeMotion.FastLeavingEasing.transform(0.25f)
		val tHalf = MornyeMotion.FastLeavingEasing.transform(0.50f)
		val t1 = MornyeMotion.FastLeavingEasing.transform(1f)

		assertEquals(0f, t0, 0.0001f)
		assertTrue("Expected >50% progress by quarter mark, got $tQuarter", tQuarter > 0.50f)
		assertTrue("Expected monotonic progress", tHalf > tQuarter && tHalf < 1f)
		assertEquals(1f, t1, 0.0001f)
	}

	@Test
	fun `earlyTabLabelFadeOut clears by 45 percent collapse progress`() {
		assertEquals(1f, computeEarlyTabLabelFadeOut(0f), 0.0001f)
		assertEquals(0.5f, computeEarlyTabLabelFadeOut(0.225f), 0.01f)
		assertEquals(0f, computeEarlyTabLabelFadeOut(0.45f), 0.0001f)
		assertEquals(0f, computeEarlyTabLabelFadeOut(0.8f), 0.0001f)
		assertEquals(0f, computeEarlyTabLabelFadeOut(Float.NaN), 0.0001f)
	}

	@Test
	fun `rubberBandDistance obeys UIKit limit and preserves sign`() {
		val container = 1000f
		val maxLimit = container / IOS_RUBBER_BAND_CONSTANT
		val pullSmall = rubberBandDistance(100f, container)
		val pullHuge = rubberBandDistance(100_000f, container)
		val pullNeg = rubberBandDistance(-250f, container)

		assertTrue(pullSmall in 80f..100f)
		assertTrue(pullHuge < maxLimit && pullHuge > maxLimit * 0.9f)
		assertTrue(pullNeg < 0f && abs(pullNeg) < 250f)
		assertEquals(0f, rubberBandDistance(0f, container), 0.0001f)
	}

	@Test
	fun `liquidGlass support gates strictly at API 31`() {
		assertFalse(isGlassSupported(Build.VERSION_CODES.R))
		assertTrue(isGlassSupported(Build.VERSION_CODES.S))
		assertTrue(isGlassSupported(Build.VERSION_CODES.TIRAMISU))
	}
}

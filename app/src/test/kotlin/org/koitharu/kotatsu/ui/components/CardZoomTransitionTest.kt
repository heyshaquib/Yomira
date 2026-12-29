package org.koitharu.kotatsu.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import org.koitharu.kotatsu.ui.motion.CardZoomAnchor
import org.koitharu.kotatsu.ui.motion.mangaZoomKey

class CardZoomTransitionTest {

	@org.junit.Test
	fun `zoomPose interpolates cleanly from card bounds at 0 to fullscreen at 1`() {
		val hostSize = Size(1000f, 2000f)
		val card = Rect(left = 100f, top = 400f, right = 400f, bottom = 820f)
		val start = computeCardZoomPose(
			topPresence = 0f,
			hostSize = hostSize,
			cardInHost = card,
			cardCornerPx = 36f,
		)
		org.junit.Assert.assertEquals(0.30f, start.scale, 0.001f)
		org.junit.Assert.assertEquals(-250f, start.translationX, 0.5f)
		org.junit.Assert.assertEquals(400f, start.translationY, 0.5f)
		org.junit.Assert.assertEquals(120f, start.cornerRadiusPx, 1f)
		org.junit.Assert.assertTrue(start.clipActive)

		val end = computeCardZoomPose(
			topPresence = 1f,
			hostSize = hostSize,
			cardInHost = card,
			cardCornerPx = 36f,
		)
		org.junit.Assert.assertEquals(1f, end.scale, 0.0001f)
		org.junit.Assert.assertEquals(0f, end.translationX, 0.0001f)
		org.junit.Assert.assertEquals(0f, end.translationY, 0.0001f)
		org.junit.Assert.assertEquals(0f, end.cornerRadiusPx, 0.0001f)
		org.junit.Assert.assertEquals(0.24f, end.scrimAlpha, 0.0001f)
		org.junit.Assert.assertFalse(end.clipActive)
	}

	@org.junit.Test
	fun `closing zoomPose drops content alpha to zero by gone threshold`() {
		val hostSize = Size(1000f, 2000f)
		val card = Rect(left = 100f, top = 400f, right = 400f, bottom = 820f)
		val atTenPercent = computeCardZoomPose(
			topPresence = 0.10f,
			hostSize = hostSize,
			cardInHost = card,
			cardCornerPx = 24f,
			isClosing = true,
		)
		val belowTenPercent = computeCardZoomPose(
			topPresence = 0.05f,
			hostSize = hostSize,
			cardInHost = card,
			cardCornerPx = 24f,
			isClosing = true,
		)
		org.junit.Assert.assertEquals(0f, atTenPercent.contentAlpha, 0.0001f)
		org.junit.Assert.assertEquals(0f, belowTenPercent.contentAlpha, 0.0001f)
	}

	@org.junit.Test
	fun `predictive back preview caps at 40 percent and mirrors rtl offset`() {
		org.junit.Assert.assertEquals(0f, computeCardZoomPredictivePreview(0f), 0.0001f)
		org.junit.Assert.assertEquals(0.20f, computeCardZoomPredictivePreview(0.5f), 0.0001f)
		org.junit.Assert.assertEquals(0.40f, computeCardZoomPredictivePreview(1.0f), 0.0001f)
		org.junit.Assert.assertEquals(0.40f, computeCardZoomPredictivePreview(2.0f), 0.0001f)

		val hostSize = Size(1000f, 2000f)
		val card = Rect(left = 100f, top = 400f, right = 400f, bottom = 820f)
		val ltrPreview = computeCardZoomPose(
			topPresence = 1f,
			hostSize = hostSize,
			cardInHost = card,
			cardCornerPx = 24f,
			swipePreview = 0.40f,
			rtlSign = 1f,
		)
		val rtlPreview = computeCardZoomPose(
			topPresence = 1f,
			hostSize = hostSize,
			cardInHost = card,
			cardCornerPx = 24f,
			swipePreview = 0.40f,
			rtlSign = -1f,
		)
		org.junit.Assert.assertTrue(ltrPreview.translationX > 0f)
		org.junit.Assert.assertEquals(-ltrPreview.translationX, rtlPreview.translationX, 0.01f)
		org.junit.Assert.assertEquals(0.86f, ltrPreview.scale, 0.001f)
	}

	@org.junit.Test
	fun `resolveCardZoomCornerPx handles circle avatars and offscreen card fallback`() {
		val density = Density(2f)
		val circleAnchor = CardZoomAnchor(
			browseId = mangaZoomKey(42L),
			boundsInWindow = Rect(0f, 0f, 120f, 120f),
			cornerRadiusDp = 14f,
			isCircle = true,
		)
		org.junit.Assert.assertEquals(60f, resolveCardZoomCornerPx(circleAnchor, density), 0.01f)

		val offscreen = computeCardZoomPose(
			topPresence = 0f,
			hostSize = Size(1000f, 2000f),
			cardInHost = Rect(2000f, 0f, 2300f, 400f),
			cardCornerPx = 20f,
		)
		org.junit.Assert.assertEquals(0.86f, offscreen.scale, 0.001f)
	}
}

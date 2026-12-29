/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.graphics

import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer

/** Subtle additive floor so bright chrome stays legible over pure black backdrops. */
private const val VIBRANT_CHROME_FLOOR = 0.12f

/**
 * Adds content onto the backdrop via [BlendMode.Plus] so artwork tint bleeds through icons and text.
 */
fun Modifier.additiveChrome(enabled: Boolean): Modifier =
	if (!enabled) {
		this
	} else {
		drawWithCache {
			val layer = obtainGraphicsLayer().apply { blendMode = BlendMode.Plus }
			onDrawWithContent {
				layer.record { this@onDrawWithContent.drawContent() }
				drawLayer(layer)
			}
		}
	}

/**
 * Colour-dodges vibrant chrome over the underlying backdrop, falling back to [additiveChrome] if unsupported.
 */
fun Modifier.vibrantChrome(enabled: Boolean): Modifier =
	if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
		additiveChrome(enabled)
	} else {
		drawWithCache {
			val floor = obtainGraphicsLayer().apply {
				blendMode = BlendMode.Plus
				alpha = VIBRANT_CHROME_FLOOR
			}
			val layer = obtainGraphicsLayer().apply { blendMode = BlendMode.ColorDodge }
			onDrawWithContent {
				floor.record { this@onDrawWithContent.drawContent() }
				layer.record { this@onDrawWithContent.drawContent() }
				drawLayer(floor)
				drawLayer(layer)
			}
		}
	}

val VibrantChromeInk = Color.White.copy(alpha = 0.30f)

/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val SHIMMER_PERIOD_MS = 1400
private val BlockShape = RoundedCornerShape(6.dp)
private val LineShape = RoundedCornerShape(4.dp)

private val TitleWidths = listOf(0.68f, 0.46f, 0.58f, 0.74f, 0.52f)
private val SubtitleWidths = listOf(0.34f, 0.44f, 0.27f, 0.38f, 0.31f)

@Composable
fun ShimmerBox(modifier: Modifier = Modifier, shape: Shape = BlockShape) {
	val base = MaterialTheme.colorScheme.surfaceVariant
	val highlight = MaterialTheme.colorScheme.onSurfaceVariant
		.copy(alpha = 0.16f)
		.compositeOver(base)
	val sweep = rememberInfiniteTransition(label = "skeleton").animateFloat(
		initialValue = 0f,
		targetValue = 1f,
		animationSpec = infiniteRepeatable(tween(SHIMMER_PERIOD_MS, easing = LinearEasing)),
		label = "sweep",
	)
	Box(
		modifier
			.clip(shape)
			.drawWithCache {
				val band = size.width * 0.5f
				val startX = -band + sweep.value * (size.width + band * 2)
				val brush = Brush.horizontalGradient(
					colors = listOf(base, highlight, base),
					startX = startX,
					endX = startX + band,
				)
				onDrawBehind { drawRect(brush) }
			},
	)
}

@Composable
private fun SkeletonLine(fraction: Float, height: Dp, modifier: Modifier = Modifier) {
	ShimmerBox(
		modifier = modifier.fillMaxWidth(fraction).height(height),
		shape = LineShape,
	)
}

@Composable
fun SectionHeaderSkeleton(index: Int = 0) {
	Column(Modifier.padding(horizontal = PAGE_GUTTER, vertical = 10.dp)) {
		SkeletonLine(fraction = TitleWidths[index % TitleWidths.size] * 0.7f, height = 18.dp)
	}
}

@Composable
fun SeriesRowSkeleton(index: Int = 0, modifier: Modifier = Modifier) {
	Row(
		modifier = modifier
			.fillMaxWidth()
			.padding(horizontal = PAGE_GUTTER, vertical = 8.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		ShimmerBox(Modifier.size(width = 52.dp, height = 74.dp), RoundedCornerShape(8.dp))
		Spacer(Modifier.width(14.dp))
		Column(Modifier.weight(1f)) {
			SkeletonLine(fraction = TitleWidths[index % TitleWidths.size], height = 14.dp)
			Spacer(Modifier.height(7.dp))
			SkeletonLine(fraction = SubtitleWidths[index % SubtitleWidths.size], height = 11.dp)
		}
	}
}

fun LazyListScope.seriesListSkeleton(
	count: Int = 8,
	keyPrefix: String = "skeleton:series",
	alpha: Float = 1f,
) {
	items(count, key = { "$keyPrefix:$it" }) { index ->
		Box(Modifier.graphicsLayer { this.alpha = alpha }) {
			SeriesRowSkeleton(index = index)
		}
	}
}

@Composable
fun ShelfSkeleton(index: Int = 0, cardWidth: Dp = SHELF_CARD_WIDTH, cardCorner: Dp = 12.dp) {
	Column(Modifier.padding(bottom = 26.dp)) {
		SectionHeaderSkeleton(index = index)
		LazyRow(
			contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
			horizontalArrangement = Arrangement.spacedBy(14.dp),
			userScrollEnabled = false,
		) {
			items(3) { card ->
				Column(Modifier.width(cardWidth)) {
					ShimmerBox(
						modifier = Modifier.width(cardWidth).aspectRatio(0.70f),
						shape = RoundedCornerShape(cardCorner),
					)
					Spacer(Modifier.height(10.dp))
					SkeletonLine(fraction = TitleWidths[card % TitleWidths.size], height = 13.dp)
					Spacer(Modifier.height(6.dp))
					SkeletonLine(fraction = SubtitleWidths[card % SubtitleWidths.size], height = 11.dp)
				}
			}
		}
	}
}

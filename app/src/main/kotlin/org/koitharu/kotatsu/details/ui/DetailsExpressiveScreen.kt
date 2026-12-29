@file:Suppress("DEPRECATION")

package org.koitharu.kotatsu.details.ui

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.launch
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.prefs.DetailsUiMode
import org.koitharu.kotatsu.core.ui.widgets.ChipsView
import org.koitharu.kotatsu.core.util.ext.mangaSourceExtra
import org.koitharu.kotatsu.details.data.MangaDetails
import org.koitharu.kotatsu.details.ui.model.HistoryInfo
import org.koitharu.kotatsu.list.ui.model.MangaListModel
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaTag
import org.koitharu.kotatsu.scrobbling.common.domain.model.ScrobblingInfo
import org.koitharu.kotatsu.ui.components.rememberReduceDynamicBlur
import org.koitharu.kotatsu.ui.motion.MornyeMotion
import org.koitharu.kotatsu.ui.motion.SERIES_HERO_SCROLL_BLUR_DP
import org.koitharu.kotatsu.ui.motion.computeSeriesHeroPose
import org.koitharu.kotatsu.ui.motion.mornyeLoadedReveal
import org.koitharu.kotatsu.ui.motion.rememberMornyeLoadedAlphaState
import org.koitharu.kotatsu.ui.motion.rememberMotionPace
import org.koitharu.kotatsu.ui.motion.rememberReduceMotion

/**
 * Navigation/action hooks for the expressive details screen. The activity owns the router
 * and supplies these so the Compose layer stays free of Android navigation plumbing.
 */
class DetailsExpressiveActions(
	val onCoverClick: (Manga) -> Unit,
	val onTitleClick: (String) -> Unit,
	val onSourceClick: (Manga) -> Unit,
	val onLocalClick: (Manga) -> Unit,
	val onFavoriteClick: (Manga) -> Unit,
	val onQuickFavoriteClick: () -> Unit,
	val onAuthorClick: (String) -> Unit,
	val onTagClick: (MangaTag) -> Unit,
	val onScrobblingMore: () -> Unit,
	val onScrobblingCardClick: (Int) -> Unit,
	val onRelatedMore: (Manga) -> Unit,
	val onRelatedClick: (Manga) -> Unit,
	val onReadClick: () -> Unit,
	val onIncognitoClick: () -> Unit,
	val onForgetHistoryClick: () -> Unit,
	/** Null when the chapters are always on screen (two-pane layout), which hides the chapters pill. */
	val onChaptersClick: (() -> Unit)?,
	/** Where the chapters popup's top edge opens, on screen (px): the progress card's top, or just below the cover when centred. */
	val onChaptersSheetAnchorMoved: (Float) -> Unit,
)

@Composable
fun DetailsExpressiveScreen(
	details: MangaDetails?,
	tags: List<ChipsView.ChipModel>,
	historyInfo: HistoryInfo,
	isLoading: Boolean,
	favouriteCount: Int,
	favouriteLabel: String?,
	scrobblings: List<ScrobblingInfo>,
	related: List<MangaListModel>,
	localSize: Long,
	sourceTitle: String?,
	imageLoader: ImageLoader,
	coverUrl: String?,
	coverRefreshes: Int,
	backdropUrl: String?,
	isBackdropEnabled: Boolean,
	backdropBlurAmount: Int,
	showBackdrop: Boolean = true,
	style: DetailsUiMode,
	topInset: Dp,
	bottomContentPadding: Dp,
	onScroll: (Int) -> Unit,
	actions: DetailsExpressiveActions,
) {
	val manga = details?.toManga()

	val scheme = MaterialTheme.colorScheme
	val accentColor = scheme.primary
	val scrollState = rememberScrollState()
	val reduceMotion = rememberReduceMotion()
	val reduceBlur = rememberReduceDynamicBlur()
	val pace = rememberMotionPace()
	val scope = rememberCoroutineScope()
	val pullDown = remember { Animatable(0f) }
	val density = LocalDensity.current
	val maxPullPx = with(density) { 260.dp.toPx() }
	val heroStretchConnection = remember(scrollState, pullDown, maxPullPx, pace, reduceMotion) {
		object : NestedScrollConnection {
			override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
				if (reduceMotion || source != NestedScrollSource.UserInput) return Offset.Zero
				if (available.y < 0f && pullDown.value > 0f) {
					val consumed = available.y.coerceAtLeast(-pullDown.value)
					scope.launch { pullDown.snapTo((pullDown.value + consumed).coerceAtLeast(0f)) }
					return Offset(0f, consumed)
				}
				return Offset.Zero
			}

			override fun onPostScroll(
				consumed: Offset,
				available: Offset,
				source: NestedScrollSource,
			): Offset {
				if (reduceMotion || source != NestedScrollSource.UserInput) return Offset.Zero
				if (available.y > 0f && scrollState.value == 0) {
					val next = (pullDown.value + available.y * 0.55f).coerceIn(0f, maxPullPx)
					scope.launch { pullDown.snapTo(next) }
				}
				return Offset.Zero
			}

			override suspend fun onPreFling(available: Velocity): Velocity {
				if (pullDown.value > 0f) {
					pullDown.animateTo(0f, MornyeMotion.snappySpring(pace))
				}
				return Velocity.Zero
			}
		}
	}
	LaunchedEffect(scrollState.isScrollInProgress, reduceMotion) {
		if (!scrollState.isScrollInProgress && pullDown.value > 0f) {
			if (reduceMotion) pullDown.snapTo(0f)
			else pullDown.animateTo(0f, MornyeMotion.snappySpring(pace))
		}
	}

	LaunchedEffect(scrollState) {
		snapshotFlow { scrollState.value }.collect(onScroll)
	}

	val loadedAlpha = rememberMornyeLoadedAlphaState(
		isLoading = isLoading && manga == null,
		resetKey = manga?.id,
		reduceMotion = reduceMotion,
		pace = pace,
	)

	BoxWithConstraints(
		modifier = Modifier
			.fillMaxSize()
			.nestedScroll(heroStretchConnection)
			.then(if (showBackdrop) Modifier.background(scheme.surface) else Modifier),
	) {
		val centered = style != DetailsUiMode.COMPACT || maxWidth < 320.dp
		if (showBackdrop && isBackdropEnabled && backdropUrl != null) {
			ExpressiveBackdrop(
				url = backdropUrl,
				coverRefreshes = coverRefreshes,
				manga = manga,
				imageLoader = imageLoader,
				surface = scheme.surface,
				blurAmount = backdropBlurAmount,
				pullDownPx = { pullDown.value },
				scrollOffsetPx = { scrollState.value },
				reduceMotion = reduceMotion,
				reduceDynamicBlur = reduceBlur,
			)
		}

		Column(
			modifier = Modifier
				.fillMaxSize()
				.verticalScroll(scrollState)
				.then(if (manga != null) Modifier.mornyeLoadedReveal(loadedAlpha) else Modifier)
				.padding(bottom = bottomContentPadding + DETAIL_DOCK_RESERVE),
			horizontalAlignment = Alignment.CenterHorizontally,
		) {
			// Push the hero clear of the translucent top bar / back button.
		Spacer(Modifier.height(topInset + if (centered) 84.dp else 72.dp))

		if (manga == null) {
			LoadingHero()
		} else {
			val favLabel = favouriteLabel ?: stringResource(R.string.add_to_favourites)
			val isFavourite = favouriteCount > 0
			HeroSection(
				centered = centered,
				manga = manga,
				details = details,
				sourceTitle = sourceTitle,
				accent = accentColor,
				imageLoader = imageLoader,
				coverUrl = coverUrl,
				coverRefreshes = coverRefreshes,
				favouriteLabel = favLabel,
				isFavourite = isFavourite,
				onFavouriteClick = { actions.onFavoriteClick(manga) },
				actions = actions,
			)

			if (centered) {
				Spacer(Modifier.height(20.dp))
				FavouriteButton(
					label = favLabel,
					isFavourite = isFavourite,
					accent = accentColor,
					onClick = { actions.onFavoriteClick(manga) },
					onQuickClick = actions.onQuickFavoriteClick,
				)
			}

			Spacer(Modifier.height(8.dp))
			ProgressCard(
				historyInfo = historyInfo,
				isLoading = isLoading,
				accent = accentColor,
				modifier = if (centered) {
					Modifier
				} else {
					Modifier.onGloballyPositioned { actions.onChaptersSheetAnchorMoved(it.positionOnScreen().y) }
				},
			)

			DescriptionCard(
				description = details.description,
				manga = manga,
				details = details,
				accent = accentColor,
			)

			TagsSection(tags = tags, accent = accentColor, onTagClick = actions.onTagClick)

			if (scrobblings.isNotEmpty()) {
				ScrobblingSection(
					items = scrobblings,
					imageLoader = imageLoader,
					accent = accentColor,
					onMore = actions.onScrobblingMore,
					onCardClick = actions.onScrobblingCardClick,
				)
			}

			if (related.isNotEmpty()) {
				RelatedSection(
					items = related,
					accent = accentColor,
					imageLoader = imageLoader,
					onMore = { actions.onRelatedMore(manga) },
					onItemClick = actions.onRelatedClick,
				)
			}

			if (localSize > 0L) {
				LocalSizeRow(size = localSize, manga = manga, onClick = actions.onLocalClick)
			}

				Spacer(Modifier.height(28.dp))
			}
		}

			// Floating action dock: a "N chapters" pill stacked above the read FAB. Both pin to the
			// bottom-end and stay clear of the navigation bar; the modal chapters sheet draws its own
			// scrim over them, so they read as "behind" the sheet without any extra hide/show logic.
			ActionDock(
				historyInfo = historyInfo,
				isLoading = isLoading,
				accent = accentColor,
				actions = actions,
				modifier = Modifier
					.align(Alignment.BottomEnd)
					.padding(end = SCREEN_PADDING, bottom = bottomContentPadding + 16.dp)
					.dockGlow(scheme.surface),
			)

	}
}

/**
 * Soft radial halo behind the action dock so the pill and FAB keep contrast over scrolling content.
 * Drawn from the dock's own bounds and deliberately spills past them — a round falloff has no
 * visible edge, unlike a rectangular scrim.
 */
internal fun Modifier.dockGlow(surface: Color) = drawBehind {
	val rx = size.width * 0.62f
	val ry = size.height * 0.60f
	val brush = Brush.radialGradient(
		0f to surface.copy(alpha = 0.92f),
		0.40f to surface.copy(alpha = 0.74f),
		0.72f to surface.copy(alpha = 0.32f),
		1f to Color.Transparent,
		center = center,
		radius = rx,
	)
	// Squash the circle into an ellipse so the halo hugs the (wide, short) dock instead of ballooning.
	scale(scaleX = 1f, scaleY = ry / rx, pivot = center) {
		drawCircle(brush = brush, radius = rx, center = center)
	}
}

@Composable
internal fun ExpressiveBackdrop(
	url: String,
	/** Changes when a pull-to-refresh saved a new copy of the cover, so it is loaded again. */
	coverRefreshes: Int,
	manga: Manga?,
	imageLoader: ImageLoader,
	surface: Color,
	blurAmount: Int,
	pullDownPx: () -> Float = { 0f },
	scrollOffsetPx: () -> Int = { 0 },
	reduceMotion: Boolean = false,
	reduceDynamicBlur: Boolean = false,
) {
	val ctx = LocalContext.current
	val artHeight = 480.dp
	val artHeightPx = with(LocalDensity.current) { artHeight.toPx() }
	val blurDp = when (blurAmount) {
		0 -> 0.dp
		1 -> 20.dp
		else -> 40.dp
	}
	val isBlurred = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurDp > 0.dp && !reduceDynamicBlur
	val request = remember(url, manga?.source, coverRefreshes) {
		ImageRequest.Builder(ctx)
			.data(url)
			.crossfade(true)
			.mangaSourceExtra(manga?.source)
			.build()
	}
	val scrimBrush = remember(surface) {
		Brush.verticalGradient(
			0f to surface.copy(alpha = 0.30f),
			0.4f to surface.copy(alpha = 0.55f),
			0.78f to surface.copy(alpha = 0.94f),
			1f to surface,
		)
	}
	Box(
		modifier = Modifier
			.fillMaxWidth()
			.height(artHeight)
			.clipToBounds()
			.graphicsLayer {
				val pose = computeSeriesHeroPose(
					pullDownPx = pullDownPx(),
					firstVisibleIndex = 0,
					firstVisibleOffsetPx = scrollOffsetPx(),
					artHeightPx = artHeightPx,
					reduceMotion = reduceMotion,
					reduceDynamicBlur = reduceDynamicBlur,
				)
				transformOrigin = TransformOrigin(0.5f, 0f)
				scaleX = pose.scale
				scaleY = pose.scale
			},
	) {
		val blurMod = if (isBlurred) {
			Modifier.blur(blurDp, BlurredEdgeTreatment.Rectangle)
		} else {
			Modifier
		}
		AsyncImage(
			model = request,
			imageLoader = imageLoader,
			contentDescription = null,
			contentScale = ContentScale.Crop,
			modifier = Modifier
				.fillMaxSize()
				.then(blurMod),
		)
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !reduceMotion && !reduceDynamicBlur) {
			val scrollBlurDp = maxOf(blurDp, SERIES_HERO_SCROLL_BLUR_DP.dp)
			AsyncImage(
				model = request,
				imageLoader = imageLoader,
				contentDescription = null,
				contentScale = ContentScale.Crop,
				modifier = Modifier
					.fillMaxSize()
					.blur(scrollBlurDp, BlurredEdgeTreatment.Rectangle)
					.graphicsLayer {
						alpha = computeSeriesHeroPose(
							pullDownPx = pullDownPx(),
							firstVisibleIndex = 0,
							firstVisibleOffsetPx = scrollOffsetPx(),
							artHeightPx = artHeightPx,
							reduceMotion = false,
							reduceDynamicBlur = false,
						).scrollBlurAlpha
					},
			)
		}
		Box(
			modifier = Modifier
				.fillMaxSize()
				.background(scrimBrush),
		)
	}
}

package org.koitharu.kotatsu.main.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.savedstate.compose.LocalSavedStateRegistryOwner
import coil3.ImageLoader
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.EntryPointAccessors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.koitharu.kotatsu.BuildConfig
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.backup.local.ui.periodical.PeriodicalBackupRoute
import org.koitharu.kotatsu.core.model.getTitle
import org.koitharu.kotatsu.core.model.isLocal
import org.koitharu.kotatsu.core.model.parcelable.ParcelableManga
import org.koitharu.kotatsu.core.nav.AppRouter
import org.koitharu.kotatsu.core.nav.ReaderIntent
import org.koitharu.kotatsu.core.nav.router
import org.koitharu.kotatsu.core.prefs.AccentColor
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.prefs.DetailsUiMode
import org.koitharu.kotatsu.scrobbling.bulk.BulkTrackRoute
import org.koitharu.kotatsu.settings.AppearanceSettingsRoute
import org.koitharu.kotatsu.settings.BackupSettingsRoute
import org.koitharu.kotatsu.settings.DownloadsSettingsRoute
import org.koitharu.kotatsu.settings.ProxySettingsRoute
import org.koitharu.kotatsu.settings.ReaderSettingsRoute
import org.koitharu.kotatsu.settings.ServicesSettingsRoute
import org.koitharu.kotatsu.settings.StorageNetworkSettingsRoute
import org.koitharu.kotatsu.settings.SuggestionsRoute
import org.koitharu.kotatsu.settings.about.AboutSettingsRoute
import org.koitharu.kotatsu.settings.about.LicensesScreen
import org.koitharu.kotatsu.settings.appearance.DetailsAppearanceRoute
import org.koitharu.kotatsu.settings.compose.CategoryPalette
import org.koitharu.kotatsu.settings.compose.LocalAppSettings
import org.koitharu.kotatsu.settings.compose.LocalSettingsContentPadding
import org.koitharu.kotatsu.settings.compose.LocalSettingsSheetNavigator
import org.koitharu.kotatsu.settings.compose.LocalSettingsViewModelStoreOwner
import org.koitharu.kotatsu.settings.compose.NavigationSettingsItem
import org.koitharu.kotatsu.settings.compose.SettingsGroup
import org.koitharu.kotatsu.settings.compose.SettingsSearchHighlight
import org.koitharu.kotatsu.settings.compose.SettingsSheetEntryPoint
import org.koitharu.kotatsu.settings.compose.SettingsSheetNavigator
import org.koitharu.kotatsu.settings.compose.rememberBooleanPref
import org.koitharu.kotatsu.settings.compose.rememberDetailsBackdropBlurPref
import org.koitharu.kotatsu.settings.developer.DeveloperToolsRoute
import org.koitharu.kotatsu.settings.nav.NavConfigRoute
import org.koitharu.kotatsu.settings.reader.ReaderBarRoute
import org.koitharu.kotatsu.settings.search.SettingsSearchHelper
import org.koitharu.kotatsu.settings.search.filterSettingsItems
import org.koitharu.kotatsu.settings.sources.ExtensionsSettingsRoute
import org.koitharu.kotatsu.settings.sources.SourceSettingsRoute
import org.koitharu.kotatsu.settings.sources.catalog.CatalogExtensionInstaller
import org.koitharu.kotatsu.settings.sources.catalog.SourcesCatalogScreen
import org.koitharu.kotatsu.settings.sources.catalog.SourcesCatalogViewModel
import org.koitharu.kotatsu.settings.sources.catalog.stores.ExtensionStoresRoute
import org.koitharu.kotatsu.settings.sources.migration.BrokenSourcesMigrationFragment
import org.koitharu.kotatsu.settings.sources.migration.BrokenSourcesMigrationRoute
import org.koitharu.kotatsu.settings.sources.migration.SourceMangaListFragment
import org.koitharu.kotatsu.settings.sources.migration.SourceMangaListRoute
import org.koitharu.kotatsu.settings.storage.directories.MangaDirectoriesRoute
import org.koitharu.kotatsu.settings.tracker.TrackerSettingsRoute
import org.koitharu.kotatsu.settings.userdata.storage.DataCleanupRoute
import org.koitharu.kotatsu.sync.ui.SyncSettingsRoute
import org.koitharu.kotatsu.ui.components.ContinuousCornerShape
import org.koitharu.kotatsu.ui.components.CupertinoSlideNavHost
import org.koitharu.kotatsu.ui.components.CupertinoTransitionKind
import org.koitharu.kotatsu.ui.components.FrostedTopBar
import org.koitharu.kotatsu.ui.components.HeldContextMenu
import org.koitharu.kotatsu.ui.components.HeldItem
import org.koitharu.kotatsu.ui.components.IosMenuRow
import org.koitharu.kotatsu.ui.components.IosMenuSeparator
import org.koitharu.kotatsu.ui.components.LocalAppBackdrop
import org.koitharu.kotatsu.ui.components.LocalHazeState
import org.koitharu.kotatsu.ui.components.LocalLiquidGlassEnabled
import org.koitharu.kotatsu.ui.components.LocalOverlayUnderlayController
import org.koitharu.kotatsu.ui.components.LongPressOrigin
import org.koitharu.kotatsu.ui.components.MornyeDialogOverlay
import org.koitharu.kotatsu.ui.components.OverlayUnderlayContainer
import org.koitharu.kotatsu.ui.components.OverlayUnderlayController
import org.koitharu.kotatsu.ui.components.SearchField
import org.koitharu.kotatsu.ui.components.SettingsSheetHost
import org.koitharu.kotatsu.ui.components.applyUnderlayToView
import org.koitharu.kotatsu.ui.components.iosMenuColors
import org.koitharu.kotatsu.ui.components.backdrop.backdrops.layerBackdrop
import org.koitharu.kotatsu.ui.components.backdrop.backdrops.rememberLayerBackdrop
import org.koitharu.kotatsu.ui.components.computeUnderlayVisualState
import org.koitharu.kotatsu.ui.components.isGlassSupported
import org.koitharu.kotatsu.ui.components.partitionSettingsStack
import org.koitharu.kotatsu.ui.components.rememberReduceDynamicBlur
import org.koitharu.kotatsu.ui.components.settingsCanvasColor
import org.koitharu.kotatsu.ui.components.stableStatusBarInsets
import org.koitharu.kotatsu.ui.components.topBarContentPadding
import org.koitharu.kotatsu.ui.motion.CardZoomOrigin
import org.koitharu.kotatsu.ui.motion.mangaZoomKey
import org.koitharu.kotatsu.ui.motion.mornyeLoadedReveal
import org.koitharu.kotatsu.ui.motion.rememberMornyeLoadedAlphaState
import org.koitharu.kotatsu.ui.motion.rememberReduceMotion
import org.koitharu.kotatsu.ui.navigation.DetailStackEntry
import org.koitharu.kotatsu.ui.navigation.RouteViewModelStoreEntry
import org.koitharu.kotatsu.ui.navigation.RouteViewModelStoreRegistry
import org.koitharu.kotatsu.ui.navigation.SettingsSearchTarget
import org.koitharu.kotatsu.ui.navigation.YomiraDestination
import org.koitharu.kotatsu.ui.navigation.YomiraNavigator
import org.koitharu.kotatsu.ui.navigation.YomiraRoute
import org.koitharu.kotatsu.ui.navigation.YomiraSettingsCategory
import org.koitharu.kotatsu.ui.navigation.buildYomiraDestinations
import org.koitharu.kotatsu.ui.navigation.resolveSettingsSearchTarget
import org.koitharu.kotatsu.search.domain.SearchKind
import org.koitharu.kotatsu.search.ui.multi.SearchResultsActions
import org.koitharu.kotatsu.search.ui.multi.SearchResultsListModel
import org.koitharu.kotatsu.search.ui.multi.SearchResultsScreen
import org.koitharu.kotatsu.search.ui.multi.SearchViewModel
import org.koitharu.kotatsu.download.ui.list.DownloadActions
import org.koitharu.kotatsu.download.ui.list.DownloadItemModel
import org.koitharu.kotatsu.download.ui.list.DownloadsScreen
import org.koitharu.kotatsu.download.ui.list.DownloadsViewModel
import org.koitharu.kotatsu.details.ui.DetailsExpressiveActions
import org.koitharu.kotatsu.details.ui.DetailsExpressiveScreen
import org.koitharu.kotatsu.details.ui.DetailsViewModel
import org.koitharu.kotatsu.details.ui.model.ChapterListItem
import org.koitharu.kotatsu.details.ui.pager.ChaptersPagesViewModel.ChapterOpenMode
import org.koitharu.kotatsu.details.ui.pager.ChaptersTabContent
import org.koitharu.kotatsu.core.util.ShareHelper
import org.koitharu.kotatsu.core.util.ext.findActivity
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaSource as ParsersMangaSource
import org.koitharu.kotatsu.parsers.util.nullIfEmpty
import org.koitharu.kotatsu.core.model.MangaSource
import java.util.concurrent.atomic.AtomicLong

@Stable
class MainOverlayController(activity: ComponentActivity) {

	private val detailSeq = AtomicLong(1L)
	val detailStack = mutableStateListOf<DetailStackEntry>()
	val routeStores = RouteViewModelStoreRegistry(activity)
	val underlayController = OverlayUnderlayController()

	val navigator = YomiraNavigator(
		detailDepth = { detailStack.size },
		popDetail = {
			if (detailStack.isNotEmpty()) {
				detailStack.removeAt(detailStack.lastIndex)
				true
			} else {
				false
			}
		},
		clearDetails = { detailStack.clear() },
	)

	var isTransitionActive by mutableStateOf(false)
	var isBlockingExternalOverlayOpen by mutableStateOf(false)

	private val _hasActiveOverlay = MutableStateFlow(false)
	val hasActiveOverlay: StateFlow<Boolean> = _hasActiveOverlay.asStateFlow()

	val hasActiveDetails: Boolean
		get() = detailStack.isNotEmpty() && navigator.visibleEntry() == null

	fun syncActiveOverlayFlag() {
		val active = navigator.entries.isNotEmpty() ||
			detailStack.isNotEmpty() ||
			isTransitionActive ||
			isBlockingExternalOverlayOpen
		if (_hasActiveOverlay.value != active) {
			_hasActiveOverlay.value = active
		}
	}

	fun openDetails(manga: Manga) {
		val zoomId = mangaZoomKey(manga.id)
		val anchor = CardZoomOrigin.consumeTap(zoomId)
		val key = "detail:${manga.id}:${detailSeq.getAndIncrement()}"
		detailStack += DetailStackEntry(
			key = key,
			mangaId = manga.id,
			manga = manga,
			zoomId = zoomId,
			initialAnchor = anchor,
		)
		syncActiveOverlayFlag()
	}

	fun openDetails(mangaId: Long) {
		val zoomId = mangaZoomKey(mangaId)
		val anchor = CardZoomOrigin.consumeTap(zoomId)
		val key = "detail:$mangaId:${detailSeq.getAndIncrement()}"
		detailStack += DetailStackEntry(
			key = key,
			mangaId = mangaId,
			manga = null,
			zoomId = zoomId,
			initialAnchor = anchor,
		)
		syncActiveOverlayFlag()
	}

	fun openChapters(mangaId: Long? = null, defaultTab: Int = 0) {
		val resolvedId = mangaId ?: detailStack.lastOrNull()?.mangaId ?: return
		navigator.push(YomiraRoute.Chapters(resolvedId, defaultTab))
		syncActiveOverlayFlag()
	}

	fun openDownloads() {
		navigator.push(YomiraRoute.Downloads)
		syncActiveOverlayFlag()
	}

	fun openSourcesCatalog(autoMigrate: Boolean = false) {
		navigator.push(YomiraRoute.SourcesCatalog(autoMigrate))
		syncActiveOverlayFlag()
	}

	fun openSearch(query: String, kind: SearchKind) {
		navigator.push(YomiraRoute.Search(query, kind))
		syncActiveOverlayFlag()
	}

	fun openSettings(initialCategory: YomiraSettingsCategory? = null) {
		if (initialCategory == null) {
			openSettingsRoutes(YomiraRoute.Settings)
		} else {
			openSettingsRoutes(YomiraRoute.Settings, YomiraRoute.SettingsSection(initialCategory))
		}
	}

	fun openSettingsRoutes(vararg routes: YomiraRoute) {
		if (routes.isEmpty()) return
		if (navigator.visibleRoute() == routes.last()) return
		val hasSettingsRoot = YomiraRoute.Settings in navigator
		if (hasSettingsRoot) {
			routes.filter { it != YomiraRoute.Settings }.forEach { navigator.push(it) }
		} else {
			navigator.pushAll(*routes)
		}
		syncActiveOverlayFlag()
	}

	fun openSourceSettings(source: ParsersMangaSource, sourceTitle: String) {
		openSettingsRoutes(
			YomiraRoute.Settings,
			YomiraRoute.SettingsSourceConfig(sourceName = source.name, sourceTitle = sourceTitle),
		)
	}

	fun defaultArgsForRoute(route: YomiraRoute): Bundle = when (route) {
		is YomiraRoute.Search -> Bundle().apply {
			putString(AppRouter.KEY_QUERY, route.query)
			putSerializable(AppRouter.KEY_KIND, route.kind)
		}
		is YomiraRoute.SourcesCatalog -> Bundle().apply {
			putBoolean(AppRouter.KEY_SOURCE_CATALOG_AUTO_MIGRATE, route.autoMigrate)
		}
		is YomiraRoute.SettingsSourceMangaList -> Bundle().apply {
			putStringArray(SourceMangaListFragment.ARG_SOURCE_KEYS, route.sourceKeys.toTypedArray())
			putString(SourceMangaListFragment.ARG_SOURCE_TITLE, route.sourceTitle)
		}
		is YomiraRoute.SettingsSourceConfig -> Bundle().apply {
			putString(AppRouter.KEY_SOURCE, route.sourceName)
		}
		else -> Bundle()
	}

	fun resolveDetailsArgs(detail: DetailStackEntry): Bundle = Bundle().apply {
		val m = detail.manga
		if (m != null) {
			putParcelable(AppRouter.KEY_MANGA, ParcelableManga(m))
		} else {
			putLong(AppRouter.KEY_ID, detail.mangaId)
		}
	}

	fun storeKeyForRoute(entry: org.koitharu.kotatsu.ui.navigation.RouteEntry): String {
		val route = entry.route
		if (route is YomiraRoute.Chapters) {
			detailStack.lastOrNull { it.mangaId == route.mangaId }?.let { return it.key }
		}
		return "route:${entry.id}"
	}
}

@Composable
fun MainOverlayHost(
	controller: MainOverlayController,
	catalogInstaller: CatalogExtensionInstaller,
	baseShellView: View,
	snackbarAnchor: View,
	imageLoader: ImageLoader,
	settings: AppSettings,
	onActiveOverlayChanged: (Boolean) -> Unit,
	modifier: Modifier = Modifier,
) {
	val activity = LocalContext.current.findActivity() as? FragmentActivity ?: return
	val reduceMotion = rememberReduceMotion()
	val reduceBlur = rememberReduceDynamicBlur()
	val liquidGlass by settings.liquidGlass.collectAsStateWithLifecycle()
	val useGlass = liquidGlass && isGlassSupported() && !reduceBlur

	val visibleEntry = controller.navigator.visibleEntry(controller.detailStack.size)
	val settingsPartition = remember(
		controller.navigator.entries.toList(),
		controller.detailStack.size,
		visibleEntry,
	) {
		partitionSettingsStack(
			entries = controller.navigator.entries.toList(),
			detailCount = controller.detailStack.size,
			visibleEntry = visibleEntry,
		)
	}

	val mainDestinations = remember(
		controller.navigator.entries.toList(),
		controller.detailStack.toList(),
		settingsPartition,
	) {
		val filteredEntries = if (settingsPartition.isOpen) {
			val sheetIds = settingsPartition.sheetStack.mapTo(HashSet()) { it.id }
			controller.navigator.entries.filter { it.id !in sheetIds }
		} else {
			controller.navigator.entries.toList()
		}
		buildYomiraDestinations(
			selectedTabId = 0,
			entries = filteredEntries,
			details = controller.detailStack.toList(),
		)
	}

	val pageStates = rememberSaveableStateHolder()
	var mainActiveKeys by remember { mutableStateOf<Set<Any>>(emptySet()) }
	var sheetActiveKeys by remember { mutableStateOf<Set<Any>>(emptySet()) }
	var sheetCovered by remember { mutableStateOf(false) }

	val overlayOpen = mainDestinations.size > 1 ||
		settingsPartition.isOpen ||
		sheetCovered ||
		controller.isTransitionActive ||
		controller.isBlockingExternalOverlayOpen

	LaunchedEffect(overlayOpen) {
		controller.syncActiveOverlayFlag()
		onActiveOverlayChanged(overlayOpen)
	}

	// Clear popped route ViewModelStores ONLY after exit transitions complete cleanly.
	LaunchedEffect(mainActiveKeys, sheetActiveKeys, mainDestinations, settingsPartition.isOpen) {
		val retainKeys = HashSet<String>()
		val allCurrent = mainDestinations.associateBy { it.key }
		for (k in mainActiveKeys) {
			val keyStr = k as? String ?: continue
			if (keyStr.startsWith("root:")) continue
			val dest = allCurrent[keyStr]
			if (dest is YomiraDestination.Route) {
				retainKeys += controller.storeKeyForRoute(dest.entry)
			} else {
				retainKeys += keyStr
			}
		}
		for (dest in mainDestinations) {
			if (dest is YomiraDestination.Route) {
				retainKeys += controller.storeKeyForRoute(dest.entry)
			} else if (dest is YomiraDestination.Details) {
				retainKeys += dest.key
			}
		}
		for (entryId in sheetActiveKeys) {
			retainKeys += "route:$entryId"
		}
		for (entry in settingsPartition.sheetStack) {
			retainKeys += "route:${entry.id}"
		}
		controller.routeStores.retainOnly(retainKeys)
	}

	val density = LocalDensity.current
	val statusBarPx = stableStatusBarInsets().getTop(density).toFloat()
	val hasComposeUnderlayUnderSettings = settingsPartition.underlayEntry != null ||
		settingsPartition.underlayDetailIndex != null

	// When Settings sits directly over tabs (Fragment shell), scale & round baseShellView smoothly.
	LaunchedEffect(baseShellView, settingsPartition.isOpen, hasComposeUnderlayUnderSettings, reduceMotion, statusBarPx) {
		if (!settingsPartition.isOpen || hasComposeUnderlayUnderSettings) {
			applyUnderlayToView(
				baseShellView,
				computeUnderlayVisualState(depth = 0f, reduceMotion = reduceMotion),
				statusBarPx,
			)
			return@LaunchedEffect
		}
		snapshotFlow {
			computeUnderlayVisualState(
				depth = controller.underlayController.liveDepthProgress(),
				reduceMotion = reduceMotion,
			)
		}.collect { visual ->
			applyUnderlayToView(baseShellView, visual, statusBarPx)
		}
	}

	if (!overlayOpen && mainDestinations.size <= 1 && !settingsPartition.isOpen) {
		return
	}

	val overlayBackdrop = rememberLayerBackdrop()
	val overlayHazeState = remember { HazeState() }
	val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

	CompositionLocalProvider(
		LocalOverlayUnderlayController provides controller.underlayController,
		LocalAppBackdrop provides overlayBackdrop,
		LocalHazeState provides overlayHazeState,
		LocalLiquidGlassEnabled provides useGlass,
	) {
		Box(
			modifier = modifier.fillMaxSize(),
		) {
			if (overlayOpen) {
				// Bottom-most barrier catches any tap/scroll that misses overlay panes so nothing
				// leaks to FragmentContainerView or base_shell beneath ComposeView.
				Box(
					modifier = Modifier
						.fillMaxSize()
						.pointerInput(Unit) {
							awaitPointerEventScope {
								while (true) {
									awaitPointerEvent().changes.forEach { it.consume() }
								}
							}
						},
				)
			}
			val mainContent: @Composable () -> Unit = {
				Box(
					modifier = Modifier
						.fillMaxSize()
						.layerBackdrop(overlayBackdrop)
						.hazeSource(overlayHazeState),
				) {
					// Shadow backdrop/haze locals inside the recorded box so pushed pages never
					// sample overlayBackdrop from within overlayBackdrop itself (RenderNode cycle).
					CompositionLocalProvider(
						LocalAppBackdrop provides null,
						LocalHazeState provides null,
					) {
						CupertinoSlideNavHost(
						stack = mainDestinations,
						itemKey = { it.key },
						transitionKindBetween = { _, top ->
							when (top) {
								is YomiraDestination.Details -> CupertinoTransitionKind.CARD_ZOOM
								is YomiraDestination.Route -> CupertinoTransitionKind.HORIZONTAL
								is YomiraDestination.Root -> CupertinoTransitionKind.INSTANT
							}
						},
						resolveZoomAnchor = { top, isPop ->
							if (top is YomiraDestination.Details) {
								if (isPop) {
									CardZoomOrigin.resolveReturnTarget(top.detail.zoomId, top.detail.initialAnchor)
								} else {
									top.detail.initialAnchor
								}
							} else {
								null
							}
						},
						canInteractivePop = { it !is YomiraDestination.Root },
						canBackPop = mainDestinations.size > 1 && !settingsPartition.isOpen,
						underlayPauseKey = "main_nav_overlay",
						onBackAttempt = {
							controller.navigator.pop()
							controller.syncActiveOverlayFlag()
						},
						onTransitionActiveChanged = { active ->
							controller.isTransitionActive = active
							controller.syncActiveOverlayFlag()
						},
						onActiveKeysChanged = { keys ->
							mainActiveKeys = keys
						},
						pageBackground = { dest ->
							when (dest) {
								is YomiraDestination.Root -> Color.Transparent
								else -> MaterialTheme.colorScheme.background
							}
						},
					) { dest ->
						when (dest) {
							is YomiraDestination.Root -> Box(Modifier.fillMaxSize())
							is YomiraDestination.Details -> {
								val storeEntry = remember(dest.key) {
									controller.routeStores.getOrCreate(dest.key) {
										controller.resolveDetailsArgs(dest.detail)
									}
								}
								pageStates.SaveableStateProvider(dest.key) {
									CompositionLocalProvider(
										LocalSavedStateRegistryOwner provides storeEntry,
									) {
										InAppDetailsRouteScreen(
											activity = activity,
											storeEntry = storeEntry,
											detail = dest.detail,
											imageLoader = imageLoader,
											snackbarAnchor = snackbarAnchor,
											bottomPadding = navBottomDp,
											onBack = {
												controller.navigator.pop()
												controller.syncActiveOverlayFlag()
											},
											onOpenChapters = { mangaId ->
												controller.openChapters(mangaId)
											},
										)
									}
								}
							}

							is YomiraDestination.Route -> {
								val entry = dest.entry
								val storeKey = controller.storeKeyForRoute(entry)
								val storeEntry = remember(storeKey) {
									controller.routeStores.getOrCreate(storeKey) {
										when (val r = entry.route) {
											is YomiraRoute.Search -> Bundle().apply {
												putString(AppRouter.KEY_QUERY, r.query)
												putSerializable(AppRouter.KEY_KIND, r.kind)
											}
											is YomiraRoute.SourcesCatalog -> Bundle().apply {
												putBoolean(AppRouter.KEY_SOURCE_CATALOG_AUTO_MIGRATE, r.autoMigrate)
											}
											else -> Bundle()
										}
									}
								}
								pageStates.SaveableStateProvider("route:${entry.id}") {
									CompositionLocalProvider(
										LocalSavedStateRegistryOwner provides storeEntry,
									) {
										InAppPushedRouteScreen(
											activity = activity,
											storeEntry = storeEntry,
											route = entry.route,
											imageLoader = imageLoader,
											catalogInstaller = catalogInstaller,
											bottomPadding = navBottomDp,
											onModalActiveChanged = { modalOpen ->
												controller.isBlockingExternalOverlayOpen = modalOpen
												controller.syncActiveOverlayFlag()
											},
											onBack = {
												controller.navigator.pop()
												controller.syncActiveOverlayFlag()
											},
										)
									}
								}
							}
						}
					}
					}
				}
			}

			OverlayUnderlayContainer(
				controller = controller.underlayController,
				reduceMotion = reduceMotion,
				enabled = hasComposeUnderlayUnderSettings,
			) {
				mainContent()
			}
			if (!hasComposeUnderlayUnderSettings && (settingsPartition.isOpen || sheetCovered)) {
				Box(
					Modifier
						.fillMaxSize()
						.drawBehind {
							val alpha = computeUnderlayVisualState(
								depth = controller.underlayController.liveDepthProgress(),
								reduceMotion = reduceMotion,
							).scrimAlpha
							if (alpha > 0.001f) {
								drawRect(Color.Black.copy(alpha = alpha))
							}
						},
				)
			}

			SettingsSheetHost(
				partition = settingsPartition,
				pageStates = pageStates,
				hasBlockingChildOverlay = false,
				bottomPadding = navBottomDp,
				onDepthChanged = { depth -> sheetCovered = depth > 0f },
				onDismissAll = { rootId ->
					controller.navigator.popFrom(rootId)
					controller.syncActiveOverlayFlag()
				},
				onPopWithinSheet = {
					controller.navigator.pop()
					controller.syncActiveOverlayFlag()
				},
				onActiveSheetKeysChanged = { keys -> sheetActiveKeys = keys },
				renderRoute = { entry, contentPadding ->
					val storeKey = "route:${entry.id}"
					val storeEntry = remember(storeKey) {
						controller.routeStores.getOrCreate(storeKey) {
							controller.defaultArgsForRoute(entry.route)
						}
					}
					val sheetContentPadding = PaddingValues(
						start = 16.dp,
						end = 16.dp,
						top = contentPadding.calculateTopPadding() + 6.dp,
						bottom = contentPadding.calculateBottomPadding() + 24.dp,
					)
					val sheetNavigator = remember(controller) {
						object : SettingsSheetNavigator {
							override fun navigate(route: YomiraRoute) {
								controller.navigator.push(route)
								controller.syncActiveOverlayFlag()
							}

							override fun pop() {
								controller.navigator.pop()
								controller.syncActiveOverlayFlag()
							}
						}
					}
					CompositionLocalProvider(
						LocalSettingsViewModelStoreOwner provides storeEntry,
						LocalSavedStateRegistryOwner provides storeEntry,
						LocalSettingsContentPadding provides sheetContentPadding,
						LocalSettingsSheetNavigator provides sheetNavigator,
					) {
						InAppSettingsRouteContent(
							activity = activity,
							route = entry.route,
							imageLoader = imageLoader,
							rawContentPadding = contentPadding,
							onNavigateRoute = sheetNavigator::navigate,
							onNavigateRoutes = { routes -> controller.openSettingsRoutes(*routes.toTypedArray()) },
							onPop = sheetNavigator::pop,
							onOpenSourcesCatalog = { autoMigrate -> controller.openSourcesCatalog(autoMigrate) },
							onOpenDetails = { manga -> controller.openDetails(manga) },
							onOpenMangaList = { source -> activity.router.openList(source, null, null) },
						)
					}
				},
			)
		}
	}
}

@Composable
private inline fun <reified VM : ViewModel> rememberRouteViewModel(
	storeEntry: RouteViewModelStoreEntry,
): VM = remember(storeEntry) {
	ViewModelProvider.create(
		owner = storeEntry,
		factory = storeEntry.defaultViewModelProviderFactory,
		extras = storeEntry.defaultViewModelCreationExtras,
	)[VM::class.java]
}

@Composable
private fun InAppDetailsRouteScreen(
	activity: FragmentActivity,
	storeEntry: RouteViewModelStoreEntry,
	detail: DetailStackEntry,
	imageLoader: ImageLoader,
	snackbarAnchor: View,
	bottomPadding: androidx.compose.ui.unit.Dp,
	onBack: () -> Unit,
	onOpenChapters: (Long) -> Unit,
) {
	val viewModel: DetailsViewModel = rememberRouteViewModel(storeEntry)
	val settings = LocalAppSettings.current
	val router = remember(activity) { activity.router }
	val details by viewModel.mangaDetails.collectAsStateWithLifecycle()
	val history by viewModel.historyInfo.collectAsStateWithLifecycle()
	val loading by viewModel.isLoading.collectAsStateWithLifecycle()
	val favs by viewModel.favouriteCategories.collectAsStateWithLifecycle()
	val scrob by viewModel.scrobblingInfo.collectAsStateWithLifecycle()
	val related by viewModel.relatedManga.collectAsStateWithLifecycle()
	val localSize by viewModel.localSize.collectAsStateWithLifecycle()
	val srcTitle by viewModel.cachedSourceTitle.collectAsStateWithLifecycle()
	val coverUrl by viewModel.coverUrl.collectAsStateWithLifecycle()
	val coverRefreshes by viewModel.coverRefreshes.collectAsStateWithLifecycle()
	val backdropUrl by viewModel.backdropUrl.collectAsStateWithLifecycle()
	val tags by viewModel.tags.collectAsStateWithLifecycle()
	val favLabel = favs.takeIf { it.isNotEmpty() }?.joinToString { it.title }
	val isBackdropEnabled by rememberBooleanPref(AppSettings.KEY_DETAILS_BACKDROP, true)
	val backdropBlurAmount by rememberDetailsBackdropBlurPref(AppSettings.KEY_DETAILS_BACKDROP_BLUR_AMOUNT, 2)
	val statusTop = stableStatusBarInsets().asPaddingValues().calculateTopPadding()

	LaunchedEffect(viewModel) {
		viewModel.onMangaRemoved.collect { event ->
			event?.consume { onBack() }
		}
	}

	fun openReader(incognito: Boolean) {
		val manga = viewModel.getMangaOrNull() ?: return
		if (viewModel.historyInfo.value.isChapterMissing) {
			Snackbar.make(snackbarAnchor, R.string.chapter_is_missing, Snackbar.LENGTH_SHORT).show()
			return
		}
		val intentBuilder = ReaderIntent.Builder(activity)
			.manga(manga)
			.branch(viewModel.selectedBranchValue)
		if (incognito) intentBuilder.incognito()
		router.openReader(intentBuilder.build())
	}

	val actions = remember(viewModel, router, activity, detail.mangaId) {
		DetailsExpressiveActions(
			onCoverClick = { manga ->
				val url = viewModel.coverUrl.value ?: return@DetailsExpressiveActions
				router.openImage(url = url, source = manga.source, manga = manga)
			},
			onTitleClick = { title ->
				router.showMangaTitleDialog(
					title.nullIfEmpty() ?: return@DetailsExpressiveActions,
					viewModel.getMangaOrNull()?.source ?: return@DetailsExpressiveActions,
				)
			},
			onSourceClick = { manga -> router.openList(manga.source, null, null) },
			onLocalClick = { manga -> router.showLocalInfoDialog(manga) },
			onFavoriteClick = { manga -> router.showFavoriteDialog(manga, null) },
			onQuickFavoriteClick = viewModel::quickFavourite,
			onAuthorClick = { author ->
				router.showAuthorDialog(author, viewModel.getMangaOrNull()?.source ?: return@DetailsExpressiveActions)
			},
			onTagClick = { tag -> router.showTagDialog(tag) },
			onScrobblingMore = {
				router.showScrobblingSelectorSheet(
					manga = viewModel.getMangaOrNull() ?: return@DetailsExpressiveActions,
					scrobblerService = viewModel.scrobblingInfo.value.firstOrNull()?.scrobbler,
				)
			},
			onScrobblingCardClick = { index -> router.showScrobblingInfoSheet(index) },
			onRelatedMore = { manga -> router.openRelated(manga) },
			onRelatedClick = { manga -> router.openDetails(manga) },
			onReadClick = { openReader(false) },
			onIncognitoClick = { openReader(true) },
			onForgetHistoryClick = { viewModel.removeFromHistory() },
			onChaptersClick = { onOpenChapters(detail.mangaId) },
			onChaptersSheetAnchorMoved = {},
		)
	}

	val detailsBodyBackdrop = rememberLayerBackdrop()
	val detailsBodyHaze = remember { HazeState() }

	Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
		Box(
			modifier = Modifier
				.fillMaxSize()
				.layerBackdrop(detailsBodyBackdrop)
				.hazeSource(detailsBodyHaze),
		) {
			DetailsExpressiveScreen(
				details = details,
				tags = tags,
				historyInfo = history,
				isLoading = loading,
				favouriteCount = favs.size,
				favouriteLabel = favLabel,
				scrobblings = scrob,
				related = related,
				localSize = localSize,
				sourceTitle = srcTitle,
				imageLoader = imageLoader,
				coverUrl = coverUrl,
				coverRefreshes = coverRefreshes,
				backdropUrl = backdropUrl,
				isBackdropEnabled = isBackdropEnabled,
				backdropBlurAmount = backdropBlurAmount,
				showBackdrop = true,
				style = settings?.detailsUiMode ?: DetailsUiMode.EXPRESSIVE,
				topInset = statusTop,
				bottomContentPadding = bottomPadding,
				onScroll = {},
				actions = actions,
			)
		}

		CompositionLocalProvider(
			LocalAppBackdrop provides detailsBodyBackdrop,
			LocalHazeState provides detailsBodyHaze,
		) {
			FrostedTopBar(
				title = details?.toManga()?.title.orEmpty(),
				transparentBackdrop = true,
				artworkPageChrome = true,
				onBack = onBack,
				actions = {
					IconButton(
						onClick = {
							val manga = details?.toManga() ?: return@IconButton
							ShareHelper(activity).shareMangaLinks(listOf(manga))
						},
					) {
						Icon(
							imageVector = Icons.Rounded.MoreHoriz,
							contentDescription = stringResource(R.string.more),
						)
					}
				},
			)
		}
	}
}

@Composable
private fun InAppPushedRouteScreen(
	activity: FragmentActivity,
	storeEntry: RouteViewModelStoreEntry,
	route: YomiraRoute,
	imageLoader: ImageLoader,
	catalogInstaller: CatalogExtensionInstaller,
	bottomPadding: androidx.compose.ui.unit.Dp,
	onModalActiveChanged: (Boolean) -> Unit,
	onBack: () -> Unit,
) {
	val router = remember(activity) { activity.router }
	val scope = rememberCoroutineScope()
	when (route) {
		is YomiraRoute.Chapters -> {
			val viewModel: DetailsViewModel = rememberRouteViewModel(storeEntry)
			val items by viewModel.chapters.collectAsStateWithLifecycle()
			val quickFilter by viewModel.quickFilter.collectAsStateWithLifecycle(emptyList())
			val isReversed by viewModel.isChaptersReversed.collectAsStateWithLifecycle()
			val isGridView by viewModel.isChaptersInGridView.collectAsStateWithLifecycle()
			val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
			val emptyReason by viewModel.emptyReason.collectAsStateWithLifecycle()
			val query by viewModel.chaptersQuery.collectAsStateWithLifecycle()
			var pendingJumpChapter by remember { mutableStateOf<ChapterListItem?>(null) }
			var heldChapter by remember { mutableStateOf<Pair<ChapterListItem, HeldItem>?>(null) }

			fun launchReaderDirectly(item: ChapterListItem, moveProgress: Boolean) {
				val manga = viewModel.getMangaOrNull() ?: return
				val intent = ReaderIntent.Builder(activity)
					.manga(manga)
					.branch(viewModel.selectedBranchValue)
					.state(
						org.koitharu.kotatsu.reader.ui.ReaderState(
							chapterId = item.chapter.id,
							page = 0,
							scroll = 0,
						),
					)
				if (!moveProgress) {
					intent.incognito()
				}
				router.openReader(intent.build())
			}

			fun launchChapterReader(item: ChapterListItem) {
				scope.launch {
					val openMode = viewModel.getChapterOpenMode(item.chapter.id)
					if (openMode == ChapterOpenMode.ASK) {
						pendingJumpChapter = item
					} else {
						launchReaderDirectly(item, moveProgress = true)
					}
				}
			}

			val loadedAlpha = rememberMornyeLoadedAlphaState(
				isLoading = isLoading && items.isEmpty(),
				resetKey = route.mangaId,
			)
			val hazeState = remember { HazeState() }
			val manga = viewModel.getMangaOrNull()
			Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
				Column(
					Modifier
						.fillMaxSize()
						.hazeSource(hazeState)
						.background(MaterialTheme.colorScheme.background)
						.then(if (items.isNotEmpty()) Modifier.mornyeLoadedReveal(loadedAlpha) else Modifier),
				) {
					Spacer(Modifier.height(topBarContentPadding()))
					ChaptersTabContent(
						items = items,
						quickFilter = quickFilter,
						isGridView = isGridView,
						isReversed = isReversed,
						isLoading = isLoading,
						emptyReason = emptyReason,
						searchQuery = query,
						selectedIds = emptySet(),
						scrollToTopTrigger = 0,
						startInset = 0.dp,
						endInset = 0.dp,
						bottomInset = bottomPadding,
						imageLoader = imageLoader,
						onChapterClick = { launchChapterReader(it) },
						onChapterLongClick = { item ->
							val held = LongPressOrigin.consume()
							if (held != null) {
								heldChapter = item to held
							} else {
								viewModel.markChapterAsCurrent(item.chapter.id)
							}
						},
						onBranchSelected = viewModel::setSelectedBranch,
					)
				}
				FrostedTopBar(
					title = stringResource(R.string.chapters),
					showCenterTitle = true,
					backButtonHazeState = hazeState,
					fadeBackdropColor = MaterialTheme.colorScheme.background,
					onBack = onBack,
				)
				HeldContextMenu(
					item = heldChapter?.first,
					held = heldChapter?.second,
					hazeState = hazeState,
					onDismiss = { heldChapter = null },
					onPreviewClick = { item ->
						heldChapter = null
						launchChapterReader(item)
					},
					onActiveChanged = onModalActiveChanged,
				) { item ->
					IosMenuRow(
						label = stringResource(R.string.read),
						iconPainter = painterResource(R.drawable.ic_read),
						onClick = {
							heldChapter = null
							launchChapterReader(item)
						},
					)
					IosMenuRow(
						label = stringResource(R.string.incognito),
						iconPainter = painterResource(R.drawable.ic_incognito),
						onClick = {
							heldChapter = null
							launchReaderDirectly(item, moveProgress = false)
						},
					)
					IosMenuSeparator()
					IosMenuRow(
						label = stringResource(R.string.mark_as_current),
						iconPainter = painterResource(R.drawable.ic_bookmark_added),
						onClick = {
							heldChapter = null
							viewModel.markChapterAsCurrent(item.chapter.id)
						},
					)
					if (!item.isDownloaded && manga?.isLocal != true) {
						IosMenuRow(
							label = stringResource(R.string.save),
							iconPainter = painterResource(R.drawable.ic_save),
							onClick = {
								heldChapter = null
								router.askForDownloadOverMeteredNetwork { allow ->
									viewModel.download(setOf(item.chapter.id), allow)
								}
							},
						)
					}
					if (manga?.isLocal == false) {
						IosMenuRow(
							label = stringResource(R.string.open_in_browser),
							iconPainter = painterResource(R.drawable.ic_web),
							onClick = {
								heldChapter = null
								viewModel.openChapterInBrowser(item.chapter.id)
							},
						)
					}
				}
				MornyeDialogOverlay(
					visible = pendingJumpChapter != null,
					onDismissRequest = { pendingJumpChapter = null },
				) {
					val target = pendingJumpChapter
					if (target != null) {
						val colors = MaterialTheme.colorScheme
						Surface(
							shape = ContinuousCornerShape(24.dp),
							color = colors.surfaceContainer,
							border = BorderStroke(0.5.dp, colors.outlineVariant),
							shadowElevation = 24.dp,
							modifier = Modifier
								.padding(horizontal = 24.dp)
								.widthIn(max = 420.dp)
								.fillMaxWidth(),
						) {
							Column(
								modifier = Modifier.padding(24.dp),
								verticalArrangement = Arrangement.spacedBy(12.dp),
							) {
								Text(
									text = stringResource(R.string.chapter_jump_title),
									style = MaterialTheme.typography.titleLarge,
									color = colors.onSurface,
								)
								Text(
									text = stringResource(R.string.chapter_jump_message),
									style = MaterialTheme.typography.bodyMedium,
									color = colors.onSurfaceVariant,
								)
								Row(
									modifier = Modifier.fillMaxWidth(),
									horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
								) {
									OutlinedButton(
										onClick = {
											pendingJumpChapter = null
											launchReaderDirectly(target, moveProgress = false)
										},
									) {
										Text(stringResource(R.string.chapter_jump_peek))
									}
									Button(
										onClick = {
											pendingJumpChapter = null
											launchReaderDirectly(target, moveProgress = true)
										},
									) {
										Text(stringResource(R.string.chapter_jump_move))
									}
								}
							}
						}
					}
				}
			}
		}

		YomiraRoute.Downloads -> {
			val viewModel: DownloadsViewModel = rememberRouteViewModel(storeEntry)
			val uiState by viewModel.uiState.collectAsStateWithLifecycle()
			var heldDownload by remember { mutableStateOf<Pair<DownloadItemModel, HeldItem>?>(null) }
			val loadedAlpha = rememberMornyeLoadedAlphaState(
				isLoading = uiState.isLoading,
				resetKey = "downloads",
			)
			val actions = remember(viewModel, router) {
				object : DownloadActions {
					override fun onItemClick(item: DownloadItemModel) {
						router.openDetails(item.manga ?: return)
					}
					override fun onItemLongClick(item: DownloadItemModel) {
						val held = LongPressOrigin.consume()
						if (held != null) {
							heldDownload = item to held
						}
					}
					override fun onExpandClick(item: DownloadItemModel) = viewModel.expandCollapse(item)
					override fun onCancelClick(item: DownloadItemModel) = viewModel.cancel(item.id)
					override fun onPauseClick(item: DownloadItemModel) = viewModel.pause(item.id)
					override fun onResumeClick(item: DownloadItemModel) = viewModel.resume(item.id)
					override fun onRetryClick(item: DownloadItemModel) = viewModel.retry(item.id)
					override fun onSolveCaptchaClick(item: DownloadItemModel) {
						activity.startActivity(Intent(activity, org.koitharu.kotatsu.download.ui.list.DownloadsActivity::class.java))
					}
					override fun onSkipClick(item: DownloadItemModel) = Unit
					override fun onSkipAllClick(item: DownloadItemModel) = Unit
				}
			}
			val hazeState = remember { HazeState() }
			val menuColors = iosMenuColors()
			Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
				Column(
					Modifier
						.fillMaxSize()
						.hazeSource(hazeState)
						.background(MaterialTheme.colorScheme.background)
						.then(if (!uiState.isLoading) Modifier.mornyeLoadedReveal(loadedAlpha) else Modifier),
				) {
					Spacer(Modifier.height(topBarContentPadding()))
					DownloadsScreen(
						uiState = uiState,
						selectedIds = emptySet(),
						imageLoader = imageLoader,
						bottomInset = bottomPadding,
						actions = actions,
						onTabChanged = {},
						onScrollToTop = {},
					)
				}
				FrostedTopBar(
					title = stringResource(R.string.downloads),
					showCenterTitle = true,
					backButtonHazeState = hazeState,
					fadeBackdropColor = MaterialTheme.colorScheme.background,
					onBack = onBack,
				)
				HeldContextMenu(
					item = heldDownload?.first,
					held = heldDownload?.second,
					hazeState = hazeState,
					onDismiss = { heldDownload = null },
					onPreviewClick = { item ->
						heldDownload = null
						item.manga?.let(router::openDetails)
					},
					onActiveChanged = onModalActiveChanged,
				) { item ->
					item.manga?.let { manga ->
						IosMenuRow(
							label = stringResource(R.string.details),
							iconPainter = painterResource(R.drawable.ic_info_outline),
							onClick = {
								heldDownload = null
								router.openDetails(manga)
							},
						)
					}
					if (item.canPause) {
						IosMenuRow(
							label = stringResource(R.string.pause),
							iconPainter = painterResource(R.drawable.ic_action_pause),
							onClick = {
								heldDownload = null
								viewModel.pause(item.id)
							},
						)
					}
					if (item.canResume) {
						IosMenuRow(
							label = stringResource(R.string.resume),
							iconPainter = painterResource(R.drawable.ic_play),
							onClick = {
								heldDownload = null
								viewModel.resume(item.id)
							},
						)
					}
					if (item.canRetry) {
						IosMenuRow(
							label = stringResource(R.string.retry),
							iconPainter = painterResource(R.drawable.ic_retry),
							onClick = {
								heldDownload = null
								viewModel.retry(item.id)
							},
						)
					}
					IosMenuSeparator(menuColors)
					IosMenuRow(
						label = stringResource(android.R.string.cancel),
						iconPainter = painterResource(R.drawable.ic_close),
						labelColor = MaterialTheme.colorScheme.error,
						iconTint = MaterialTheme.colorScheme.error,
						onClick = {
							heldDownload = null
							viewModel.cancel(item.id)
						},
					)
				}
			}
		}

		is YomiraRoute.SourcesCatalog -> {
			val viewModel: SourcesCatalogViewModel = rememberRouteViewModel(storeEntry)
			val hasUpdates by viewModel.hasUpdates.collectAsStateWithLifecycle(false)
			val snackbarHostState = remember { SnackbarHostState() }
			val installedMessage = stringResource(R.string.extension_installed)
			val openLabel = stringResource(R.string.action_open)
			var isSearching by rememberSaveable(storeEntry.key) {
				mutableStateOf(!viewModel.currentQuery.isNullOrBlank())
			}
			var queryText by rememberSaveable(storeEntry.key) {
				mutableStateOf(viewModel.currentQuery.orEmpty())
			}
			val searchFocusRequester = remember { FocusRequester() }

			BackHandler(enabled = isSearching) {
				isSearching = false
				queryText = ""
				viewModel.performSearch(null)
			}

			DisposableEffect(catalogInstaller, viewModel) {
				catalogInstaller.bind(viewModel, onAbortCatalog = onBack)
				onDispose {
					catalogInstaller.unbind(viewModel)
				}
			}
			LaunchedEffect(hasUpdates) {
				catalogInstaller.startAutoUpdateIfNeeded(hasUpdates)
			}
			LaunchedEffect(isSearching) {
				if (isSearching) {
					searchFocusRequester.requestFocus()
				}
			}
			LaunchedEffect(viewModel) {
				catalogInstaller.ensureInstallPermissionAccess()
				launch {
					viewModel.onShowMessage.collect { event ->
						event?.consume { msg ->
							Toast.makeText(activity, msg, Toast.LENGTH_LONG).show()
						}
					}
				}
				launch {
					viewModel.onOpenPackageInstaller.collect { event ->
						event?.consume { requests ->
							for (request in requests) {
								catalogInstaller.confirmAndEnqueueInstall(request)
							}
						}
					}
				}
				launch {
					viewModel.onOpenUninstall.collect { event ->
						event?.consume { pkg ->
							catalogInstaller.handleUninstall(pkg)
						}
					}
				}
				launch {
					viewModel.onExtensionInstalled.collect { event ->
						event?.consume { sourceName ->
							val result = snackbarHostState.showSnackbar(
								message = installedMessage,
								actionLabel = openLabel,
								duration = SnackbarDuration.Long,
							)
							if (result == SnackbarResult.ActionPerformed) {
								router.openList(MangaSource(sourceName), null, null)
							}
						}
					}
				}
			}
			val hazeState = remember { HazeState() }
			Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
				Column(
					Modifier
						.fillMaxSize()
						.hazeSource(hazeState)
						.background(MaterialTheme.colorScheme.background),
				) {
					Spacer(Modifier.height(topBarContentPadding()))
					SourcesCatalogScreen(
						viewModel = viewModel,
						imageLoader = imageLoader,
						router = router,
						bottomInset = bottomPadding,
						onScrollToTop = {},
					)
				}
				FrostedTopBar(
					title = stringResource(R.string.extensions),
					showCenterTitle = !isSearching,
					backButtonHazeState = hazeState,
					fadeBackdropColor = MaterialTheme.colorScheme.background,
					onBack = {
						if (isSearching) {
							isSearching = false
							queryText = ""
							viewModel.performSearch(null)
						} else {
							onBack()
						}
					},
					accessory = if (isSearching) {
						{
							SearchField(
								query = queryText,
								onQueryChange = { next ->
									queryText = next
									viewModel.performSearch(next.ifBlank { null })
								},
								onSubmit = {
									viewModel.performSearch(queryText.ifBlank { null })
								},
								focusRequester = searchFocusRequester,
								placeholder = stringResource(R.string.search),
								shape = CircleShape,
								containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f),
								border = BorderStroke(
									0.6.dp,
									MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
								),
								height = 44.dp,
							)
						}
					} else {
						null
					},
					actions = {
						if (isSearching) {
							IconButton(
								onClick = {
									isSearching = false
									queryText = ""
									viewModel.performSearch(null)
								},
							) {
								Icon(
									imageVector = Icons.Rounded.Close,
									contentDescription = stringResource(R.string.close),
								)
							}
						} else {
							IconButton(
								onClick = { isSearching = true },
							) {
								Icon(
									imageVector = Icons.Rounded.Search,
									contentDescription = stringResource(R.string.search),
								)
							}
							IconButton(
								onClick = { router.openExtensionStores() },
							) {
								Icon(
									painter = painterResource(R.drawable.ic_edit),
									contentDescription = stringResource(R.string.extension_stores),
								)
							}
						}
					},
				)
				SnackbarHost(
					hostState = snackbarHostState,
					modifier = Modifier
						.align(Alignment.BottomCenter)
						.padding(bottom = bottomPadding + 16.dp),
				)
			}
		}

		is YomiraRoute.Search -> {
			val viewModel: SearchViewModel = rememberRouteViewModel(storeEntry)
			val kind by viewModel.kind.collectAsStateWithLifecycle()
			val isNovelScope by viewModel.novelScope.collectAsStateWithLifecycle()
			val pinnedOnly by viewModel.pinnedOnly.collectAsStateWithLifecycle()
			val localOnly by viewModel.localOnly.collectAsStateWithLifecycle()
			val gridScale by viewModel.gridScale.collectAsStateWithLifecycle()
			val isTitleTapToReadEnabled by viewModel.isTitleTapToReadEnabled.collectAsStateWithLifecycle()
			val mangaState by viewModel.mangaState.collectAsStateWithLifecycle()
			val novelState by viewModel.novelState.collectAsStateWithLifecycle()
			val actions = remember(viewModel, router, activity, onBack) {
				object : SearchResultsActions {
					override fun onBackClick() = onBack()
					override fun onSearchKindChanged(kind: SearchKind) = viewModel.setSearchKind(kind)
					override fun onNovelScopeChanged(isNovel: Boolean) = viewModel.setNovelScope(isNovel)
					override fun onPinnedOnlyChanged(enabled: Boolean) = viewModel.setPinnedOnly(enabled)
					override fun onLocalOnlyChanged(enabled: Boolean) = viewModel.setLocalOnly(enabled)
					override fun onClearFilters() = viewModel.clearFilters()
					override fun onRetry() = viewModel.retryActiveScope()
					override fun onSourceMoreClick(section: SearchResultsListModel) {
						if (section.listFilter == null) {
							router.openSearch(section.source, viewModel.query)
						} else {
							router.openList(section.source, section.listFilter, section.sortOrder)
						}
					}
					override fun onMangaClick(item: org.koitharu.kotatsu.list.ui.model.MangaListModel) {
						router.openDetails(item.toMangaWithOverride())
					}
					override fun onReadClick(manga: Manga) = router.openReader(manga)
					override fun onShareSelected(ids: Set<Long>) {
						val items = viewModel.getItems(ids)
						if (items.isNotEmpty()) ShareHelper(activity).shareMangaLinks(items)
					}
					override fun onFavouriteSelected(ids: Set<Long>) {
						val items = viewModel.getItems(ids)
						if (items.isNotEmpty()) router.showFavoriteDialog(items)
					}
					override fun onSaveSelected(ids: Set<Long>) {
						val items = viewModel.getItems(ids)
						if (items.isNotEmpty()) router.showDownloadDialog(items, null)
					}
				}
			}
			SearchResultsScreen(
				query = viewModel.query,
				kind = kind,
				isNovelScope = isNovelScope,
				pinnedOnly = pinnedOnly,
				localOnly = localOnly,
				gridScale = gridScale,
				isTitleTapToReadEnabled = isTitleTapToReadEnabled,
				mangaState = mangaState,
				novelState = novelState,
				imageLoader = imageLoader,
				actions = actions,
			)
		}

		else -> Box(Modifier.fillMaxSize())
	}
}

@Composable
private fun InAppSettingsRouteContent(
	activity: FragmentActivity,
	route: YomiraRoute,
	imageLoader: ImageLoader,
	rawContentPadding: PaddingValues,
	onNavigateRoute: (YomiraRoute) -> Unit,
	onNavigateRoutes: (List<YomiraRoute>) -> Unit,
	onPop: () -> Unit,
	onOpenSourcesCatalog: (autoMigrate: Boolean) -> Unit,
	onOpenDetails: (Manga) -> Unit,
	onOpenMangaList: (ParsersMangaSource) -> Unit,
) {
	val deps = remember(activity) {
		EntryPointAccessors.fromActivity(activity, SettingsSheetEntryPoint::class.java)
	}
	val settings = LocalAppSettings.current ?: deps.settings
	val router = remember(activity) { activity.router }

	when (route) {
		YomiraRoute.Settings -> {
			InAppSettingsRootContent(
				activity = activity,
				deps = deps,
				settings = settings,
				rawContentPadding = rawContentPadding,
				onNavigateSection = { category ->
					onNavigateRoute(YomiraRoute.SettingsSection(category))
				},
				onNavigateRoutes = onNavigateRoutes,
				onOpenSourcesCatalog = { onOpenSourcesCatalog(false) },
				onOpenExtensionStores = { onNavigateRoute(YomiraRoute.SettingsExtensionStores) },
				onOpenAppUpdate = { router.openAppUpdate() },
			)
		}

		is YomiraRoute.SettingsSection -> when (route.category) {
			YomiraSettingsCategory.SYNC -> SyncSettingsRoute(imageLoader = imageLoader)
			YomiraSettingsCategory.APPEARANCE -> AppearanceSettingsRoute(
				settings = settings,
				activityRecreationHandle = deps.activityRecreationHandle,
				appShortcutManager = deps.appShortcutManager,
				onOpenDetailsAppearance = { onNavigateRoute(YomiraRoute.SettingsDetailsAppearance) },
				onOpenNavConfig = { onNavigateRoute(YomiraRoute.SettingsNavConfig) },
			)
			YomiraSettingsCategory.EXTENSIONS -> ExtensionsSettingsRoute(
				settings = settings,
				shizukuInstaller = deps.shizukuInstaller,
				sourcesRepository = deps.sourcesRepository,
				onOpenCatalog = { onOpenSourcesCatalog(false) },
				onOpenStores = { onNavigateRoute(YomiraRoute.SettingsExtensionStores) },
				onOpenBrokenSourcesMigration = { onNavigateRoute(YomiraRoute.SettingsBrokenSourcesMigration) },
				onSandboxEnabled = { onOpenSourcesCatalog(true) },
			)
			YomiraSettingsCategory.READER -> ReaderSettingsRoute(
				onTapActions = router::openReaderTapGridSettings,
				onReaderBar = { onNavigateRoute(YomiraRoute.SettingsReaderBar) },
				onOpenCategories = router::openFavoriteCategories,
			)
			YomiraSettingsCategory.STORAGE_NETWORK -> StorageNetworkSettingsRoute(
				settings = settings,
				onDataRemoval = { onNavigateRoute(YomiraRoute.SettingsDataCleanup) },
				onOpenProxy = { onNavigateRoute(YomiraRoute.SettingsProxy) },
			)
			YomiraSettingsCategory.DOWNLOADS -> DownloadsSettingsRoute(
				onPickLocalManga = { onNavigateRoute(YomiraRoute.SettingsDirectories) },
				onPickLocalStorage = router::showDirectorySelectDialog,
			)
			YomiraSettingsCategory.BACKUP_RESTORE -> BackupSettingsRoute(
				onOpenPeriodic = { onNavigateRoute(YomiraRoute.SettingsPeriodicalBackup) },
			)
			YomiraSettingsCategory.TRACKER -> TrackerSettingsRoute(
				notificationHelper = deps.trackerNotificationHelper,
			)
			YomiraSettingsCategory.SERVICES -> ServicesSettingsRoute(
				scrobblerAuthHelper = deps.scrobblerAuthHelper,
				discordAppClient = deps.discordAppClient,
				onOpenBulkTrack = { onNavigateRoute(YomiraRoute.SettingsBulkTrack) },
				onOpenSuggestions = { onNavigateRoute(YomiraRoute.SettingsSuggestions) },
				onOpenStatistics = router::openStatistic,
				onOpenScrobbler = router::openScrobblerSettings,
			)
			YomiraSettingsCategory.ABOUT -> AboutSettingsRoute(
				settings = settings,
				onOpenLicenses = { onNavigateRoute(YomiraRoute.SettingsLicenses) },
				onOpenDeveloperTools = { onNavigateRoute(YomiraRoute.SettingsDeveloperTools) },
			)
		}

		YomiraRoute.SettingsAbout -> AboutSettingsRoute(
			settings = settings,
			onOpenLicenses = { onNavigateRoute(YomiraRoute.SettingsLicenses) },
			onOpenDeveloperTools = { onNavigateRoute(YomiraRoute.SettingsDeveloperTools) },
		)

		YomiraRoute.SettingsDetailsAppearance -> DetailsAppearanceRoute()
		YomiraRoute.SettingsNavConfig -> NavConfigRoute()
		YomiraRoute.SettingsReaderBar -> ReaderBarRoute(settings = settings)
		YomiraRoute.SettingsDataCleanup -> DataCleanupRoute()
		YomiraRoute.SettingsProxy -> ProxySettingsRoute(okHttpClient = deps.okHttpClient)
		YomiraRoute.SettingsPeriodicalBackup -> PeriodicalBackupRoute(settings = settings)
		YomiraRoute.SettingsSuggestions -> SuggestionsRoute(
			settings = settings,
			tagsProvider = deps.tagsCompletionProvider,
			sourcesRepository = deps.sourcesRepository,
			suggestionsScheduler = deps.suggestionsScheduler,
		)
		YomiraRoute.SettingsBulkTrack -> BulkTrackRoute(
			imageLoader = imageLoader,
			scrobblerAuthHelper = deps.scrobblerAuthHelper,
			onClose = onPop,
		)
		YomiraRoute.SettingsBrokenSourcesMigration -> BrokenSourcesMigrationRoute(
			imageLoader = imageLoader,
			onOpenSource = { source ->
				onNavigateRoute(YomiraRoute.SettingsSourceMangaList(source.sourceKeys.toList(), source.title))
			},
		)
		is YomiraRoute.SettingsSourceMangaList -> SourceMangaListRoute(
			imageLoader = imageLoader,
			onOpenDetails = onOpenDetails,
		)
		is YomiraRoute.SettingsSourceConfig -> SourceSettingsRoute(
			onSourceGone = onPop,
		)
		YomiraRoute.SettingsLicenses -> LicensesScreen()
		YomiraRoute.SettingsDeveloperTools -> DeveloperToolsRoute(
			onOpenExtension = { sourceId -> onOpenMangaList(MangaSource(sourceId)) },
		)
		YomiraRoute.SettingsDirectories -> MangaDirectoriesRoute()
		YomiraRoute.SettingsExtensionStores -> ExtensionStoresRoute(imageLoader = imageLoader)
		else -> Unit
	}
}

@Composable
private fun InAppSettingsRootContent(
	activity: FragmentActivity,
	deps: SettingsSheetEntryPoint,
	settings: AppSettings,
	rawContentPadding: PaddingValues,
	onNavigateSection: (YomiraSettingsCategory) -> Unit,
	onNavigateRoutes: (List<YomiraRoute>) -> Unit,
	onOpenSourcesCatalog: () -> Unit,
	onOpenExtensionStores: () -> Unit,
	onOpenAppUpdate: () -> Unit,
) {
	val themeMode by settings.themeMode.collectAsStateWithLifecycle()
	val accentColor by settings.accentColor.collectAsStateWithLifecycle()
	val availableUpdate by deps.appUpdateRepository.observeAvailableUpdate().collectAsStateWithLifecycle()
	val syncSettings = deps.syncSettings

	val canvasColor = settingsCanvasColor(MaterialTheme.colorScheme)
	val isDark = canvasColor.luminance() < 0.5f
	val cardColor = MaterialTheme.colorScheme.surfaceVariant
	val shape = remember { ContinuousCornerShape(24.dp) }
	val dividerColor = MaterialTheme.colorScheme.outline
	val accentLabel = if (accentColor == AccentColor.RED) {
		stringResource(R.string.accent_red)
	} else {
		stringResource(R.string.accent_monochrome)
	}
	var searchQuery by rememberSaveable { mutableStateOf("") }
	val focusManager = LocalFocusManager.current
	val keyboardController = LocalSoftwareKeyboardController.current
	val indexedItems = remember(activity) {
		SettingsSearchHelper(activity).inflatePreferences()
	}
	val matchingItems = remember(indexedItems, searchQuery) {
		if (searchQuery.isBlank()) emptyList() else filterSettingsItems(indexedItems, searchQuery)
	}

	val syncSubtitle = remember(syncSettings.isSignedIn, syncSettings.accountEmail, syncSettings.isEmailHidden) {
		if (syncSettings.isSignedIn) {
			if (syncSettings.isEmailHidden) {
				activity.getString(R.string.sync_account)
			} else {
				syncSettings.accountEmail ?: activity.getString(R.string.sync_account)
			}
		} else {
			listOf(
				activity.getString(R.string.sync_sign_in),
				activity.getString(R.string.sync_frequency),
			).joinToString(", ")
		}
	}

	Column(
		modifier = Modifier
			.fillMaxSize()
			.background(canvasColor)
			.verticalScroll(rememberScrollState())
			.padding(rawContentPadding)
			.padding(horizontal = 16.dp, vertical = 12.dp),
		verticalArrangement = Arrangement.spacedBy(18.dp),
	) {
		SearchField(
			query = searchQuery,
			onQueryChange = { searchQuery = it },
			onSubmit = {},
			placeholder = stringResource(R.string.settings_search_hint),
			shape = CircleShape,
			containerColor = cardColor,
			border = BorderStroke(
				0.6.dp,
				if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f),
			),
		)

		if (searchQuery.isNotBlank()) {
			if (matchingItems.isEmpty()) {
				Column(
					modifier = Modifier
						.fillMaxWidth()
						.clip(shape)
						.background(cardColor)
						.padding(20.dp),
					horizontalAlignment = Alignment.CenterHorizontally,
				) {
					Text(
						text = stringResource(R.string.settings_search_empty, searchQuery),
						style = MaterialTheme.typography.bodyMedium,
						color = MaterialTheme.colorScheme.onSurfaceVariant,
					)
				}
			} else {
				Column(
					modifier = Modifier
						.fillMaxWidth()
						.clip(shape)
						.background(cardColor),
				) {
					matchingItems.forEachIndexed { index, item ->
						SheetSearchResultRow(
							title = item.title.toString(),
							subtitle = item.breadcrumbs.joinToString(" › "),
							onClick = {
								focusManager.clearFocus(force = true)
								keyboardController?.hide()
								when (val target = resolveSettingsSearchTarget(item.key, item.fragmentClass)) {
									is SettingsSearchTarget.InSheet -> {
										SettingsSearchHighlight.request(item.title.toString())
										onNavigateRoutes(target.routes)
									}
									SettingsSearchTarget.OpenSourcesCatalog -> onOpenSourcesCatalog()
									SettingsSearchTarget.OpenExtensionStores -> onOpenExtensionStores()
								}
							},
						)
						if (index < matchingItems.lastIndex) {
							HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), thickness = 0.5.dp, color = dividerColor)
						}
					}
				}
			}
		} else {
			if (availableUpdate != null) {
				Surface(
					shape = shape,
					color = MaterialTheme.colorScheme.primaryContainer,
					contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
					modifier = Modifier
						.fillMaxWidth()
						.clip(shape)
						.clickable(onClick = onOpenAppUpdate),
				) {
					Row(
						modifier = Modifier
							.fillMaxWidth()
							.padding(horizontal = 16.dp, vertical = 14.dp),
						verticalAlignment = Alignment.CenterVertically,
					) {
						Icon(
							painter = painterResource(R.drawable.ic_app_update),
							contentDescription = null,
							modifier = Modifier.size(22.dp),
						)
						Spacer(Modifier.width(14.dp))
						Column(modifier = Modifier.weight(1f)) {
							Text(
								text = stringResource(R.string.app_update_available),
								style = MaterialTheme.typography.titleMedium,
							)
							Text(
								text = stringResource(R.string.update),
								style = MaterialTheme.typography.bodyMedium,
								color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
							)
						}
						Icon(
							imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
							contentDescription = null,
						)
					}
				}
			}

			SettingsGroup {
				item { pos ->
					NavigationSettingsItem(
						title = stringResource(R.string.google_drive_sync),
						subtitle = syncSubtitle,
						icon = R.drawable.ic_gdrive,
						iconColors = CategoryPalette.forKey("sync"),
						shape = pos.shape,
						onClick = { onNavigateSection(YomiraSettingsCategory.SYNC) },
					)
				}
			}

			SettingsGroup {
				item { pos ->
					NavigationSettingsItem(
						title = stringResource(R.string.appearance),
						subtitle = "${themeMode.label} · $accentLabel · ${stringResource(R.string.language)}",
						icon = R.drawable.ic_appearance,
						iconColors = CategoryPalette.forKey("appearance"),
						shape = pos.shape,
						onClick = { onNavigateSection(YomiraSettingsCategory.APPEARANCE) },
					)
				}
				item { pos ->
					NavigationSettingsItem(
						title = stringResource(R.string.reader_settings),
						subtitle = listOf(
							stringResource(R.string.read_mode),
							stringResource(R.string.scale_mode),
							stringResource(R.string.switch_pages),
						).joinToString(", "),
						icon = R.drawable.ic_book_page,
						iconColors = CategoryPalette.forKey("reader"),
						shape = pos.shape,
						onClick = { onNavigateSection(YomiraSettingsCategory.READER) },
					)
				}
				item { pos ->
					NavigationSettingsItem(
						title = stringResource(R.string.extensions),
						subtitle = listOf(
							stringResource(R.string.manage_extensions),
							stringResource(R.string.nsfw_filter),
							stringResource(R.string.sort_order),
						).joinToString(", "),
						icon = R.drawable.ic_manga_source,
						iconColors = CategoryPalette.forKey("extensions"),
						shape = pos.shape,
						onClick = { onNavigateSection(YomiraSettingsCategory.EXTENSIONS) },
					)
				}
			}

			SettingsGroup {
				item { pos ->
					NavigationSettingsItem(
						title = stringResource(R.string.downloads),
						subtitle = listOf(
							stringResource(R.string.manga_save_location),
							stringResource(R.string.downloads_wifi_only),
						).joinToString(", "),
						icon = R.drawable.ic_download,
						iconColors = CategoryPalette.forKey("downloads"),
						shape = pos.shape,
						onClick = { onNavigateSection(YomiraSettingsCategory.DOWNLOADS) },
					)
				}
				item { pos ->
					NavigationSettingsItem(
						title = stringResource(R.string.storage_and_network),
						subtitle = listOf(
							stringResource(R.string.storage_usage),
							stringResource(R.string.proxy),
							stringResource(R.string.prefetch_content),
						).joinToString(", "),
						icon = R.drawable.ic_usage,
						iconColors = CategoryPalette.forKey("storage"),
						shape = pos.shape,
						onClick = { onNavigateSection(YomiraSettingsCategory.STORAGE_NETWORK) },
					)
				}
				item { pos ->
					NavigationSettingsItem(
						title = stringResource(R.string.backup_restore),
						subtitle = listOf(
							stringResource(R.string.create_backup),
							stringResource(R.string.restore_backup),
						).joinToString(", "),
						icon = R.drawable.ic_backup_restore,
						iconColors = CategoryPalette.forKey("backup"),
						shape = pos.shape,
						onClick = { onNavigateSection(YomiraSettingsCategory.BACKUP_RESTORE) },
					)
				}
			}

			SettingsGroup {
				item { pos ->
					NavigationSettingsItem(
						title = stringResource(R.string.check_for_new_chapters),
						subtitle = listOf(
							stringResource(R.string.track_sources),
							stringResource(R.string.notifications_settings),
						).joinToString(", "),
						icon = R.drawable.ic_feed,
						iconColors = CategoryPalette.forKey("tracker"),
						shape = pos.shape,
						onClick = { onNavigateSection(YomiraSettingsCategory.TRACKER) },
					)
				}
				item { pos ->
					NavigationSettingsItem(
						title = stringResource(R.string.services),
						subtitle = listOf(
							stringResource(R.string.suggestions),
							stringResource(R.string.tracking),
						).joinToString(", "),
						icon = R.drawable.ic_services,
						iconColors = CategoryPalette.forKey("services"),
						shape = pos.shape,
						onClick = { onNavigateSection(YomiraSettingsCategory.SERVICES) },
					)
				}
			}

			SettingsGroup {
				item { pos ->
					NavigationSettingsItem(
						title = stringResource(R.string.about_and_licenses),
						subtitle = "${stringResource(R.string.app_name)} v${BuildConfig.VERSION_NAME}",
						icon = R.drawable.ic_info_outline,
						iconColors = CategoryPalette.forKey("about"),
						shape = pos.shape,
						onClick = { onNavigateSection(YomiraSettingsCategory.ABOUT) },
					)
				}
			}
		}
	}
}

@Composable
private fun SheetSearchResultRow(
	title: String,
	subtitle: String,
	onClick: () -> Unit,
) {
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.clickable(onClick = onClick)
			.padding(horizontal = 16.dp, vertical = 14.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Column(Modifier.weight(1f)) {
			Text(
				text = title,
				style = MaterialTheme.typography.bodyLarge,
				color = MaterialTheme.colorScheme.onSurface,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
			)
			if (subtitle.isNotBlank()) {
				Text(
					text = subtitle,
					style = MaterialTheme.typography.bodyMedium,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					maxLines = 1,
					overflow = TextOverflow.Ellipsis,
				)
			}
		}
		Icon(
			imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
			contentDescription = null,
			tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
		)
	}
}

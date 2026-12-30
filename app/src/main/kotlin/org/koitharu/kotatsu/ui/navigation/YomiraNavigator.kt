/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.parsers.model.MangaSource
import org.koitharu.kotatsu.search.domain.SearchKind
import org.koitharu.kotatsu.ui.motion.CardZoomAnchor

enum class YomiraSettingsCategory(@StringRes val titleRes: Int) {
	SYNC(R.string.google_drive_sync),
	APPEARANCE(R.string.appearance),
	EXTENSIONS(R.string.extensions),
	READER(R.string.reader_settings),
	STORAGE_NETWORK(R.string.storage_and_network),
	DOWNLOADS(R.string.downloads),
	BACKUP_RESTORE(R.string.backup_restore),
	TRACKER(R.string.check_for_new_chapters),
	SERVICES(R.string.services),
	ABOUT(R.string.about),
}

enum class YomiraSettingsChoiceKind(@StringRes val titleRes: Int) {
	THEME(R.string.theme),
	ACCENT(R.string.accent_color),
	FONT(R.string.font),
	MOTION_PACE(R.string.animation_speed),
}

sealed interface YomiraRoute {
	data class Chapters(val mangaId: Long, val defaultTab: Int = 0) : YomiraRoute
	data object Downloads : YomiraRoute
	data class SourcesCatalog(val autoMigrate: Boolean = false) : YomiraRoute
	data class Search(val query: String, val kind: SearchKind) : YomiraRoute

	data object Settings : YomiraRoute
	data class SettingsSection(val category: YomiraSettingsCategory) : YomiraRoute
	data class SettingsChoice(val choice: YomiraSettingsChoiceKind) : YomiraRoute
	data object SettingsAbout : YomiraRoute
	data object SettingsDetailsAppearance : YomiraRoute
	data object SettingsNavConfig : YomiraRoute
	data object SettingsReaderBar : YomiraRoute
	data object SettingsDataCleanup : YomiraRoute
	data object SettingsProxy : YomiraRoute
	data object SettingsPeriodicalBackup : YomiraRoute
	data object SettingsSuggestions : YomiraRoute
	data object SettingsBulkTrack : YomiraRoute
	data object SettingsBrokenSourcesMigration : YomiraRoute
	data class SettingsSourceMangaList(
		val sourceKeys: List<String>,
		val sourceTitle: String,
	) : YomiraRoute
	data class SettingsSourceConfig(
		val sourceName: String,
		val sourceTitle: String,
	) : YomiraRoute
	data object SettingsLicenses : YomiraRoute
	data object SettingsDeveloperTools : YomiraRoute
	data object SettingsDirectories : YomiraRoute
	data object SettingsExtensionStores : YomiraRoute
}

fun YomiraRoute.isSettingsSheetContentRoute(): Boolean =
	this == YomiraRoute.Settings ||
		this is YomiraRoute.SettingsSection ||
		this is YomiraRoute.SettingsChoice ||
		this == YomiraRoute.SettingsAbout ||
		this == YomiraRoute.SettingsDetailsAppearance ||
		this == YomiraRoute.SettingsNavConfig ||
		this == YomiraRoute.SettingsReaderBar ||
		this == YomiraRoute.SettingsDataCleanup ||
		this == YomiraRoute.SettingsProxy ||
		this == YomiraRoute.SettingsPeriodicalBackup ||
		this == YomiraRoute.SettingsSuggestions ||
		this == YomiraRoute.SettingsBulkTrack ||
		this == YomiraRoute.SettingsBrokenSourcesMigration ||
		this is YomiraRoute.SettingsSourceMangaList ||
		this is YomiraRoute.SettingsSourceConfig ||
		this == YomiraRoute.SettingsLicenses ||
		this == YomiraRoute.SettingsDeveloperTools ||
		this == YomiraRoute.SettingsDirectories ||
		this == YomiraRoute.SettingsExtensionStores

data class DetailStackEntry(
	val key: String,
	val mangaId: Long,
	val manga: Manga?,
	val zoomId: String,
	val initialAnchor: CardZoomAnchor?,
)

data class RouteEntry(val id: Long, val route: YomiraRoute, val detailDepth: Int)

sealed interface YomiraDestination {
	val key: String

	data class Root(val tabId: Int) : YomiraDestination {
		override val key: String get() = "root:$tabId"
	}

	data class Route(val entry: RouteEntry) : YomiraDestination {
		override val key: String get() = "route:${entry.id}"
	}

	data class Details(val detail: DetailStackEntry) : YomiraDestination {
		override val key: String get() = detail.key
	}
}

fun buildYomiraDestinations(
	selectedTabId: Int,
	entries: List<RouteEntry>,
	details: List<DetailStackEntry>,
): List<YomiraDestination> {
	val out = ArrayList<YomiraDestination>(1 + entries.size + details.size)
	out += YomiraDestination.Root(selectedTabId)
	var nextDetail = 0
	for (entry in entries) {
		val targetDepth = entry.detailDepth.coerceIn(0, details.size)
		while (nextDetail < targetDepth) {
			out += YomiraDestination.Details(details[nextDetail++])
		}
		out += YomiraDestination.Route(entry)
	}
	while (nextDetail < details.size) {
		out += YomiraDestination.Details(details[nextDetail++])
	}
	return out
}

@Stable
class YomiraNavigator(
	private val detailDepth: () -> Int,
	private val popDetail: () -> Boolean,
	private val clearDetails: () -> Unit,
) {
	private val stack = mutableStateListOf<RouteEntry>()
	private var nextId = System.currentTimeMillis()

	val entries: List<RouteEntry> get() = stack

	fun visibleEntry(depth: Int = detailDepth()): RouteEntry? =
		stack.lastOrNull()?.takeIf { depth <= it.detailDepth }

	fun visibleRoute(depth: Int = detailDepth()): YomiraRoute? = visibleEntry(depth)?.route

	operator fun contains(route: YomiraRoute): Boolean = stack.any { it.route == route }

	fun push(route: YomiraRoute) {
		val depth = detailDepth()
		if (visibleRoute(depth) == route) return
		stack += RouteEntry(nextId++, route, depth)
	}

	fun pushAll(vararg routes: YomiraRoute) {
		if (routes.isEmpty() || visibleRoute() == routes.last()) return
		routes.forEach(::push)
	}

	fun pop(): Boolean {
		val top = stack.lastOrNull()
		if (detailDepth() > (top?.detailDepth ?: 0)) return popDetail()
		if (top == null) return false
		stack.removeAt(stack.lastIndex)
		return true
	}

	fun popFrom(entryId: Long): Boolean {
		val index = stack.indexOfFirst { it.id == entryId }
		if (index < 0) return false
		while (stack.size > index) {
			stack.removeAt(stack.lastIndex)
		}
		return true
	}

	fun clear() {
		stack.clear()
		clearDetails()
	}

	fun reset(vararg routes: YomiraRoute) {
		clear()
		routes.forEach(::push)
	}

	fun onDetailStackShrunk(depth: Int) {
		for (i in stack.indices) {
			val entry = stack[i]
			if (entry.detailDepth > depth) stack[i] = entry.copy(detailDepth = depth)
		}
	}
}

/**
 * Implemented by [org.koitharu.kotatsu.main.ui.MainActivity] so [org.koitharu.kotatsu.core.nav.AppRouter]
 * can push in-app Compose transitions directly inside MainActivity's overlay stack rather than
 * launching redundant opaque Activities when navigating within the main shell.
 */
interface YomiraInAppHost {
	fun hasActiveDetailsOverlay(): Boolean
	fun openDetailsInApp(manga: Manga)
	fun openDetailsInApp(mangaId: Long)
	fun openChaptersInApp(mangaId: Long? = null, defaultTab: Int = 0)
	fun openDownloadsInApp()
	fun openSourcesCatalogInApp(autoMigrate: Boolean = false)
	fun openSearchInApp(query: String, kind: SearchKind)
	fun openSettingsInApp(initialCategory: YomiraSettingsCategory? = null)
	fun openSettingsRouteInApp(vararg routes: YomiraRoute) = openSettingsInApp(null)
	fun openSourceSettingsInApp(source: MangaSource, sourceTitle: String) = Unit
}

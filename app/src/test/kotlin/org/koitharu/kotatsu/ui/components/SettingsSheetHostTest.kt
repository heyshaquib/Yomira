package org.koitharu.kotatsu.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koitharu.kotatsu.backup.local.ui.periodical.PeriodicalBackupSettingsFragment
import org.koitharu.kotatsu.scrobbling.bulk.BulkTrackFragment
import org.koitharu.kotatsu.settings.AppearanceSettingsFragment
import org.koitharu.kotatsu.settings.BackupSettingsFragment
import org.koitharu.kotatsu.settings.DownloadsSettingsFragment
import org.koitharu.kotatsu.settings.ProxySettingsFragment
import org.koitharu.kotatsu.settings.ReaderSettingsFragment
import org.koitharu.kotatsu.settings.ServicesSettingsFragment
import org.koitharu.kotatsu.settings.StorageAndNetworkSettingsFragment
import org.koitharu.kotatsu.settings.SuggestionsSettingsFragment
import org.koitharu.kotatsu.settings.about.AboutSettingsFragment
import org.koitharu.kotatsu.settings.about.LicensesFragment
import org.koitharu.kotatsu.settings.appearance.PreviewSettingsFragment
import org.koitharu.kotatsu.settings.developer.DeveloperToolsFragment
import org.koitharu.kotatsu.settings.nav.NavConfigFragment
import org.koitharu.kotatsu.settings.reader.ReaderBarSettingsFragment
import org.koitharu.kotatsu.settings.sources.ExtensionsSettingsFragment
import org.koitharu.kotatsu.settings.sources.migration.BrokenSourcesMigrationFragment
import org.koitharu.kotatsu.settings.tracker.TrackerSettingsFragment
import org.koitharu.kotatsu.settings.userdata.storage.DataCleanupSettingsFragment
import org.koitharu.kotatsu.sync.ui.SyncSettingsFragment
import org.koitharu.kotatsu.ui.navigation.RouteEntry
import org.koitharu.kotatsu.ui.navigation.SettingsSearchTarget
import org.koitharu.kotatsu.ui.navigation.YomiraRoute
import org.koitharu.kotatsu.ui.navigation.YomiraSettingsCategory
import org.koitharu.kotatsu.ui.navigation.YomiraSettingsChoiceKind
import org.koitharu.kotatsu.ui.navigation.isSettingsSheetContentRoute
import org.koitharu.kotatsu.ui.navigation.resolveSettingsSearchTarget

class SettingsSheetHostTest {

	@Test
	fun `partitionSettingsStack closed when Settings not present`() {
		val downloads = RouteEntry(1L, YomiraRoute.Downloads, 0)
		val result = partitionSettingsStack(
			entries = listOf(downloads),
			detailCount = 0,
			visibleEntry = downloads,
		)
		assertFalse(result.isOpen)
		assertTrue(result.sheetStack.isEmpty())
		assertEquals(downloads, result.underlayEntry)
		assertNull(result.underlayDetailIndex)
	}

	@Test
	fun `partitionSettingsStack captures Settings slice cleanly`() {
		val settings = RouteEntry(10L, YomiraRoute.Settings, 0)
		val section = RouteEntry(11L, YomiraRoute.SettingsSection(YomiraSettingsCategory.APPEARANCE), 0)
		val choice = RouteEntry(12L, YomiraRoute.SettingsChoice(YomiraSettingsChoiceKind.FONT), 0)
		val result = partitionSettingsStack(
			entries = listOf(settings, section, choice),
			detailCount = 0,
			visibleEntry = choice,
		)
		assertTrue(result.isOpen)
		assertEquals(listOf(settings, section, choice), result.sheetStack)
		assertNull(result.underlayEntry)
		assertNull(result.underlayDetailIndex)
	}

	@Test
	fun `partitionSettingsStack preserves route or detail underneath Settings`() {
		val sources = RouteEntry(1L, YomiraRoute.SourcesCatalog(false), 0)
		val settings = RouteEntry(2L, YomiraRoute.Settings, 0)
		val about = RouteEntry(3L, YomiraRoute.SettingsAbout, 0)
		val result = partitionSettingsStack(
			entries = listOf(sources, settings, about),
			detailCount = 0,
			visibleEntry = about,
		)
		assertTrue(result.isOpen)
		assertEquals(listOf(settings, about), result.sheetStack)
		assertEquals(sources, result.underlayEntry)
		assertNull(result.underlayDetailIndex)

		val settingsOverDetail = RouteEntry(4L, YomiraRoute.Settings, 1)
		val detailResult = partitionSettingsStack(
			entries = listOf(settingsOverDetail),
			detailCount = 1,
			visibleEntry = settingsOverDetail,
		)
		assertTrue(detailResult.isOpen)
		assertEquals(0, detailResult.underlayDetailIndex)
		assertNull(detailResult.underlayEntry)
	}

	@Test
	fun `partitionSettingsStack steps aside when Detail opens above Settings`() {
		val settings = RouteEntry(1L, YomiraRoute.Settings, 0)
		val detailResult = partitionSettingsStack(
			entries = listOf(settings),
			detailCount = 1,
			visibleEntry = null,
		)
		assertFalse(detailResult.isOpen)
	}

	@Test
	fun `predictiveBackPreview caps drop at 25 percent and clamps`() {
		assertEquals(1.0f, computePredictiveBackPreviewFraction(0f), 0.0001f)
		assertEquals(0.875f, computePredictiveBackPreviewFraction(0.5f), 0.0001f)
		assertEquals(0.75f, computePredictiveBackPreviewFraction(1.0f), 0.0001f)
		assertEquals(0.75f, computePredictiveBackPreviewFraction(2.0f), 0.0001f)
		assertEquals(1.0f, computePredictiveBackPreviewFraction(-0.5f), 0.0001f)
	}

	@Test
	fun `dragDismiss obeys downward threshold, upward fling cancel, and bounded velocity`() {
		assertTrue(
			shouldDismissSettingsDrag(
				dragOffsetPx = 300f,
				availableTravelPx = 1000f,
				velocityYPxPerSec = 100f,
				thresholdPx = 280f,
				velocityThresholdPx = 900f,
			),
		)
		assertTrue(
			shouldDismissSettingsDrag(
				dragOffsetPx = 40f,
				availableTravelPx = 1000f,
				velocityYPxPerSec = 1200f,
				thresholdPx = 280f,
				velocityThresholdPx = 900f,
			),
		)
		assertFalse(
			shouldDismissSettingsDrag(
				dragOffsetPx = 500f,
				availableTravelPx = 1000f,
				velocityYPxPerSec = -800f,
				thresholdPx = 280f,
				velocityThresholdPx = 900f,
			),
		)

		val v = computeDismissInitialVelocity(
			velocityYPxPerSec = 5000f,
			availableTravelPx = 1000f,
			startOpenFraction = 0.8f,
			pace = 1.0f,
		)
		assertTrue(v < 0f)
	}

	@Test
	fun `all settings categories and nested subroutes stay inside sheet partition`() {
		val nestedRoutes = listOf(
			YomiraRoute.SettingsAbout,
			YomiraRoute.SettingsDetailsAppearance,
			YomiraRoute.SettingsNavConfig,
			YomiraRoute.SettingsReaderBar,
			YomiraRoute.SettingsDataCleanup,
			YomiraRoute.SettingsProxy,
			YomiraRoute.SettingsPeriodicalBackup,
			YomiraRoute.SettingsSuggestions,
			YomiraRoute.SettingsBulkTrack,
			YomiraRoute.SettingsBrokenSourcesMigration,
			YomiraRoute.SettingsSourceMangaList(listOf("SRC"), "Source"),
			YomiraRoute.SettingsSourceConfig("SRC", "Source"),
			YomiraRoute.SettingsLicenses,
			YomiraRoute.SettingsDeveloperTools,
			YomiraRoute.SettingsDirectories,
			YomiraRoute.SettingsExtensionStores,
		) + YomiraSettingsCategory.entries.map { YomiraRoute.SettingsSection(it) }

		val root = RouteEntry(1L, YomiraRoute.Settings, 0)
		nestedRoutes.forEachIndexed { index, route ->
			assertTrue("${route::class.simpleName} must stay inside SettingsSheetHost", route.isSettingsSheetContentRoute())
			val entry = RouteEntry(index + 2L, route, 0)
			val result = partitionSettingsStack(
				entries = listOf(root, entry),
				detailCount = 0,
				visibleEntry = entry,
			)
			assertTrue("Settings sheet should stay open for $route", result.isOpen)
			assertEquals(listOf(root, entry), result.sheetStack)
		}
	}

	@Test
	fun `settings search resolves every category and subpage inside sheet`() {
		val cases = listOf(
			Triple("sync_sign_in", SyncSettingsFragment::class.java, YomiraRoute.SettingsSection(YomiraSettingsCategory.SYNC)),
			Triple("theme", AppearanceSettingsFragment::class.java, YomiraRoute.SettingsSection(YomiraSettingsCategory.APPEARANCE)),
			Triple("details_ui", PreviewSettingsFragment::class.java, YomiraRoute.SettingsDetailsAppearance),
			Triple("nav_main", NavConfigFragment::class.java, YomiraRoute.SettingsNavConfig),
			Triple("extension_stores", ExtensionsSettingsFragment::class.java, YomiraRoute.SettingsExtensionStores),
			Triple("migrate_broken_sources", ExtensionsSettingsFragment::class.java, YomiraRoute.SettingsBrokenSourcesMigration),
			Triple("reader_mode", ReaderSettingsFragment::class.java, YomiraRoute.SettingsSection(YomiraSettingsCategory.READER)),
			Triple("reader_controls", ReaderBarSettingsFragment::class.java, YomiraRoute.SettingsReaderBar),
			Triple("doh", StorageAndNetworkSettingsFragment::class.java, YomiraRoute.SettingsSection(YomiraSettingsCategory.STORAGE_NETWORK)),
			Triple("data_removal", DataCleanupSettingsFragment::class.java, YomiraRoute.SettingsDataCleanup),
			Triple("proxy", ProxySettingsFragment::class.java, YomiraRoute.SettingsProxy),
			Triple("downloads_format", DownloadsSettingsFragment::class.java, YomiraRoute.SettingsSection(YomiraSettingsCategory.DOWNLOADS)),
			Triple("create_backup", BackupSettingsFragment::class.java, YomiraRoute.SettingsSection(YomiraSettingsCategory.BACKUP_RESTORE)),
			Triple("backup_periodical_enabled", PeriodicalBackupSettingsFragment::class.java, YomiraRoute.SettingsPeriodicalBackup),
			Triple("tracker_enabled", TrackerSettingsFragment::class.java, YomiraRoute.SettingsSection(YomiraSettingsCategory.TRACKER)),
			Triple("anilist", ServicesSettingsFragment::class.java, YomiraRoute.SettingsSection(YomiraSettingsCategory.SERVICES)),
			Triple("suggestions_enable", SuggestionsSettingsFragment::class.java, YomiraRoute.SettingsSuggestions),
			Triple("bulk_track", BulkTrackFragment::class.java, YomiraRoute.SettingsBulkTrack),
			Triple("about_licenses", AboutSettingsFragment::class.java, YomiraRoute.SettingsLicenses),
			Triple("developer_testing_tools", AboutSettingsFragment::class.java, YomiraRoute.SettingsDeveloperTools),
			Triple("licenses", LicensesFragment::class.java, YomiraRoute.SettingsLicenses),
			Triple("dev_tools", DeveloperToolsFragment::class.java, YomiraRoute.SettingsDeveloperTools),
		)

		cases.forEach { (key, fragmentClass, expectedLeaf) ->
			val target = resolveSettingsSearchTarget(key, fragmentClass)
			assertTrue("Expected in-sheet navigation for $key", target is SettingsSearchTarget.InSheet)
			val routes = (target as SettingsSearchTarget.InSheet).routes
			assertEquals(expectedLeaf, routes.last())
			assertTrue(routes.all { it.isSettingsSheetContentRoute() })
		}

		assertEquals(
			SettingsSearchTarget.OpenSourcesCatalog,
			resolveSettingsSearchTarget("sources_catalog", ExtensionsSettingsFragment::class.java),
		)
	}
}

package org.koitharu.kotatsu.ui.navigation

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

sealed interface SettingsSearchTarget {
	data class InSheet(val routes: List<YomiraRoute>) : SettingsSearchTarget
	data object OpenSourcesCatalog : SettingsSearchTarget
	data object OpenExtensionStores : SettingsSearchTarget
}

fun resolveSettingsSearchTarget(
	key: String,
	fragmentClass: Class<*>,
): SettingsSearchTarget = when (fragmentClass) {
	SyncSettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(YomiraRoute.SettingsSection(YomiraSettingsCategory.SYNC)),
	)

	AppearanceSettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(YomiraRoute.SettingsSection(YomiraSettingsCategory.APPEARANCE)),
	)

	PreviewSettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(
			YomiraRoute.SettingsSection(YomiraSettingsCategory.APPEARANCE),
			YomiraRoute.SettingsDetailsAppearance,
		),
	)

	NavConfigFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(
			YomiraRoute.SettingsSection(YomiraSettingsCategory.APPEARANCE),
			YomiraRoute.SettingsNavConfig,
		),
	)

	ExtensionsSettingsFragment::class.java -> when (key) {
		"sources_catalog" -> SettingsSearchTarget.OpenSourcesCatalog
		"extension_stores" -> SettingsSearchTarget.InSheet(
			listOf(
				YomiraRoute.SettingsSection(YomiraSettingsCategory.EXTENSIONS),
				YomiraRoute.SettingsExtensionStores,
			),
		)
		"migrate_broken_sources" -> SettingsSearchTarget.InSheet(
			listOf(
				YomiraRoute.SettingsSection(YomiraSettingsCategory.EXTENSIONS),
				YomiraRoute.SettingsBrokenSourcesMigration,
			),
		)

		else -> SettingsSearchTarget.InSheet(
			listOf(YomiraRoute.SettingsSection(YomiraSettingsCategory.EXTENSIONS)),
		)
	}

	BrokenSourcesMigrationFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(
			YomiraRoute.SettingsSection(YomiraSettingsCategory.EXTENSIONS),
			YomiraRoute.SettingsBrokenSourcesMigration,
		),
	)

	ReaderSettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(YomiraRoute.SettingsSection(YomiraSettingsCategory.READER)),
	)

	ReaderBarSettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(
			YomiraRoute.SettingsSection(YomiraSettingsCategory.READER),
			YomiraRoute.SettingsReaderBar,
		),
	)

	StorageAndNetworkSettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(YomiraRoute.SettingsSection(YomiraSettingsCategory.STORAGE_NETWORK)),
	)

	DataCleanupSettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(
			YomiraRoute.SettingsSection(YomiraSettingsCategory.STORAGE_NETWORK),
			YomiraRoute.SettingsDataCleanup,
		),
	)

	ProxySettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(
			YomiraRoute.SettingsSection(YomiraSettingsCategory.STORAGE_NETWORK),
			YomiraRoute.SettingsProxy,
		),
	)

	DownloadsSettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(YomiraRoute.SettingsSection(YomiraSettingsCategory.DOWNLOADS)),
	)

	BackupSettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(YomiraRoute.SettingsSection(YomiraSettingsCategory.BACKUP_RESTORE)),
	)

	PeriodicalBackupSettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(
			YomiraRoute.SettingsSection(YomiraSettingsCategory.BACKUP_RESTORE),
			YomiraRoute.SettingsPeriodicalBackup,
		),
	)

	TrackerSettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(YomiraRoute.SettingsSection(YomiraSettingsCategory.TRACKER)),
	)

	ServicesSettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(YomiraRoute.SettingsSection(YomiraSettingsCategory.SERVICES)),
	)

	SuggestionsSettingsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(
			YomiraRoute.SettingsSection(YomiraSettingsCategory.SERVICES),
			YomiraRoute.SettingsSuggestions,
		),
	)

	BulkTrackFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(
			YomiraRoute.SettingsSection(YomiraSettingsCategory.SERVICES),
			YomiraRoute.SettingsBulkTrack,
		),
	)

	AboutSettingsFragment::class.java -> when (key) {
		"about_licenses" -> SettingsSearchTarget.InSheet(
			listOf(
				YomiraRoute.SettingsSection(YomiraSettingsCategory.ABOUT),
				YomiraRoute.SettingsLicenses,
			),
		)

		"developer_testing_tools" -> SettingsSearchTarget.InSheet(
			listOf(
				YomiraRoute.SettingsSection(YomiraSettingsCategory.ABOUT),
				YomiraRoute.SettingsDeveloperTools,
			),
		)

		else -> SettingsSearchTarget.InSheet(
			listOf(YomiraRoute.SettingsSection(YomiraSettingsCategory.ABOUT)),
		)
	}

	LicensesFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(
			YomiraRoute.SettingsSection(YomiraSettingsCategory.ABOUT),
			YomiraRoute.SettingsLicenses,
		),
	)

	DeveloperToolsFragment::class.java -> SettingsSearchTarget.InSheet(
		listOf(
			YomiraRoute.SettingsSection(YomiraSettingsCategory.ABOUT),
			YomiraRoute.SettingsDeveloperTools,
		),
	)

	else -> SettingsSearchTarget.InSheet(listOf(YomiraRoute.Settings))
}

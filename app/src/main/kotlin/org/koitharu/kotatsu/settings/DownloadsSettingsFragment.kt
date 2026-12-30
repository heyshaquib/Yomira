package org.koitharu.kotatsu.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.viewModels
import androidx.lifecycle.compose.LifecycleResumeEffect
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.StateFlow
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.nav.router
import org.koitharu.kotatsu.core.os.requestIgnoreDoze
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.prefs.DownloadFormat
import org.koitharu.kotatsu.core.prefs.TriStateOption
import org.koitharu.kotatsu.core.util.ext.getQuantityStringSafe
import org.koitharu.kotatsu.parsers.util.names
import org.koitharu.kotatsu.settings.DownloadsSettingsViewModel.MigrationChoice
import org.koitharu.kotatsu.settings.compose.ActionSettingsItem
import org.koitharu.kotatsu.settings.compose.BaseComposeSettingsFragment
import org.koitharu.kotatsu.settings.compose.ConfirmDialog
import org.koitharu.kotatsu.settings.compose.YomiraTheme
import org.koitharu.kotatsu.settings.compose.ListSettingsItem
import org.koitharu.kotatsu.settings.compose.PlainInfoSettingsItem
import org.koitharu.kotatsu.settings.compose.SettingsGroup
import org.koitharu.kotatsu.settings.compose.SettingsScaffold
import org.koitharu.kotatsu.settings.compose.SwitchSettingsItem
import org.koitharu.kotatsu.settings.compose.rememberBooleanPref
import org.koitharu.kotatsu.settings.compose.rememberSettingsMessagePresenter
import org.koitharu.kotatsu.settings.compose.rememberSettingsViewModel
import org.koitharu.kotatsu.settings.compose.rememberStringPref

@AndroidEntryPoint
class DownloadsSettingsFragment : BaseComposeSettingsFragment(R.string.downloads) {

	private val viewModel by viewModels<DownloadsSettingsViewModel>()

	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?,
	): View = ComposeView(requireContext()).apply {
		setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
		setContent {
			YomiraTheme {
				DownloadsSettingsRoute(
					onPickLocalManga = { router.openDirectoriesSettings() },
					onPickLocalStorage = { router.showDirectorySelectDialog() },
					viewModel = viewModel,
				)
			}
		}
	}
}

@Composable
fun DownloadsSettingsRoute(
	onPickLocalManga: () -> Unit,
	onPickLocalStorage: () -> Unit,
	viewModel: DownloadsSettingsViewModel = rememberSettingsViewModel(),
) {
	val context = LocalContext.current
	val presenter = rememberSettingsMessagePresenter()
	val migrationPrompt by viewModel.migrationPrompt.collectAsState()

	val pickTreeLauncher = rememberLauncherForActivityResult(
		ActivityResultContracts.OpenDocumentTree(),
	) { uri ->
		if (uri != null) {
			viewModel.onDirectoryPicked(uri)
		}
	}

	val dozeLauncher = rememberLauncherForActivityResult(
		ActivityResultContracts.StartActivityForResult(),
	) {
		viewModel.refreshDozeAvailability()
	}

	LifecycleResumeEffect(viewModel) {
		viewModel.refreshDozeAvailability()
		onPauseOrDispose { }
	}

	DownloadsScreen(
		storageSummary = viewModel.storageSummary,
		directoryCount = viewModel.directoryCount,
		pagesDirSummary = viewModel.pagesDirSummary,
		dozeAvailable = viewModel.dozeAvailable,
		onPickLocalManga = onPickLocalManga,
		onPickLocalStorage = onPickLocalStorage,
		onMeteredChanged = viewModel::updateDownloadsConstraints,
		onPickPagesDir = {
			runCatching {
				pickTreeLauncher.launch(viewModel.getPagesSaveDirUri())
			}.onFailure {
				presenter.show(R.string.operation_not_supported)
			}
		},
		onIgnoreDoze = {
			if (!context.requestIgnoreDoze(dozeLauncher)) {
				presenter.show(R.string.operation_not_supported)
			}
		},
		onRebuildDownloadsIndex = viewModel::rebuildDownloadsIndex,
	)

	migrationPrompt?.let { prompt ->
		ConfirmDialog(
			title = stringResource(R.string.rebuild_source_mismatch_title),
			message = stringResource(
				R.string.rebuild_source_mismatch_message,
				prompt.mangaTitle,
				prompt.localSource,
				prompt.favoriteSource,
			),
			confirmLabel = stringResource(R.string.rebuild_migrate_to, prompt.localSource),
			dismissLabel = stringResource(R.string.rebuild_keep_on, prompt.favoriteSource),
			icon = R.drawable.ic_migrate,
			onConfirm = { viewModel.resolveMigrationPrompt(MigrationChoice.MIGRATE) },
			onDismiss = { viewModel.resolveMigrationPrompt(MigrationChoice.KEEP) },
		)
	}
}

@Composable
private fun DownloadsScreen(
	storageSummary: StateFlow<String?>,
	directoryCount: StateFlow<Int>,
	pagesDirSummary: StateFlow<String?>,
	dozeAvailable: StateFlow<Boolean>,
	onPickLocalManga: () -> Unit,
	onPickLocalStorage: () -> Unit,
	onMeteredChanged: () -> Unit,
	onPickPagesDir: () -> Unit,
	onIgnoreDoze: () -> Unit,
	onRebuildDownloadsIndex: () -> Unit,
) {
	val ctx = LocalContext.current
	val storage by storageSummary.collectAsState()
	val dirCount by directoryCount.collectAsState()
	val pagesDir by pagesDirSummary.collectAsState()
	val showDoze by dozeAvailable.collectAsState()
	val downloadFormats = remember {
		ctx.resources.getStringArray(R.array.download_formats).toList()
	}
	val downloadFormatValues = remember { DownloadFormat.entries.names().toList() }
	val meteredOptions = remember {
		ctx.resources.getStringArray(R.array.metered_network_options).toList()
	}
	val meteredOptionValues = remember { TriStateOption.entries.names().toList() }

	var downloadFormat by rememberStringPref(
		AppSettings.KEY_DOWNLOADS_FORMAT,
		DownloadFormat.AUTOMATIC.name,
	)
	var metered by rememberStringPref(
		AppSettings.KEY_DOWNLOADS_METERED_NETWORK,
		TriStateOption.ASK.name,
	)
	var pagesDirAsk by rememberBooleanPref(AppSettings.KEY_PAGES_SAVE_ASK, true)

	LaunchedEffect(metered) { onMeteredChanged() }

	SettingsScaffold {
		item {
			SettingsGroup(title = "General") {
				item { pos ->
					ActionSettingsItem(
						title = stringResource(R.string.local_manga_directories),
						subtitle = ctx.resources.getQuantityStringSafe(R.plurals.items, dirCount, dirCount),
						icon = R.drawable.ic_folder_file,
						
						shape = pos.shape,
						onClick = onPickLocalManga,
					)
				}
				item { pos ->
					ActionSettingsItem(
						title = stringResource(R.string.manga_save_location),
						subtitle = storage,
						icon = R.drawable.ic_storage,
						
						shape = pos.shape,
						onClick = onPickLocalStorage,
					)
				}
				item { pos ->
					ListSettingsItem(
						title = stringResource(R.string.preferred_download_format),
						entries = downloadFormats,
						entryValues = downloadFormatValues,
						selectedValue = downloadFormat,
						onValueChange = { downloadFormat = it },
						icon = R.drawable.ic_file_zip,
						
						shape = pos.shape,
					)
				}
				item { pos ->
					ListSettingsItem(
						title = stringResource(R.string.download_over_cellular),
						entries = meteredOptions,
						entryValues = meteredOptionValues,
						selectedValue = metered,
						onValueChange = { metered = it },
						icon = R.drawable.ic_network_cellular,
						
						shape = pos.shape,
					)
				}
				item { pos ->
					ActionSettingsItem(
						title = stringResource(R.string.rebuild_downloads_index),
						subtitle = stringResource(R.string.rebuild_downloads_index_summary),
						icon = R.drawable.ic_sync,
						shape = pos.shape,
						onClick = onRebuildDownloadsIndex,
					)
				}
				if (showDoze) {
					item { pos ->
						ActionSettingsItem(
							title = stringResource(R.string.disable_battery_optimization),
							subtitle = stringResource(R.string.disable_battery_optimization_summary_downloads),
							icon = R.drawable.ic_battery_outline,
							
							shape = pos.shape,
							onClick = onIgnoreDoze,
						)
					}
				}
			}
		}
		item {
			PlainInfoSettingsItem(
				text = stringResource(R.string.downloads_settings_info),
				icon = R.drawable.ic_info_outline,
			)
		}
		item { Spacer(Modifier.height(8.dp).fillMaxWidth()) }
		item {
			SettingsGroup(title = stringResource(R.string.pages_saving)) {
				item { pos ->
					ActionSettingsItem(
						title = stringResource(R.string.default_page_save_dir),
						subtitle = pagesDir ?: stringResource(androidx.preference.R.string.not_set),
						icon = R.drawable.ic_save,
						
						shape = pos.shape,
						onClick = onPickPagesDir,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.ask_for_dest_dir_every_time),
						checked = pagesDirAsk,
						onCheckedChange = { pagesDirAsk = it },
						icon = R.drawable.ic_alert_outline,
						
						shape = pos.shape,
					)
				}
			}
		}
		item { Spacer(Modifier.height(24.dp).fillMaxWidth()) }
	}
}

package org.koitharu.kotatsu.settings

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.viewModels
import dagger.hilt.android.AndroidEntryPoint
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.backup.MihonBackupExporter
import org.koitharu.kotatsu.backup.local.domain.BackupUtils
import org.koitharu.kotatsu.backup.local.ui.backup.BackupService
import org.koitharu.kotatsu.backup.local.ui.periodical.PeriodicalBackupSettingsFragment
import org.koitharu.kotatsu.backup.local.ui.restore.RestoreDialogFragment
import org.koitharu.kotatsu.core.util.ext.findActivity
import org.koitharu.kotatsu.kotatsumigration.domain.MigrationState
import org.koitharu.kotatsu.kotatsumigration.ui.YomiraMigrationService
import org.koitharu.kotatsu.kotatsumigration.ui.showExtensionInstallPromptDialog
import org.koitharu.kotatsu.kotatsumigration.ui.showKotatsuMigrationCompleteDialog
import org.koitharu.kotatsu.settings.compose.ActionSettingsItem
import org.koitharu.kotatsu.settings.compose.BaseComposeSettingsFragment
import org.koitharu.kotatsu.settings.compose.ConfirmDialog
import org.koitharu.kotatsu.settings.compose.YomiraTheme
import org.koitharu.kotatsu.settings.compose.NavigationSettingsItem
import org.koitharu.kotatsu.settings.compose.SettingsGroup
import org.koitharu.kotatsu.settings.compose.SettingsScaffold
import org.koitharu.kotatsu.settings.compose.rememberSettingsViewModel

@AndroidEntryPoint
class BackupSettingsFragment : BaseComposeSettingsFragment(R.string.backup_restore) {

	private val viewModel by viewModels<BackupSettingsViewModel>()

	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?,
	): View = ComposeView(requireContext()).apply {
		setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
		setContent {
			YomiraTheme {
				BackupSettingsRoute(
					onOpenPeriodic = {
						(activity as? SettingsActivity)?.openFragment(
							PeriodicalBackupSettingsFragment::class.java,
							null,
							isFromRoot = false,
						)
					},
					viewModel = viewModel,
				)
			}
		}
	}
}

@Composable
fun BackupSettingsRoute(
	onOpenPeriodic: () -> Unit,
	viewModel: BackupSettingsViewModel = rememberSettingsViewModel(),
) {
	val context = LocalContext.current
	val hostActivity = remember(context) { context.findActivity() as? FragmentActivity }
	var confirmMigrate by remember { mutableStateOf(false) }

	val restoreMihonBackupLauncher = rememberLauncherForActivityResult(
		ActivityResultContracts.OpenDocument(),
	) { uri ->
		if (uri != null) {
			viewModel.runMihonRestoreJob(uri)
		}
	}

	val createLocalBackupLauncher = rememberLauncherForActivityResult(
		ActivityResultContracts.CreateDocument(BackupUtils.MIME_TYPE),
	) { uri ->
		if (uri != null && BackupService.start(context, uri)) {
			Toast.makeText(context, R.string.creating_backup, Toast.LENGTH_SHORT).show()
		}
	}

	val exportMihonBackupLauncher = rememberLauncherForActivityResult(
		ActivityResultContracts.CreateDocument(MihonBackupExporter.MIME_TYPE),
	) { uri ->
		if (uri != null) {
			viewModel.runMihonExportJob(uri)
		}
	}

	val restoreLocalBackupLauncher = rememberLauncherForActivityResult(
		ActivityResultContracts.OpenDocument(),
	) { uri ->
		val fm = hostActivity?.supportFragmentManager
		if (uri != null && fm != null) {
			RestoreDialogFragment.show(fm, uri)
		}
	}

	LaunchedEffect(viewModel, context) {
		viewModel.migrationManager.onStarted.collect { event ->
			event?.consume {
				Toast.makeText(context, R.string.Yomira_migration_started, Toast.LENGTH_SHORT).show()
			}
		}
	}
	LaunchedEffect(viewModel, hostActivity) {
		val dialogCtx = hostActivity ?: context
		viewModel.migrationManager.onCompleted.collect { event ->
			event?.consume { summary ->
				dialogCtx.showKotatsuMigrationCompleteDialog(summary)
			}
		}
	}
	LaunchedEffect(viewModel, hostActivity) {
		val dialogCtx = hostActivity ?: context
		viewModel.onMihonMissingSources.collect { event ->
			event?.consume { missing ->
				dialogCtx.showExtensionInstallPromptDialog(missing)
			}
		}
	}

	val migrationState by viewModel.migrationManager.state.collectAsState()
	val migrationSubtitle = when (val s = migrationState) {
		is MigrationState.Running -> stringResource(
			R.string.Yomira_migration_progress,
			s.done,
			s.total,
		)

		is MigrationState.Finished -> stringResource(
			R.string.Yomira_migration_result,
			s.summary.converted,
			s.summary.total,
		)

		MigrationState.Idle -> stringResource(R.string.migrate_from_Yomira_summary)
	}

	BackupScreen(
		onCreateBackup = {
			createLocalBackupLauncher.launch(
				BackupUtils.generateFileName(context),
			)
		},
		onRestoreLocal = {
			restoreLocalBackupLauncher.launch(
				arrayOf(BackupUtils.MIME_TYPE, "application/*", "*/*"),
			)
		},
		onOpenPeriodic = onOpenPeriodic,
		onRestoreFromTachiyomi = {
			restoreMihonBackupLauncher.launch(arrayOf("application/*", "*/*"))
		},
		migrationSubtitle = migrationSubtitle,
		onMigrateFromKotatsu = {
			if (viewModel.migrationManager.isRunning) {
				Toast.makeText(context, R.string.Yomira_migration_running, Toast.LENGTH_SHORT).show()
			} else {
				confirmMigrate = true
			}
		},
		onExportToMihon = {
			exportMihonBackupLauncher.launch(MihonBackupExporter.generateFileName())
		},
	)

	if (confirmMigrate) {
		ConfirmDialog(
			title = stringResource(R.string.migrate_from_Yomira),
			message = stringResource(R.string.migrate_from_Yomira_confirm),
			confirmLabel = stringResource(R.string.migrate_from_Yomira),
			icon = R.drawable.ic_migrate,
			onConfirm = {
				if (YomiraMigrationService.start(context)) {
					Toast.makeText(context, R.string.Yomira_migration_running, Toast.LENGTH_SHORT).show()
				}
			},
			onDismiss = { confirmMigrate = false },
		)
	}
}

@Composable
private fun BackupScreen(
	onCreateBackup: () -> Unit,
	onRestoreLocal: () -> Unit,
	onOpenPeriodic: () -> Unit,
	onRestoreFromTachiyomi: () -> Unit,
	migrationSubtitle: String,
	onMigrateFromKotatsu: () -> Unit,
	onExportToMihon: () -> Unit,
) {
	SettingsScaffold {
		item {
			SettingsGroup(title = stringResource(R.string.backup_restore)) {
				item { pos ->
					ActionSettingsItem(
						title = stringResource(R.string.create_backup),
						subtitle = stringResource(R.string.create_backup_summary),
						icon = R.drawable.ic_save,
						
						shape = pos.shape,
						onClick = onCreateBackup,
					)
				}
				item { pos ->
					ActionSettingsItem(
						title = stringResource(R.string.restore_backup),
						subtitle = stringResource(R.string.restore_summary),
						icon = R.drawable.ic_revert,
						
						shape = pos.shape,
						onClick = onRestoreLocal,
					)
				}
				item { pos ->
					NavigationSettingsItem(
						title = stringResource(R.string.periodic_backups),
						subtitle = stringResource(R.string.periodic_backups_summary),
						icon = R.drawable.ic_backup_restore,
						
						shape = pos.shape,
						onClick = onOpenPeriodic,
					)
				}
			}
		}
		item { Spacer(Modifier.height(8.dp).fillMaxWidth()) }
		item {
			SettingsGroup(title = stringResource(R.string.other_apps)) {
				item { pos ->
					ActionSettingsItem(
						title = stringResource(R.string.restore_from_tachiyomi),
						subtitle = stringResource(R.string.restore_tachiyomi_summary),
						icon = R.drawable.ic_revert,

						shape = pos.shape,
						onClick = onRestoreFromTachiyomi,
					)
				}
				item { pos ->
					ActionSettingsItem(
						title = stringResource(R.string.migrate_from_Yomira),
						subtitle = migrationSubtitle,
						icon = R.drawable.ic_backup_restore,

						shape = pos.shape,
						onClick = onMigrateFromKotatsu,
					)
				}
				item { pos ->
					ActionSettingsItem(
						title = stringResource(R.string.export_to_mihon),
						subtitle = stringResource(R.string.export_to_mihon_summary),
						icon = R.drawable.ic_upload_file,

						shape = pos.shape,
						onClick = onExportToMihon,
					)
				}
			}
		}
		item { Spacer(Modifier.height(24.dp).fillMaxWidth()) }
	}
}

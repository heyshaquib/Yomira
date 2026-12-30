package org.koitharu.kotatsu.settings

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.launch
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.backup.MihonBackupExporter
import org.koitharu.kotatsu.backup.MihonBackupManager
import org.koitharu.kotatsu.backup.MihonBackupManager.Options
import org.koitharu.kotatsu.backup.MihonBackupManager.RestoreReport
import org.koitharu.kotatsu.core.ui.BaseViewModel
import org.koitharu.kotatsu.core.util.ext.MutableEventFlow
import org.koitharu.kotatsu.core.util.ext.call
import org.koitharu.kotatsu.core.util.ext.checkNotificationPermission
import org.koitharu.kotatsu.core.util.ext.getDisplayMessage
import org.koitharu.kotatsu.kotatsumigration.domain.KotatsuMigrationManager
import javax.inject.Inject

@HiltViewModel
class BackupSettingsViewModel @Inject constructor(
	@ApplicationContext private val appContext: Context,
	private val backupManager: MihonBackupManager,
	val migrationManager: KotatsuMigrationManager,
	private val mihonExporter: MihonBackupExporter,
) : BaseViewModel() {

	val onMihonMissingSources = MutableEventFlow<List<String>>()

	fun runMihonExportJob(uri: Uri) {
		viewModelScope.launch {
			val message = runCatching {
				mihonExporter.export(uri)
			}.fold(
				onSuccess = { report ->
					if (report.skippedCount > 0) {
						appContext.getString(R.string.export_to_mihon_done_partial, report.exportedCount, report.skippedCount)
					} else {
						appContext.getString(R.string.export_to_mihon_done, report.exportedCount)
					}
				},
				onFailure = { it.getDisplayMessage(appContext.resources) },
			)
			Toast.makeText(appContext, message, Toast.LENGTH_LONG).show()
		}
	}

	fun runMihonRestoreJob(uri: Uri, options: Options = Options()) {
		viewModelScope.launch {
			var restoreReport: RestoreReport? = null
			val result = runCatching {
				restoreReport = backupManager.restoreBackup(uri, options)
			}
			val message = result.fold(
				onSuccess = { appContext.getString(R.string.data_restored_success) },
				onFailure = { it.getDisplayMessage(appContext.resources) },
			)
			Toast.makeText(appContext, message, Toast.LENGTH_LONG).show()
			if (result.isSuccess) {
				restoreReport?.let {
					if (it.missingSources.isNotEmpty()) {
						onMihonMissingSources.call(it.missingSources)
					}
					showRestoreNotification(it)
				}
			}
		}
	}

	private fun showRestoreNotification(report: RestoreReport) {
		val manager = NotificationManagerCompat.from(appContext)
		val channel = NotificationChannelCompat.Builder(
			RESTORE_CHANNEL_ID,
			NotificationManagerCompat.IMPORTANCE_DEFAULT,
		)
			.setName(appContext.getString(R.string.backup_restore))
			.setShowBadge(false)
			.build()
		manager.createNotificationChannel(channel)
		if (!appContext.checkNotificationPermission(RESTORE_CHANNEL_ID)) return

		val details = buildString {
			append(appContext.getString(R.string.restore_report_restored_simple, report.restoredMangaCount))
			if (report.missingSources.isNotEmpty()) {
				append('\n')
				append(report.missingSources.joinToString())
			}
		}
		val notification = NotificationCompat.Builder(appContext, RESTORE_CHANNEL_ID)
			.setSmallIcon(R.drawable.general_notification)
			.setContentTitle(appContext.getString(R.string.data_restored_success))
			.setContentText(details)
			.setStyle(NotificationCompat.BigTextStyle().bigText(details))
			.setAutoCancel(true)
			.setPriority(NotificationCompat.PRIORITY_DEFAULT)
			.setSilent(true)
			.build()
		manager.notify(RESTORE_NOTIFICATION_ID, notification)
	}

	private companion object {
		private const val RESTORE_CHANNEL_ID = "backup_restore"
		private const val RESTORE_NOTIFICATION_ID = 7002
	}
}

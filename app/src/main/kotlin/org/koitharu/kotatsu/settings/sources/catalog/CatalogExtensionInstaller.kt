package org.koitharu.kotatsu.settings.sources.catalog

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.koitharu.kotatsu.BuildConfig
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.network.BaseHttpClient
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.ui.dialog.showConfirmDialog
import org.koitharu.kotatsu.core.util.ext.downloadTo
import org.koitharu.kotatsu.extensions.install.ExtensionUpdateWorker
import org.koitharu.kotatsu.extensions.install.SessionInstaller
import org.koitharu.kotatsu.extensions.install.ShizukuExtensionInstaller
import org.koitharu.kotatsu.lnreader.LnPluginManager
import org.koitharu.kotatsu.mihon.MihonExtensionLoader
import java.io.File
import java.io.IOException
import javax.inject.Inject

/** Prefix of the extension apks cached in [android.content.Context.getCacheDir] while installing. */
internal const val EXTENSION_APK_PREFIX = "extension_"

/**
 * Coordinates APK extension downloads, verification, sandbox/Shizuku/session/system installs,
 * LNReader JS plugin installs, and uninstalls for any host [ComponentActivity].
 *
 * Register at [ComponentActivity] construction time so [ActivityResultContracts] launchers are
 * unconditionally created before [androidx.lifecycle.Lifecycle.State.STARTED].
 */
class CatalogExtensionInstaller(
	private val activity: ComponentActivity,
	private val depsProvider: () -> Dependencies,
) {

	class Dependencies @Inject constructor(
		val settings: AppSettings,
		val shizukuInstaller: ShizukuExtensionInstaller,
		val sessionInstaller: SessionInstaller,
		val extensionUpdateScheduler: ExtensionUpdateWorker.Scheduler,
		val storeManager: ExtensionStoreManager,
		val lnPluginManager: LnPluginManager,
		@BaseHttpClient val httpClient: OkHttpClient,
	)

	private val deps: Dependencies
		get() = depsProvider()

	private var activeViewModel: SourcesCatalogViewModel? = null
	private var activeAbortCallback: (() -> Unit)? = null

	private val pendingInstallQueue = ArrayDeque<SourcesCatalogViewModel.InstallRequest>()
	private val pendingDownloadedInstalls = ArrayDeque<Long>()
	private val downloadRequestsById = HashMap<Long, PendingDownload>()
	private var nextDownloadId = 1L
	private var activeInstallerPackage: String? = null
	private var activeInstallerFileName: String? = null
	private var activeInstallerDownloadId = 0L
	private var activeInstallerStoreId: String? = null
	private var activeInstallerMode: ExtensionInstallMode? = null
	private var isInstallerActive = false
	private var pendingUninstallPackage: String? = null
	private var pendingReplacementDownloadId: Long? = null

	private val installPermissionLauncher =
		activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
			if (!canInstallPackages()) {
				Toast.makeText(
					activity,
					R.string.extension_install_permission_required_message,
					Toast.LENGTH_LONG,
				).show()
				activeAbortCallback?.invoke()
				return@registerForActivityResult
			}
			processInstallQueue()
			processDownloadedInstallerQueue()
		}

	private val packageInstallerLauncher =
		activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
			finishActiveInstaller(refresh = true, installSucceeded = result.resultCode == Activity.RESULT_OK)
			processDownloadedInstallerQueue()
		}

	private val uninstallLauncher =
		activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
			val replacementDownloadId = pendingReplacementDownloadId
			pendingReplacementDownloadId = null
			if (replacementDownloadId != null) {
				val pending = downloadRequestsById[replacementDownloadId]
				val isRemoved = pending?.packageName?.let { pkg ->
					runCatching { activity.packageManager.getPackageInfo(pkg, 0) }.isFailure
				} == true
				if (isRemoved) {
					downloadRequestsById[replacementDownloadId] = pending.copy(systemRemovalCompleted = true)
					pendingDownloadedInstalls.addFirst(replacementDownloadId)
				} else {
					activeViewModel?.clearExtensionInProgress(pending?.packageName)
					removeDownloadedApk(pending?.fileName)
					downloadRequestsById.remove(replacementDownloadId)
				}
				processDownloadedInstallerQueue()
				return@registerForActivityResult
			}
			val pkg = pendingUninstallPackage
			pendingUninstallPackage = null
			val stillInstalled = pkg != null &&
				runCatching { activity.packageManager.getPackageInfo(pkg, 0) }.isSuccess
			if (!stillInstalled && pkg != null) {
				deps.storeManager.removeOwner(ExtensionInstallMode.SYSTEM, pkg)
			}
			activeViewModel?.clearExtensionInProgress(pkg)
			activeViewModel?.refresh()
		}

	fun bind(viewModel: SourcesCatalogViewModel, onAbortCatalog: () -> Unit) {
		activeViewModel = viewModel
		activeAbortCallback = onAbortCatalog
	}

	fun unbind(viewModel: SourcesCatalogViewModel) {
		if (activeViewModel === viewModel) {
			activeViewModel = null
			activeAbortCallback = null
		}
	}

	fun startAutoUpdateIfNeeded(hasUpdates: Boolean) {
		if (hasUpdates && deps.settings.isAutoUpdateExtensionsEnabled) {
			activity.lifecycleScope.launch { deps.extensionUpdateScheduler.startNow() }
		}
	}

	fun handleUninstall(pkg: String) {
		if (deps.settings.isPrivateInstallEnabled) {
			MihonExtensionLoader.uninstallPrivateExtension(activity, pkg)
			deps.storeManager.removeOwner(ExtensionInstallMode.SANDBOX, pkg)
			activeViewModel?.clearExtensionInProgress(pkg)
			activeViewModel?.onPrivateExtensionChanged()
			return
		}
		val uri = Uri.fromParts("package", pkg, null)
		val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
			Intent.ACTION_DELETE
		} else {
			@Suppress("DEPRECATION")
			Intent.ACTION_UNINSTALL_PACKAGE
		}
		val intent = Intent(action, uri)
		try {
			pendingUninstallPackage = pkg
			activeViewModel?.setExtensionInProgress(pkg, true)
			uninstallLauncher.launch(intent)
		} catch (_: ActivityNotFoundException) {
			pendingUninstallPackage = null
			activeViewModel?.clearExtensionInProgress(pkg)
			Toast.makeText(activity, R.string.operation_not_supported, Toast.LENGTH_SHORT).show()
		}
	}

	fun confirmAndEnqueueInstall(request: SourcesCatalogViewModel.InstallRequest) {
		val replacement = request.replacement
		if (replacement == null) {
			enqueueInstall(request)
			return
		}
		val keepCurrent = { activeViewModel?.clearExtensionInProgress(request.packageName) ?: Unit }
		// No spinner while asking: a rotation closes the popup without any answer, which would leave it spinning.
		keepCurrent()
		showConfirmDialog(
			context = activity,
			icon = R.drawable.ic_storefront,
			title = activity.getString(R.string.replace_extension_store_title),
			message = activity.getString(
				R.string.replace_extension_store_message,
				request.packageName,
				replacement.currentStoreName,
				replacement.newStoreName,
			),
			confirmLabel = activity.getString(R.string.replace_store),
			secondaryLabel = activity.getString(R.string.keep_current_store),
			onSecondary = keepCurrent,
			onCancel = keepCurrent,
		) {
			enqueueInstall(request)
		}
	}

	fun ensureInstallPermissionAccess() {
		if (deps.settings.isShizukuInstallerEnabled || deps.settings.isPrivateInstallEnabled || canInstallPackages()) {
			return
		}
		showConfirmDialog(
			context = activity,
			icon = R.drawable.ic_shield,
			title = activity.getString(R.string.extension_install_permission_required_title),
			message = activity.getString(R.string.extension_install_permission_required_message),
			cancelable = false,
			onCancel = { activeAbortCallback?.invoke() },
		) {
			requestInstallPackagesPermission()
		}
	}

	fun clearOldApks() {
		try {
			activity.cacheDir.listFiles()?.forEach { file ->
				if (
					file.name.startsWith(EXTENSION_APK_PREFIX) &&
					System.currentTimeMillis() - file.lastModified() > STALE_APK_AGE_MS
				) {
					file.delete()
				}
			}
		} catch (_: Exception) {
			// Ignore
		}
	}

	private fun enqueueInstall(request: SourcesCatalogViewModel.InstallRequest) {
		val alreadyQueued = pendingInstallQueue.any { it.packageName == request.packageName && it.mode == request.mode } ||
			downloadRequestsById.values.any { it.packageName == request.packageName && it.mode == request.mode } ||
			(activeInstallerPackage == request.packageName && activeInstallerMode == request.mode)
		if (alreadyQueued) return
		pendingInstallQueue += request
		activeViewModel?.setExtensionInProgress(request.packageName, true)
		processInstallQueue()
	}

	private fun processInstallQueue() {
		// A novel plugin is written into our own filesDir, so neither the install-packages permission
		// nor legacy external storage applies — asking for either would be a prompt for nothing.
		val isNovelNext = pendingInstallQueue.firstOrNull()?.isNovelPlugin == true
		if (!isNovelNext && !deps.settings.isPrivateInstallEnabled && !deps.settings.isShizukuInstallerEnabled &&
			!canInstallPackages()
		) {
			requestInstallPackagesPermission()
			return
		}
		downloadAndInstallExtension(pendingInstallQueue.removeFirstOrNull() ?: return)
	}

	private fun downloadAndInstallExtension(requestModel: SourcesCatalogViewModel.InstallRequest) {
		if (requestModel.isNovelPlugin) {
			installNovelPlugin(requestModel)
			return
		}
		val downloadId = nextDownloadId++
		val fileName = "$EXTENSION_APK_PREFIX${requestModel.packageName}.apk"
		downloadRequestsById[downloadId] = PendingDownload(
			packageName = requestModel.packageName,
			fileName = fileName,
			storeId = requestModel.storeId,
			mode = requestModel.mode,
			isProviderReplacement = requestModel.replacement != null,
		)
		Toast.makeText(activity, R.string.download_started, Toast.LENGTH_SHORT).show()
		activity.lifecycleScope.launch {
			val result = runCatching {
				withContext(Dispatchers.IO) {
					deps.httpClient.downloadTo(requestModel.url, File(activity.cacheDir, fileName))
				}
			}
			if (result.isSuccess) {
				pendingDownloadedInstalls += downloadId
				processDownloadedInstallerQueue()
			} else {
				activeViewModel?.clearExtensionInProgress(downloadRequestsById.remove(downloadId)?.packageName)
				Toast.makeText(activity, R.string.extension_download_failed, Toast.LENGTH_LONG).show()
			}
		}
		processInstallQueue()
	}

	private fun installNovelPlugin(requestModel: SourcesCatalogViewModel.InstallRequest) {
		Toast.makeText(activity, R.string.download_started, Toast.LENGTH_SHORT).show()
		activity.lifecycleScope.launch {
			val result = runCatching {
				val code = withContext(Dispatchers.IO) { downloadText(requestModel.url) }
				deps.lnPluginManager.install(
					pluginId = requestModel.packageName,
					rawCode = code,
					iconUrl = requestModel.iconUrl.orEmpty(),
					lang = requestModel.lang.orEmpty(),
					storeId = requestModel.storeId,
				)
			}
			activeViewModel?.clearExtensionInProgress(requestModel.packageName)
			if (result.isSuccess) {
				activeViewModel?.onPrivateExtensionChanged()
				activeViewModel?.notifyExtensionInstalled(requestModel.packageName)
			} else {
				Toast.makeText(activity, R.string.extension_download_failed, Toast.LENGTH_LONG).show()
			}
		}
		processInstallQueue()
	}

	private fun downloadText(url: String): String {
		val request = Request.Builder().url(url).get().build()
		return deps.httpClient.newCall(request).execute().use { response ->
			if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
			response.body.string()
		}
	}

	private fun installDownloadedApk(downloadId: Long) {
		val pendingDownload = downloadRequestsById.remove(downloadId)
		val apkFile = getDownloadedApkFile(pendingDownload?.fileName)
		val archive = apkFile?.let(::getArchivePackageInfo)
		if (
			pendingDownload == null ||
			apkFile == null ||
			!apkFile.isFile ||
			archive == null ||
			archive.packageName != pendingDownload.packageName ||
			!MihonExtensionLoader.isPackageAnExtensionStatic(archive) ||
			MihonExtensionLoader.getSignatures(archive).isEmpty()
		) {
			activeViewModel?.clearExtensionInProgress(pendingDownload?.packageName)
			removeDownloadedApk(pendingDownload?.fileName)
			Toast.makeText(activity, R.string.shizuku_invalid_package, Toast.LENGTH_LONG).show()
			processDownloadedInstallerQueue()
			return
		}
		val expectedPackage = pendingDownload.packageName
		if (pendingDownload.mode == ExtensionInstallMode.SANDBOX && apkFile.isFile) {
			activeInstallerPackage = expectedPackage
			activeInstallerStoreId = pendingDownload.storeId
			activeInstallerMode = pendingDownload.mode
			activeInstallerFileName = pendingDownload.fileName
			activeInstallerDownloadId = downloadId
			isInstallerActive = true
			activity.lifecycleScope.launch {
				val success = MihonExtensionLoader.installPrivateExtensionFile(
					activity,
					apkFile,
					replaceExistingProvider = pendingDownload.isProviderReplacement,
					expectedPackageName = expectedPackage,
				)
				if (success) {
					finishActiveInstaller(refresh = false, installSucceeded = true)
					activeViewModel?.onPrivateExtensionChanged()
				} else {
					Toast.makeText(
						activity,
						activity.getString(R.string.private_extension_install_failed, expectedPackage),
						Toast.LENGTH_LONG,
					).show()
					finishActiveInstaller(refresh = false, installSucceeded = false)
				}
				processDownloadedInstallerQueue()
			}
			return
		}
		if (
			pendingDownload.mode == ExtensionInstallMode.SYSTEM &&
			pendingDownload.isProviderReplacement &&
			!pendingDownload.systemRemovalCompleted &&
			apkFile.isFile &&
			needsSystemRemovalForReplacement(expectedPackage, apkFile)
		) {
			downloadRequestsById[downloadId] = pendingDownload
			pendingReplacementDownloadId = downloadId
			launchSystemUninstall(expectedPackage)
			return
		}
		if (deps.settings.isShizukuInstallerEnabled && apkFile.isFile) {
			activeInstallerPackage = expectedPackage
			activeInstallerStoreId = pendingDownload.storeId
			activeInstallerMode = pendingDownload.mode
			activeInstallerFileName = pendingDownload.fileName
			activeInstallerDownloadId = downloadId
			isInstallerActive = true
			activity.lifecycleScope.launch {
				when (val result = deps.shizukuInstaller.install(apkFile, expectedPackage)) {
					ShizukuExtensionInstaller.InstallResult.Success -> {
						finishActiveInstaller(refresh = true, installSucceeded = true)
						processDownloadedInstallerQueue()
					}
					ShizukuExtensionInstaller.InstallResult.Unavailable -> {
						Toast.makeText(activity, R.string.shizuku_not_running, Toast.LENGTH_LONG).show()
						finishActiveInstaller(refresh = false, installSucceeded = false)
						processDownloadedInstallerQueue()
					}
					ShizukuExtensionInstaller.InstallResult.InvalidPackage -> {
						Toast.makeText(activity, R.string.shizuku_invalid_package, Toast.LENGTH_LONG).show()
						finishActiveInstaller(refresh = false, installSucceeded = false)
						processDownloadedInstallerQueue()
					}
					is ShizukuExtensionInstaller.InstallResult.Failure -> {
						Toast.makeText(
							activity,
							activity.getString(R.string.shizuku_install_failed, result.message.orEmpty()),
							Toast.LENGTH_LONG,
						).show()
						finishActiveInstaller(refresh = false, installSucceeded = false)
						processDownloadedInstallerQueue()
					}
				}
			}
			return
		}
		if (deps.settings.isShizukuInstallerEnabled) {
			Toast.makeText(activity, R.string.shizuku_invalid_package, Toast.LENGTH_LONG).show()
			activeViewModel?.clearExtensionInProgress(expectedPackage)
			removeDownloadedApk(pendingDownload.fileName)
			processDownloadedInstallerQueue()
			return
		}
		downloadRequestsById[downloadId] = pendingDownload
		installDownloadedApkWithSystem(downloadId)
	}

	private fun installDownloadedApkWithSystem(downloadId: Long) {
		if (!canInstallPackages()) {
			pendingDownloadedInstalls.addFirst(downloadId)
			requestInstallPackagesPermission()
			return
		}
		val pendingDownload = downloadRequestsById.remove(downloadId)
		activeInstallerPackage = pendingDownload?.packageName
		activeInstallerStoreId = pendingDownload?.storeId
		activeInstallerMode = pendingDownload?.mode
		activeInstallerFileName = pendingDownload?.fileName
		activeInstallerDownloadId = downloadId
		isInstallerActive = true
		val apkFile = getDownloadedApkFile(pendingDownload?.fileName)
		if (pendingDownload != null && apkFile != null && deps.sessionInstaller.isSupported) {
			activity.lifecycleScope.launch {
				val result = deps.sessionInstaller.install(apkFile, pendingDownload.packageName, canPrompt = true)
				finishActiveInstaller(
					refresh = true,
					installSucceeded = result is ShizukuExtensionInstaller.InstallResult.Success,
				)
				processDownloadedInstallerQueue()
			}
			return
		}
		val apkUri = getDownloadedApkUri(pendingDownload?.fileName) ?: run {
			finishActiveInstaller(refresh = false, installSucceeded = false)
			return
		}
		val installIntent = createInstallIntent(apkUri)
		try {
			grantInstallerUriPermissions(installIntent, apkUri)
			packageInstallerLauncher.launch(installIntent)
		} catch (_: ActivityNotFoundException) {
			isInstallerActive = false
			activeViewModel?.clearExtensionInProgress(activeInstallerPackage)
			removeDownloadedApk(activeInstallerFileName)
			activeInstallerPackage = null
			activeInstallerFileName = null
			activeInstallerDownloadId = 0L
			Toast.makeText(activity, R.string.operation_not_supported, Toast.LENGTH_SHORT).show()
		} catch (_: SecurityException) {
			isInstallerActive = false
			pendingDownload?.let { downloadRequestsById[downloadId] = it }
			pendingDownloadedInstalls.addFirst(downloadId)
			activeInstallerPackage = null
			activeInstallerFileName = null
			activeInstallerDownloadId = 0L
			requestInstallPackagesPermission()
			Toast.makeText(
				activity,
				R.string.extension_install_permission_required_message,
				Toast.LENGTH_LONG,
			).show()
		}
	}

	@Suppress("DEPRECATION")
	@SuppressLint("RequestInstallPackagesPolicy")
	private fun createInstallIntent(apkUri: Uri): Intent {
		val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE)
			.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
			.setDataAndType(apkUri, "application/vnd.android.package-archive")
			.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
			.putExtra(Intent.EXTRA_RETURN_RESULT, true)
		findPackageInstallerPackage(installIntent)?.let(installIntent::setPackage)
		return installIntent
	}

	private fun getDownloadedApkUri(fileName: String?): Uri? {
		getDownloadedApkFile(fileName)?.takeIf { it.isFile }?.let { file ->
			return FileProvider.getUriForFile(activity, "${BuildConfig.APPLICATION_ID}.files", file)
		}
		return null
	}

	private fun getDownloadedApkFile(fileName: String?): File? {
		if (fileName.isNullOrBlank()) {
			return null
		}
		return File(activity.cacheDir, fileName).takeIf { it.exists() }
	}

	@Suppress("DEPRECATION")
	private fun getArchivePackageInfo(apkFile: File): PackageInfo? {
		val flags = PackageManager.GET_META_DATA or
			PackageManager.GET_CONFIGURATIONS or
			PackageManager.GET_SIGNATURES or
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else 0
		return activity.packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags)
	}

	@Suppress("DEPRECATION")
	private fun needsSystemRemovalForReplacement(packageName: String, apkFile: File): Boolean {
		val flags = PackageManager.GET_SIGNATURES or
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else 0
		val installed = runCatching { activity.packageManager.getPackageInfo(packageName, flags) }.getOrNull()
			?: return false
		val archive = activity.packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags) ?: return true
		val signerChanged = MihonExtensionLoader.getSignatures(installed).toSet() !=
			MihonExtensionLoader.getSignatures(archive).toSet()
		val isDowngrade = PackageInfoCompat.getLongVersionCode(archive) <
			PackageInfoCompat.getLongVersionCode(installed)
		return signerChanged || isDowngrade
	}

	private fun launchSystemUninstall(packageName: String) {
		val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
			Intent.ACTION_DELETE
		} else {
			@Suppress("DEPRECATION")
			Intent.ACTION_UNINSTALL_PACKAGE
		}
		try {
			uninstallLauncher.launch(Intent(action, Uri.fromParts("package", packageName, null)))
		} catch (_: ActivityNotFoundException) {
			val downloadId = pendingReplacementDownloadId
			pendingReplacementDownloadId = null
			val pending = downloadId?.let(downloadRequestsById::remove)
			activeViewModel?.clearExtensionInProgress(pending?.packageName)
			removeDownloadedApk(pending?.fileName)
			Toast.makeText(activity, R.string.operation_not_supported, Toast.LENGTH_SHORT).show()
		}
	}

	@Suppress("DEPRECATION")
	private fun grantInstallerUriPermissions(installIntent: Intent, apkUri: Uri) {
		val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
		for (resolveInfo in activity.packageManager.queryIntentActivities(installIntent, PackageManager.MATCH_DEFAULT_ONLY)) {
			val targetPackage = resolveInfo.activityInfo?.packageName ?: continue
			activity.grantUriPermission(targetPackage, apkUri, flags)
		}
	}

	@Suppress("DEPRECATION")
	private fun findPackageInstallerPackage(installIntent: Intent): String? {
		return activity.packageManager.queryIntentActivities(installIntent, PackageManager.MATCH_DEFAULT_ONLY)
			.firstOrNull { resolveInfo ->
				val targetPackage = resolveInfo.activityInfo?.packageName ?: return@firstOrNull false
				targetPackage.contains("packageinstaller", ignoreCase = true) ||
					targetPackage.contains("package.installer", ignoreCase = true)
			}?.activityInfo?.packageName
	}

	private fun finishActiveInstaller(
		packageName: String? = activeInstallerPackage,
		downloadId: Long = activeInstallerDownloadId,
		refresh: Boolean,
		installSucceeded: Boolean = false,
	) {
		val isCurrentInstaller = activeInstallerDownloadId == 0L ||
			downloadId == 0L ||
			activeInstallerDownloadId == downloadId
		if (isCurrentInstaller) {
			isInstallerActive = false
		}
		activeViewModel?.clearExtensionInProgress(packageName)
		if (installSucceeded && packageName != null && activeInstallerStoreId != null && activeInstallerMode != null) {
			deps.storeManager.setOwner(activeInstallerMode!!, packageName, activeInstallerStoreId!!)
		}
		if (installSucceeded && packageName != null) {
			activeViewModel?.notifyExtensionInstalled(packageName)
		}
		removeDownloadedApk(activeInstallerFileName)
		if (isCurrentInstaller) {
			activeInstallerPackage = null
			activeInstallerFileName = null
			activeInstallerDownloadId = 0L
			activeInstallerStoreId = null
			activeInstallerMode = null
		}
		if (refresh) {
			activeViewModel?.refresh()
		}
	}

	private fun removeDownloadedApk(fileName: String?) {
		getDownloadedApkFile(fileName)?.delete()
	}

	private fun processDownloadedInstallerQueue() {
		if (isInstallerActive) {
			return
		}
		while (!isInstallerActive) {
			val downloadId = pendingDownloadedInstalls.removeFirstOrNull() ?: break
			installDownloadedApk(downloadId)
		}
	}

	private fun canInstallPackages(): Boolean = activity.packageManager.canRequestPackageInstalls()

	private fun requestInstallPackagesPermission() {
		val intent = Intent(
			Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
			Uri.parse("package:${activity.packageName}"),
		)
		installPermissionLauncher.launch(intent)
	}

	private data class PendingDownload(
		val packageName: String,
		val fileName: String,
		val storeId: String,
		val mode: ExtensionInstallMode,
		val isProviderReplacement: Boolean,
		val systemRemovalCompleted: Boolean = false,
	)

	private companion object {
		const val STALE_APK_AGE_MS = 24L * 60L * 60L * 1000L

		/** Novel plugins are the requests whose download url is raw javascript rather than an apk. */
		val SourcesCatalogViewModel.InstallRequest.isNovelPlugin: Boolean
			get() = url.substringBefore('?').endsWith(".js", ignoreCase = true)
	}
}

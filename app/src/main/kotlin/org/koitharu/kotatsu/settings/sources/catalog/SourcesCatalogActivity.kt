package org.koitharu.kotatsu.settings.sources.catalog

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import coil3.ImageLoader
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.model.MangaSource
import org.koitharu.kotatsu.core.nav.AppRouter
import org.koitharu.kotatsu.core.nav.router
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.ui.dialog.showConfirmDialog
import org.koitharu.kotatsu.core.util.ext.isAnimationsEnabled
import org.koitharu.kotatsu.core.util.ext.observe
import org.koitharu.kotatsu.core.util.ext.observeEvent
import javax.inject.Inject

@AndroidEntryPoint
class SourcesCatalogActivity : CatalogActivity() {

	@Inject
	lateinit var imageLoader: ImageLoader

	@Inject
	lateinit var settings: AppSettings

	@Inject
	lateinit var catalogInstallerDeps: CatalogExtensionInstaller.Dependencies

	private val viewModel by viewModels<SourcesCatalogViewModel>()
	private val catalogInstaller = CatalogExtensionInstaller(this) { catalogInstallerDeps }
	private val isAutoMigrate by lazy(LazyThreadSafetyMode.NONE) {
		intent?.getBooleanExtra(AppRouter.KEY_SOURCE_CATALOG_AUTO_MIGRATE, false) == true
	}

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		catalogInstaller.bind(viewModel, onAbortCatalog = ::closeExtensionManagerToExplore)
		catalogInstaller.clearOldApks()
		val catalogRouter = router
		setCatalogContent { bottomInset ->
			SourcesCatalogScreen(
				viewModel = viewModel,
				imageLoader = imageLoader,
				router = catalogRouter,
				bottomInset = bottomInset,
				onScrollToTop = { appBar.setExpanded(true, isAnimationsEnabled) },
			)
		}
		viewModel.hasUpdates.observe(this) { hasUpdates ->
			catalogInstaller.startAutoUpdateIfNeeded(hasUpdates)
		}
		viewModel.onOpenPackageInstaller.observeEvent(this) { requests ->
			for (request in requests) {
				catalogInstaller.confirmAndEnqueueInstall(request)
			}
		}
		viewModel.onOpenUninstall.observeEvent(this) { pkg ->
			catalogInstaller.handleUninstall(pkg)
		}
		viewModel.onShowMessage.observeEvent(this) { msg ->
			Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
		}
		viewModel.onExtensionInstalled.observeEvent(this) { sourceName ->
			val source = MangaSource(sourceName)
			Snackbar.make(viewBinding.composeView, R.string.extension_installed, Snackbar.LENGTH_LONG)
				.setAction(R.string.action_open) { router.openList(source, null, null) }
				.show()
		}
		addMenuProvider(SourcesCatalogMenuProvider(viewBinding.toolbar, viewModel) { router.openExtensionStores() })
		catalogInstaller.ensureInstallPermissionAccess()
		if (isAutoMigrate && settings.isPrivateInstallEnabled && savedInstanceState == null) {
			lifecycleScope.launch {
				viewModel.isRefreshing.value = true
				val count = try {
					withContext(Dispatchers.IO) { viewModel.reloadAndCheckMigration() }
				} finally {
					viewModel.isRefreshing.value = false
				}
				if (count <= 0) return@launch
				if (!viewModel.hasExternalRepoConfigured()) {
					Toast.makeText(
						this@SourcesCatalogActivity,
						R.string.private_extensions_no_repo,
						Toast.LENGTH_LONG,
					).show()
					return@launch
				}
				showConfirmDialog(
					context = this@SourcesCatalogActivity,
					icon = R.drawable.ic_migrate,
					title = getString(R.string.private_extensions_migration_title),
					message = getString(R.string.private_extensions_migration_message, count),
				) {
					viewModel.performMigration()
				}
			}
		}
	}

	private fun closeExtensionManagerToExplore() {
		startActivity(
			AppRouter.homeIntent(this)
				.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
		)
		finish()
	}
}

package org.koitharu.kotatsu.ui.navigation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SAVED_STATE_REGISTRY_OWNER_KEY
import androidx.lifecycle.VIEW_MODEL_STORE_OWNER_KEY
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.enableSavedStateHandles
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner

/**
 * Isolated per-route [ViewModelStoreOwner] + [SavedStateRegistryOwner] for pushed overlay routes
 * in [org.koitharu.kotatsu.main.ui.MainActivity].
 *
 * Stores are retained throughout the full exit transition and only cleared via [RouteViewModelStoreRegistry.retainOnly]
 * once an entry is no longer visible or animating out, preventing screens from blanking mid-close.
 */
class RouteViewModelStoreEntry(
	val key: String,
	private val activity: ComponentActivity,
	private val defaultArgs: Bundle,
) : ViewModelStoreOwner, SavedStateRegistryOwner, HasDefaultViewModelProviderFactory {

	private val lifecycleRegistry = LifecycleRegistry(this)
	private val savedStateController = SavedStateRegistryController.create(this)
	private var cleared = false

	override val viewModelStore: ViewModelStore = ViewModelStore()
	override val lifecycle: Lifecycle get() = lifecycleRegistry
	override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

	init {
		savedStateController.performAttach()
		enableSavedStateHandles()
		savedStateController.performRestore(null)
		lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
		lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
		lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
	}

	override val defaultViewModelProviderFactory: ViewModelProvider.Factory
		get() = activity.defaultViewModelProviderFactory

	override val defaultViewModelCreationExtras: CreationExtras
		get() = MutableCreationExtras(activity.defaultViewModelCreationExtras).apply {
			set(DEFAULT_ARGS_KEY, Bundle(defaultArgs))
			set(SAVED_STATE_REGISTRY_OWNER_KEY, this@RouteViewModelStoreEntry)
			set(VIEW_MODEL_STORE_OWNER_KEY, this@RouteViewModelStoreEntry)
		}

	fun dispose() {
		if (cleared) return
		cleared = true
		lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
		lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
		lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
		viewModelStore.clear()
	}
}

class RouteViewModelStoreRegistry(
	private val activity: ComponentActivity,
) {
	private val entries = LinkedHashMap<String, RouteViewModelStoreEntry>()

	fun getOrCreate(key: String, defaultArgsFactory: () -> Bundle): RouteViewModelStoreEntry {
		return entries.getOrPut(key) {
			RouteViewModelStoreEntry(key = key, activity = activity, defaultArgs = defaultArgsFactory())
		}
	}

	/**
	 * Clears any stores whose keys are NOT in [activeKeys].
	 * Callers must pass every key currently in the back stack PLUS any key still animating out.
	 */
	fun retainOnly(activeKeys: Set<String>) {
		val iterator = entries.entries.iterator()
		while (iterator.hasNext()) {
			val entry = iterator.next()
			if (entry.key !in activeKeys) {
				iterator.remove()
				entry.value.dispose()
			}
		}
	}

	fun clearAll() {
		entries.values.forEach { it.dispose() }
		entries.clear()
	}
}

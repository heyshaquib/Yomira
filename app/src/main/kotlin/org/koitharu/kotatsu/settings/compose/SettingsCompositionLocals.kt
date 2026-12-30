package org.koitharu.kotatsu.settings.compose

import android.content.Context
import android.view.View
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.fragment.app.Fragment
import androidx.fragment.app.findFragment
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.ui.list.fastscroll.ListMarginEnd
import org.koitharu.kotatsu.core.ui.list.fastscroll.ListMarginStart
import org.koitharu.kotatsu.core.ui.util.ReversibleAction
import org.koitharu.kotatsu.core.ui.util.reverseAsync
import org.koitharu.kotatsu.core.util.ext.findActivity
import org.koitharu.kotatsu.ui.navigation.YomiraRoute

/**
 * Provides the per-route [ViewModelStoreOwner] inside [org.koitharu.kotatsu.ui.components.SettingsSheetHost]
 * so settings composables work inside the in-app overlay without a standalone Fragment host.
 */
val LocalSettingsViewModelStoreOwner = staticCompositionLocalOf<ViewModelStoreOwner?> { null }

/**
 * Enables the iOS 26 / Melodrift inset-card + iOS-switch styling inside the in-app
 * [org.koitharu.kotatsu.ui.components.SettingsSheetHost]. Standalone [SettingsActivity] leaves this
 * false so its Material 3 Expressive standalone layout stays unchanged.
 */
val LocalSettingsSheetStyle = staticCompositionLocalOf { false }

/**
 * Scroll content padding applied by [SettingsScaffold] and standalone list-based settings screens.
 * Overridden inside [org.koitharu.kotatsu.ui.components.SettingsSheetHost] so pages clear the
 * frosted sheet header and navigation bar while still scrolling behind the header fade.
 */
val LocalSettingsContentPadding = compositionLocalOf {
	PaddingValues(
		start = ListMarginStart,
		end = ListMarginEnd,
		top = 8.dp,
		bottom = 24.dp,
	)
}

/**
 * Optional host [SnackbarHostState] inside [org.koitharu.kotatsu.ui.components.SettingsSheetHost]
 * so settings composables never require an Android Fragment View (`requireView()`) to show
 * transient status messages.
 */
val LocalSettingsSnackbarHostState = staticCompositionLocalOf<SnackbarHostState?> { null }

/**
 * Callback allowing any settings screen inside [org.koitharu.kotatsu.ui.components.SettingsSheetHost]
 * to push another [YomiraRoute] or dismiss/pop within the sheet.
 */
@Immutable
interface SettingsSheetNavigator {
	fun navigate(route: YomiraRoute)
	fun pop()
}

val LocalSettingsSheetNavigator = staticCompositionLocalOf<SettingsSheetNavigator?> { null }

/**
 * Optional top-bar trailing actions registered dynamically by nested sheet routes (e.g., info or
 * reset buttons on Bulk link / Broken sources migration / Source manga selection).
 */
val LocalSettingsTopBarActionsSetter = staticCompositionLocalOf<((@Composable () -> Unit)?) -> Unit> { {} }

@Composable
fun ProvideSettingsTopBarActions(
	vararg keys: Any?,
	actions: (@Composable () -> Unit)?,
) {
	val setter = LocalSettingsTopBarActionsSetter.current
	val currentActions by rememberUpdatedState(actions)
	DisposableEffect(*keys) {
		setter(currentActions)
		onDispose { setter(null) }
	}
}

/**
 * Optional back interceptor invoked when tapping the top-left Back button in [SettingsSheetHost].
 * Return `true` to consume the back action (for example stepping backwards in a multi-step wizard).
 */
val LocalSettingsBackInterceptorSetter = staticCompositionLocalOf<((() -> Boolean)?) -> Unit> { {} }

@Composable
fun ProvideSettingsBackInterceptor(
	enabled: Boolean,
	onBack: () -> Boolean,
) {
	val setter = LocalSettingsBackInterceptorSetter.current
	val currentOnBack by rememberUpdatedState(onBack)
	DisposableEffect(enabled, setter) {
		if (enabled) {
			setter { currentOnBack() }
		} else {
			setter(null)
		}
		onDispose { setter(null) }
	}
}

class SettingsMessagePresenter(
	private val snackbarHostState: SnackbarHostState?,
	private val scope: CoroutineScope,
	private val hostView: View,
	private val context: Context,
) {
	fun show(message: String) {
		if (message.isBlank()) return
		if (snackbarHostState != null) {
			scope.launch { snackbarHostState.showSnackbar(message) }
		} else {
			Snackbar.make(hostView, message, Snackbar.LENGTH_SHORT).show()
		}
	}

	fun show(@StringRes resId: Int) {
		show(context.getString(resId))
	}

	fun show(action: ReversibleAction) {
		val text = if (action.formatArgs.isEmpty()) {
			context.getString(action.stringResId)
		} else {
			context.getString(action.stringResId, *action.formatArgs.toTypedArray())
		}
		if (text.isBlank()) return
		val handle = action.handle
		if (snackbarHostState != null) {
			scope.launch {
				val result = snackbarHostState.showSnackbar(
					message = text,
					actionLabel = handle?.let { context.getString(R.string.undo) },
					duration = if (handle != null) SnackbarDuration.Long else SnackbarDuration.Short,
				)
				if (result == SnackbarResult.ActionPerformed) {
					handle?.reverseAsync()
				}
			}
		} else {
			val length = if (handle != null) Snackbar.LENGTH_LONG else Snackbar.LENGTH_SHORT
			val snackbar = Snackbar.make(hostView, text, length)
			if (handle != null) {
				snackbar.setAction(R.string.undo) { handle.reverseAsync() }
			}
			snackbar.show()
		}
	}
}

@Composable
fun rememberSettingsMessagePresenter(): SettingsMessagePresenter {
	val snackbarHostState = LocalSettingsSnackbarHostState.current
	val scope = rememberCoroutineScope()
	val hostView = LocalView.current
	val context = LocalContext.current
	return remember(snackbarHostState, scope, hostView, context) {
		SettingsMessagePresenter(
			snackbarHostState = snackbarHostState,
			scope = scope,
			hostView = hostView,
			context = context,
		)
	}
}

@Composable
inline fun <reified VM : ViewModel> rememberSettingsViewModel(): VM {
	val providedOwner = LocalSettingsViewModelStoreOwner.current
	val view = LocalView.current
	val context = LocalContext.current
	val owner: ViewModelStoreOwner = providedOwner
		?: remember(view, context) {
			runCatching { view.findFragment<Fragment>() }.getOrNull()
				?: (context.findActivity() as? ViewModelStoreOwner)
		}
		?: error("No ViewModelStoreOwner provided for settings route")
	return remember(owner) {
		val hasFactory = owner as? HasDefaultViewModelProviderFactory
		val factory = hasFactory?.defaultViewModelProviderFactory
		val extras = hasFactory?.defaultViewModelCreationExtras ?: CreationExtras.Empty
		if (factory != null) {
			ViewModelProvider.create(owner = owner, factory = factory, extras = extras)[VM::class.java]
		} else {
			ViewModelProvider.create(owner = owner)[VM::class.java]
		}
	}
}

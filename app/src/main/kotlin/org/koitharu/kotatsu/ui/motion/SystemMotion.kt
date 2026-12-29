/*
 * Adapted from Melodrift (https://github.com/heyshaquib/Melodrift), GPL-3.0.
 */
package org.koitharu.kotatsu.ui.motion

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

private fun readAnimatorDisabled(context: Context): Boolean = try {
	Settings.Global.getFloat(
		context.contentResolver,
		Settings.Global.ANIMATOR_DURATION_SCALE,
		1f,
	) == 0f
} catch (_: Throwable) {
	false
}

/**
 * Observes OS Developer Options -> `ANIMATOR_DURATION_SCALE == 0` so [rememberReduceMotion]
 * disables animations smoothly whenever system animations are turned off.
 */
@Composable
fun rememberSystemAnimatorDisabled(): Boolean {
	val context = LocalContext.current
	var disabled by remember(context) { mutableStateOf(readAnimatorDisabled(context)) }
	DisposableEffect(context) {
		disabled = readAnimatorDisabled(context)
		val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
		val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
			override fun onChange(selfChange: Boolean) {
				disabled = readAnimatorDisabled(context)
			}
		}
		val registered = try {
			context.contentResolver.registerContentObserver(uri, false, observer)
			true
		} catch (_: Throwable) {
			false
		}
		onDispose {
			if (registered) {
				try {
					context.contentResolver.unregisterContentObserver(observer)
				} catch (_: Throwable) {
				}
			}
		}
	}
	return disabled
}

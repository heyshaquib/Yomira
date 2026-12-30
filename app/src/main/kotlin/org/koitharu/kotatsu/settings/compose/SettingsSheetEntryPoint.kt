package org.koitharu.kotatsu.settings.compose

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityComponent
import okhttp3.OkHttpClient
import org.koitharu.kotatsu.core.github.AppUpdateRepository
import org.koitharu.kotatsu.core.network.BaseHttpClient
import org.koitharu.kotatsu.core.os.AppShortcutManager
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.ui.util.ActivityRecreationHandle
import org.koitharu.kotatsu.explore.data.MangaSourcesRepository
import org.koitharu.kotatsu.extensions.install.ShizukuExtensionInstaller
import org.koitharu.kotatsu.scrobbling.common.ui.ScrobblerAuthHelper
import org.koitharu.kotatsu.scrobbling.discord.data.DiscordAppClient
import org.koitharu.kotatsu.settings.utils.TagsAutoCompleteProvider
import org.koitharu.kotatsu.suggestions.ui.SuggestionsWorker
import org.koitharu.kotatsu.sync.data.SyncSettings
import org.koitharu.kotatsu.tracker.work.TrackerNotificationHelper

@EntryPoint
@InstallIn(ActivityComponent::class)
interface SettingsSheetEntryPoint {
	val settings: AppSettings
	val activityRecreationHandle: ActivityRecreationHandle
	val appShortcutManager: AppShortcutManager
	val shizukuInstaller: ShizukuExtensionInstaller
	val sourcesRepository: MangaSourcesRepository
	val trackerNotificationHelper: TrackerNotificationHelper
	val scrobblerAuthHelper: ScrobblerAuthHelper
	val discordAppClient: DiscordAppClient
	@get:BaseHttpClient
	val okHttpClient: OkHttpClient
	val tagsCompletionProvider: TagsAutoCompleteProvider
	val suggestionsScheduler: SuggestionsWorker.Scheduler
	val syncSettings: SyncSettings
	val appUpdateRepository: AppUpdateRepository
}

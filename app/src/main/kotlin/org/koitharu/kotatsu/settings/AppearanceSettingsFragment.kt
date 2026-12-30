package org.koitharu.kotatsu.settings

import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatDelegate
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import dagger.hilt.android.AndroidEntryPoint
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.os.AppShortcutManager
import org.koitharu.kotatsu.core.util.ext.findActivity
import android.os.Build
import org.koitharu.kotatsu.core.prefs.AccentColor
import org.koitharu.kotatsu.core.prefs.AppFont
import org.koitharu.kotatsu.core.prefs.AppProtectionTimeout
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.prefs.ListMode
import org.koitharu.kotatsu.core.prefs.ScreenshotsPolicy
import org.koitharu.kotatsu.core.prefs.SearchSuggestionType
import org.koitharu.kotatsu.core.prefs.ThemeMode
import org.koitharu.kotatsu.core.ui.util.ActivityRecreationHandle
import org.koitharu.kotatsu.core.util.LocaleComparator
import org.koitharu.kotatsu.core.ui.ThemeSwitchCoverActivity
import org.koitharu.kotatsu.core.util.ext.getLocalesConfig
import org.koitharu.kotatsu.core.util.ext.sortedWithSafe
import org.koitharu.kotatsu.core.util.ext.toList
import org.koitharu.kotatsu.parsers.util.names
import org.koitharu.kotatsu.parsers.util.toTitleCase
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import org.koitharu.kotatsu.settings.appearance.PreviewSettingsFragment
import org.koitharu.kotatsu.settings.compose.BaseComposeSettingsFragment
import org.koitharu.kotatsu.settings.compose.LocalAppSettings
import org.koitharu.kotatsu.settings.compose.YomiraFonts
import org.koitharu.kotatsu.settings.compose.YomiraTheme
import org.koitharu.kotatsu.settings.compose.ListSettingsItem
import org.koitharu.kotatsu.ui.motion.MOTION_PACE_OPTIONS
import org.koitharu.kotatsu.ui.motion.formatMotionPaceLabel
import org.koitharu.kotatsu.settings.compose.MultiSelectSettingsItem
import org.koitharu.kotatsu.settings.compose.NavigationSettingsItem
import org.koitharu.kotatsu.settings.compose.PreviewChoiceSettingsItem
import org.koitharu.kotatsu.settings.compose.SegmentedSettingsItem
import org.koitharu.kotatsu.settings.compose.ThemeModeChoice
import org.koitharu.kotatsu.settings.compose.ThemeModePickerItem
import org.koitharu.kotatsu.settings.compose.listModePreviewOptions
import org.koitharu.kotatsu.settings.compose.SettingsGroup
import org.koitharu.kotatsu.settings.compose.SettingsScaffold
import org.koitharu.kotatsu.settings.compose.SliderSettingsItem
import org.koitharu.kotatsu.settings.compose.SwitchSettingsItem
import org.koitharu.kotatsu.settings.compose.rememberBooleanPref
import org.koitharu.kotatsu.settings.compose.rememberIntPref
import org.koitharu.kotatsu.settings.compose.rememberReadingIndicatorPref
import org.koitharu.kotatsu.settings.compose.rememberStringPref
import org.koitharu.kotatsu.settings.compose.rememberStringSetPref
import org.koitharu.kotatsu.settings.nav.NavConfigFragment
import org.koitharu.kotatsu.settings.protect.showProtectMethodDialog
import javax.inject.Inject
import org.koitharu.kotatsu.list.ui.GridColumns

@AndroidEntryPoint
class AppearanceSettingsFragment : BaseComposeSettingsFragment(R.string.appearance) {

	@Inject
	lateinit var settings: AppSettings

	@Inject
	lateinit var activityRecreationHandle: ActivityRecreationHandle

	@Inject
	lateinit var appShortcutManager: AppShortcutManager

	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?,
	): View = ComposeView(requireContext()).apply {
		setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
		setContent {
			YomiraTheme {
				AppearanceSettingsRoute(
					settings = settings,
					activityRecreationHandle = activityRecreationHandle,
					appShortcutManager = appShortcutManager,
					onOpenDetailsAppearance = {
						(activity as? SettingsActivity)?.openFragment(
							PreviewSettingsFragment::class.java,
							null,
							isFromRoot = false,
						)
					},
					onOpenNavConfig = {
						(activity as? SettingsActivity)?.openFragment(
							NavConfigFragment::class.java,
							null,
							isFromRoot = false,
						)
					},
				)
			}
		}
	}
}

@Composable
fun AppearanceSettingsRoute(
	settings: AppSettings,
	activityRecreationHandle: ActivityRecreationHandle,
	appShortcutManager: AppShortcutManager,
	onOpenDetailsAppearance: () -> Unit,
	onOpenNavConfig: () -> Unit,
) {
	val context = LocalContext.current
	val hostActivity = remember(context) { context.findActivity() as? FragmentActivity }
	var pendingProtectState by remember { mutableStateOf<Boolean?>(null) }

	DisposableEffect(settings, activityRecreationHandle) {
		val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
			when (key) {
				AppSettings.KEY_ACCENT_COLOR,
				AppSettings.KEY_UI_SCALE -> activityRecreationHandle.recreateAll()
				AppSettings.KEY_APP_FONT -> YomiraFonts.appFont = settings.appFont.value
				AppSettings.KEY_APP_LOCALE -> AppCompatDelegate.setApplicationLocales(settings.appLocales)
			}
		}
		settings.subscribe(listener)
		onDispose { settings.unsubscribe(listener) }
	}

	val isAuthenticationSupported = remember(context) {
		{
			BiometricManager.from(context)
				.canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL) == BIOMETRIC_SUCCESS
		}
	}

	val onThemeChoiceSelected: (ThemeModeChoice) -> Unit = { choice ->
		val targetTheme = when (choice) {
			ThemeModeChoice.SYSTEM -> ThemeMode.SYSTEM
			ThemeModeChoice.LIGHT -> ThemeMode.LIGHT
			ThemeModeChoice.DARK -> ThemeMode.DARK
		}
		if (settings.themeMode.value != targetTheme) {
			val targetMode = targetTheme.nightModeInt
			val applyPrefs = { settings.setThemeMode(targetTheme) }
			if (hostActivity == null) {
				applyPrefs()
			} else {
				ThemeSwitchCoverActivity.switchTheme(
					activity = hostActivity,
					mode = targetMode,
					needsRecreate = false,
					onBeforeApply = applyPrefs,
					onRecreate = {
						activityRecreationHandle.recreateAll(immediateTarget = hostActivity, fadeIn = false)
					},
				)
			}
		}
	}

	val onProtectToggle: (Boolean) -> Unit = { enable ->
		if (!enable) {
			settings.isAppProtectionEnabled = false
			settings.clearAppPassword()
		} else if (hostActivity != null) {
			showProtectMethodDialog(
				activity = hostActivity,
				deviceAuthSupported = isAuthenticationSupported(),
				onSelectDevice = {
					if (isAuthenticationSupported()) {
						val executor = ContextCompat.getMainExecutor(hostActivity)
						pendingProtectState = true
						val prompt = BiometricPrompt(
							hostActivity,
							executor,
							object : BiometricPrompt.AuthenticationCallback() {
								override fun onAuthenticationSucceeded(
									result: BiometricPrompt.AuthenticationResult,
								) {
									val state = pendingProtectState ?: return
									settings.clearAppPassword()
									settings.isAppProtectionEnabled = state
									pendingProtectState = null
								}

								override fun onAuthenticationError(
									errorCode: Int,
									errString: CharSequence,
								) {
									pendingProtectState = null
								}
							},
						)
						val promptInfo = BiometricPrompt.PromptInfo.Builder()
							.setTitle(hostActivity.getString(R.string.app_name))
							.setSubtitle(hostActivity.getString(R.string.require_unlock))
							.setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
							.setConfirmationRequired(false)
							.build()
						prompt.authenticate(promptInfo)
					}
				},
				onPinConfirmed = { pin ->
					settings.setAppPassword(pin)
					settings.isAppProtectionEnabled = true
				},
			)
		}
	}

	AppearanceScreen(
		dynamicShortcutsAvailable = remember(appShortcutManager) { appShortcutManager.isDynamicShortcutsAvailable() },
		onThemeChoiceSelected = onThemeChoiceSelected,
		onOpenDetailsAppearance = onOpenDetailsAppearance,
		onOpenNavConfig = onOpenNavConfig,
		onProtectToggle = onProtectToggle,
	)
}

@Composable
private fun AppearanceScreen(
	dynamicShortcutsAvailable: Boolean,
	onThemeChoiceSelected: (ThemeModeChoice) -> Unit,
	onOpenDetailsAppearance: () -> Unit,
	onOpenNavConfig: () -> Unit,
	onProtectToggle: (Boolean) -> Unit,
) {
	val ctx = LocalContext.current
	val resources = LocalResources.current

	// Enum-backed array sources (top section only; below-the-fold sections load lazily in their items)
	val followSystemLabel = stringResource(R.string.follow_system)
	val cachedLocales = remember { getCachedAppLocales(ctx) }
	val localeEntries = remember(followSystemLabel, cachedLocales) {
		listOf(followSystemLabel) + cachedLocales.map { it.first }
	}
	val localeValues = remember(cachedLocales) {
		listOf("") + cachedLocales.map { it.second }
	}

	// Bound preferences
	val appSettings = LocalAppSettings.current
	var accentColor by rememberStringPref(AppSettings.KEY_ACCENT_COLOR, AccentColor.RED.name)
	val theme by rememberStringPref(AppSettings.KEY_THEME, ThemeMode.SYSTEM.name)
	var uiScale by rememberIntPref(AppSettings.KEY_UI_SCALE, 100)
	var appFont by rememberStringPref(AppSettings.KEY_APP_FONT, AppFont.DEFAULT.name)
	var liquidGlass by rememberBooleanPref(AppSettings.KEY_LIQUID_GLASS, Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
	val reduceDynamicBlur by (appSettings?.reduceDynamicBlur ?: remember { MutableStateFlow(false) })
		.collectAsStateWithLifecycle()
	var reduceAnimation by rememberBooleanPref(AppSettings.KEY_REDUCE_ANIMATION, false)
	val motionPace by (appSettings?.motionPace ?: remember { MutableStateFlow(1.0f) })
		.collectAsStateWithLifecycle()
	var glassPerformance by rememberBooleanPref(AppSettings.KEY_GLASS_PERFORMANCE, false)
	var hapticFeedback by rememberBooleanPref(AppSettings.KEY_HAPTIC_FEEDBACK, true)
	var hideStatusBar by rememberBooleanPref(AppSettings.KEY_HIDE_STATUS_BAR, false)
	var locale by rememberStringPref(AppSettings.KEY_APP_LOCALE, "")
	var listMode by rememberStringPref(AppSettings.KEY_LIST_MODE, ListMode.GRID.name)
	var gridSize by rememberIntPref(AppSettings.KEY_GRID_SIZE, 100)
	var quickFilter by rememberBooleanPref(AppSettings.KEY_QUICK_FILTER, true)
	var rememberFilters by rememberBooleanPref(AppSettings.KEY_REMEMBER_FILTERS, false)
	var listCheckpoint by rememberBooleanPref(AppSettings.KEY_LIST_CHECKPOINT, true)
	var readingIndicator by rememberReadingIndicatorPref(AppSettings.KEY_PROGRESS_INDICATORS)
	var descriptionCollapse by rememberBooleanPref(AppSettings.KEY_COLLAPSE_DESCRIPTION, true)
	var pagesTab by rememberBooleanPref(AppSettings.KEY_PAGES_TAB, true)
	var detailsTab by rememberStringPref(AppSettings.KEY_DETAILS_TAB, "-1")
	var mainFab by rememberBooleanPref(AppSettings.KEY_MAIN_FAB, true)
	var navLabels by rememberBooleanPref(AppSettings.KEY_NAV_LABELS, true)
	var navPinned by rememberBooleanPref(AppSettings.KEY_NAV_PINNED, true)
	var navLegacy by rememberBooleanPref(AppSettings.KEY_NAV_LEGACY, false)
	var barBlur by rememberBooleanPref(AppSettings.KEY_BAR_BLUR, true)
	var exitConfirm by rememberBooleanPref(AppSettings.KEY_EXIT_CONFIRM, false)
	var dynamicShortcuts by rememberBooleanPref(AppSettings.KEY_SHORTCUTS, true)

	var protectApp by rememberBooleanPref(AppSettings.KEY_PROTECT_APP, false)
	var protectAppTimeout by rememberStringPref(
		AppSettings.KEY_PROTECT_APP_TIMEOUT,
		AppProtectionTimeout.INSTANT.name,
	)
	var screenshotsPolicy by rememberStringPref(
		AppSettings.KEY_SCREENSHOTS_POLICY,
		ScreenshotsPolicy.BLOCK_INCOGNITO.name,
	)

	SettingsScaffold {
		item {
			val selectedThemeChoice = when (theme.uppercase()) {
				ThemeMode.LIGHT.name, "1" -> ThemeModeChoice.LIGHT
				ThemeMode.DARK.name, "2" -> ThemeModeChoice.DARK
				else -> ThemeModeChoice.SYSTEM
			}
			val accentLabels = listOf(stringResource(R.string.accent_red), stringResource(R.string.accent_monochrome))
			val accentIndex = if (accentColor == AccentColor.MONOCHROME.name) 1 else 0
			val fontLabels = listOf(stringResource(R.string.font_default), stringResource(R.string.font_legacy))
			val fontIndex = if (appFont == AppFont.LEGACY.name) 1 else 0
			SettingsGroup(title = stringResource(R.string.theme)) {
				item { pos ->
					ThemeModePickerItem(
						selected = selectedThemeChoice,
						onSelected = onThemeChoiceSelected,
						shape = pos.shape,
					)
				}
				item { pos ->
					SegmentedSettingsItem(
						title = stringResource(R.string.accent_color),
						labels = accentLabels,
						selectedIndex = accentIndex,
						onSelected = { idx ->
							accentColor = if (idx == 1) AccentColor.MONOCHROME.name else AccentColor.RED.name
						},
						icon = R.drawable.ic_appearance,
						shape = pos.shape,
					)
				}
				item { pos ->
					SegmentedSettingsItem(
						title = stringResource(R.string.font),
						subtitle = if (fontIndex == 1) {
							stringResource(R.string.font_legacy_subtitle)
						} else {
							stringResource(R.string.font_default_subtitle)
						},
						labels = fontLabels,
						selectedIndex = fontIndex,
						onSelected = { idx ->
							appFont = if (idx == 1) AppFont.LEGACY.name else AppFont.DEFAULT.name
						},
						icon = R.drawable.ic_system_font,
						shape = pos.shape,
					)
				}
				if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
					item { pos ->
						SwitchSettingsItem(
							title = stringResource(R.string.liquid_glass),
							subtitle = stringResource(R.string.liquid_glass_subtitle),
							checked = liquidGlass,
							onCheckedChange = { liquidGlass = it },
							icon = R.drawable.ic_blur,
							shape = pos.shape,
						)
					}
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.reduce_dynamic_blur),
						subtitle = stringResource(R.string.reduce_dynamic_blur_subtitle),
						checked = !reduceDynamicBlur,
						onCheckedChange = { enabled ->
							appSettings?.setReduceDynamicBlur(!enabled)
							barBlur = enabled
						},
						icon = R.drawable.ic_blur,
						shape = pos.shape,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.reduce_animation),
						subtitle = stringResource(R.string.reduce_animation_subtitle),
						checked = reduceAnimation,
						onCheckedChange = { reduceAnimation = it },
						icon = R.drawable.ic_eye_off,
						shape = pos.shape,
					)
				}
				item { pos ->
					val motionPaceLabels = remember { MOTION_PACE_OPTIONS.map(::formatMotionPaceLabel) }
					val motionPaceIndex = MOTION_PACE_OPTIONS.indexOfFirst { it == motionPace }.let { if (it >= 0) it else 1 }
					SegmentedSettingsItem(
						title = stringResource(R.string.animation_speed),
						subtitle = stringResource(R.string.animation_speed_subtitle),
						labels = motionPaceLabels,
						selectedIndex = motionPaceIndex,
						onSelected = { idx ->
							appSettings?.setMotionPace(MOTION_PACE_OPTIONS[idx])
						},
						icon = R.drawable.ic_timer,
						shape = pos.shape,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.high_performance_mode),
						subtitle = stringResource(R.string.high_performance_mode_subtitle),
						checked = glassPerformance,
						onCheckedChange = { glassPerformance = it },
						icon = R.drawable.ic_blur,
						shape = pos.shape,
					)
				}
				item { pos ->
					ListSettingsItem(
						title = stringResource(R.string.language),
						entries = localeEntries,
						entryValues = localeValues,
						selectedValue = locale,
						onValueChange = { locale = it },
						icon = R.drawable.ic_language,

						shape = pos.shape,
					)
				}
				item { pos ->
					SliderSettingsItem(
						title = stringResource(R.string.ui_scale),
						value = uiScale,
						valueFrom = 80,
						valueTo = 120,
						stepSize = 10,
						valueLabel = { v ->
							when {
								v <= 80 -> resources.getString(R.string.ui_scale_smallest)
								v < 100 -> resources.getString(R.string.ui_scale_smaller)
								v == 100 -> resources.getString(R.string.ui_scale_default)
								v < 120 -> resources.getString(R.string.ui_scale_larger)
								else -> resources.getString(R.string.ui_scale_largest)
							}
						},
						onValueChange = { uiScale = it },
						icon = R.drawable.ic_zoom_in,
						shape = pos.shape,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.haptic_feedback),
						subtitle = stringResource(R.string.haptic_feedback_summary),
						checked = hapticFeedback,
						onCheckedChange = { hapticFeedback = it },
						icon = R.drawable.ic_haptic,

						shape = pos.shape,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.hide_status_bar),
						subtitle = stringResource(R.string.hide_status_bar_summary),
						checked = hideStatusBar,
						onCheckedChange = { hideStatusBar = it },
						icon = R.drawable.ic_eye_off,

						shape = pos.shape,
					)
				}
			}
		}
		item { Spacer(Modifier.height(8.dp).fillMaxWidth()) }
		item {
			// Same names as the display options sheet on the lists themselves.
			val listModeEntries = remember {
				listOf(R.string.compact, R.string.detailed_list, R.string.grid, R.string.cover_only).map(ctx::getString)
			}
			val listModeValues = remember { ListMode.entries.names().toList() }
			val gridWidth = remember { GridColumns.referenceWidth(ctx.resources) }
			val maxGridColumns = remember { GridColumns.maxColumns(ctx.resources, gridWidth) }
			val readingIndicatorEntries = remember {
				ctx.resources.getStringArray(R.array.reading_indicator_modes).toList()
			}
			val readingIndicatorValues = remember {
				ctx.resources.getStringArray(R.array.values_reading_indicator_modes).toList()
			}
			val badgeEntries = remember { ctx.resources.getStringArray(R.array.list_badges).toList() }
			val badgeValues = remember { ctx.resources.getStringArray(R.array.values_list_badges).toList() }
			val badgeDefaults = remember { ctx.resources.getStringArray(R.array.values_list_badges_default).toSet() }
			var mangaListBadges by rememberStringSetPref(AppSettings.KEY_MANGA_LIST_BADGES, badgeDefaults)
			SettingsGroup(title = stringResource(R.string.manga_list)) {
				item { pos ->
					PreviewChoiceSettingsItem(
						title = stringResource(R.string.list_mode),
						options = listModePreviewOptions(listModeEntries),
						selectedIndex = listModeValues.indexOf(listMode),
						onSelected = { listMode = listModeValues[it] },
						icon = R.drawable.ic_list,
						shape = pos.shape,
					)
				}
				item { pos ->
					// Picked as items per row, bigger covers to the right; stored as the matching size.
					val columns = GridColumns.columnsFor(ctx.resources, gridWidth, gridSize / 100f)
					SliderSettingsItem(
						title = stringResource(R.string.grid_size),
						value = maxGridColumns + 1 - columns,
						valueFrom = 1,
						valueTo = maxGridColumns,
						stepSize = 1,
						valueLabel = { position ->
							val count = maxGridColumns + 1 - position
							ctx.resources.getQuantityString(R.plurals.items_per_row, count, count)
						},
						onValueChange = { position ->
							val count = maxGridColumns + 1 - position
							if (count != columns) {
								gridSize = GridColumns.gridSizeFor(ctx.resources, gridWidth, count)
							}
						},
						icon = R.drawable.ic_grid,
						
						shape = pos.shape,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.show_quick_filters),
						subtitle = stringResource(R.string.show_quick_filters_summary),
						checked = quickFilter,
						onCheckedChange = { quickFilter = it },
						icon = R.drawable.ic_filter_menu,

						shape = pos.shape,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.remember_filters),
						subtitle = stringResource(R.string.remember_filters_summary),
						checked = rememberFilters,
						onCheckedChange = { rememberFilters = it },
						icon = R.drawable.ic_save_clock,
						shape = pos.shape,
						enabled = quickFilter,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.list_checkpoint_settings),
						subtitle = stringResource(R.string.list_checkpoint_settings_summary),
						checked = listCheckpoint,
						onCheckedChange = { listCheckpoint = it },
						icon = R.drawable.ic_jump_back,

						shape = pos.shape,
					)
				}
				item { pos ->
					ListSettingsItem(
						title = stringResource(R.string.show_reading_indicators),
						entries = readingIndicatorEntries,
						entryValues = readingIndicatorValues,
						selectedValue = readingIndicator,
						onValueChange = { readingIndicator = it },
						icon = R.drawable.ic_history,

						shape = pos.shape,
					)
				}
				item { pos ->
					MultiSelectSettingsItem(
						title = stringResource(R.string.badges_in_lists),
						entries = badgeEntries,
						entryValues = badgeValues,
						selectedValues = mangaListBadges,
						onValuesChange = { mangaListBadges = it },
						icon = R.drawable.ic_tag,
						
						shape = pos.shape,
					)
				}
			}
		}
		item { Spacer(Modifier.height(8.dp).fillMaxWidth()) }
		item {
			val detailsTabEntries = remember { ctx.resources.getStringArray(R.array.details_tabs).toList() }
			val detailsTabValues = remember { ctx.resources.getStringArray(R.array.details_tabs_values).toList() }
			SettingsGroup(title = stringResource(R.string.details)) {
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.collapse_long_description),
						checked = descriptionCollapse,
						onCheckedChange = { descriptionCollapse = it },
						icon = R.drawable.ic_expand,

						shape = pos.shape,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.show_pages_thumbs),
						subtitle = stringResource(R.string.show_pages_thumbs_summary),
						checked = pagesTab,
						onCheckedChange = { pagesTab = it },
						icon = R.drawable.ic_images,
						
						shape = pos.shape,
					)
				}
				item { pos ->
					ListSettingsItem(
						title = stringResource(R.string.default_tab),
						entries = detailsTabEntries,
						entryValues = detailsTabValues,
						selectedValue = detailsTab,
						onValueChange = { detailsTab = it },
						icon = R.drawable.ic_list_group,
						
						shape = pos.shape,
						enabled = pagesTab,
					)
				}
				item { pos ->
					NavigationSettingsItem(
						title = stringResource(R.string.details_appearance),
						subtitle = stringResource(R.string.details_appearance_summary),
						icon = R.drawable.ic_list_detailed,
						
						shape = pos.shape,
						onClick = onOpenDetailsAppearance,
					)
				}
			}
		}
		item { Spacer(Modifier.height(8.dp).fillMaxWidth()) }
		item {
			val searchSuggestionEntries = remember(resources) {
				SearchSuggestionType.entries.map { resources.getString(it.titleResId) }
			}
			val searchSuggestionValues = remember { SearchSuggestionType.entries.names().toList() }
			// Same default as AppSettings.searchSuggestionTypes: every type on until picked otherwise.
			var searchSuggestions by rememberStringSetPref(
				AppSettings.KEY_SEARCH_SUGGESTION_TYPES,
				searchSuggestionValues.toSet(),
			)
			SettingsGroup(title = stringResource(R.string.main_screen)) {
				item { pos ->
					MultiSelectSettingsItem(
						title = stringResource(R.string.search_suggestions),
						entries = searchSuggestionEntries,
						entryValues = searchSuggestionValues,
						selectedValues = searchSuggestions,
						onValuesChange = { searchSuggestions = it },
						icon = R.drawable.ic_suggestion,
						
						shape = pos.shape,
					)
				}
				item { pos ->
					NavigationSettingsItem(
						title = stringResource(R.string.main_screen_sections),
						icon = R.drawable.ic_drawer_menu,
						
						shape = pos.shape,
						onClick = onOpenNavConfig,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.main_screen_fab),
						subtitle = stringResource(R.string.main_screen_fab_summary),
						checked = mainFab,
						onCheckedChange = { mainFab = it },
						icon = R.drawable.ic_read,

						shape = pos.shape,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.show_labels_in_navbar),
						checked = navLabels,
						onCheckedChange = { navLabels = it },
						icon = R.drawable.ic_title,
						
						shape = pos.shape,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.use_legacy_navigation_bar),
						subtitle = stringResource(R.string.use_legacy_navigation_bar_summary),
						checked = navLegacy,
						onCheckedChange = { navLegacy = it },
						icon = R.drawable.ic_bottom_navigation,

						shape = pos.shape,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.bar_blur),
						subtitle = stringResource(R.string.bar_blur_summary),
						checked = !reduceDynamicBlur,
						onCheckedChange = { enabled ->
							barBlur = enabled
							appSettings?.setReduceDynamicBlur(!enabled)
						},
						icon = R.drawable.ic_blur,
						shape = pos.shape,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.pin_navigation_ui),
						subtitle = stringResource(R.string.pin_navigation_ui_summary),
						checked = navPinned,
						onCheckedChange = { navPinned = it },
						icon = R.drawable.ic_pin,
						
						shape = pos.shape,
					)
				}
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.exit_confirmation),
						subtitle = stringResource(R.string.exit_confirmation_summary),
						checked = exitConfirm,
						onCheckedChange = { exitConfirm = it },
						icon = R.drawable.ic_alert_outline,
						
						shape = pos.shape,
					)
				}
				if (dynamicShortcutsAvailable) {
					item { pos ->
						SwitchSettingsItem(
							title = stringResource(R.string.history_shortcuts),
							subtitle = stringResource(R.string.history_shortcuts_summary),
							checked = dynamicShortcuts,
							onCheckedChange = { dynamicShortcuts = it },
							icon = R.drawable.ic_shortcut,
							
							shape = pos.shape,
						)
					}
				}
			}
		}
		item { Spacer(Modifier.height(8.dp).fillMaxWidth()) }
		item {
			// PIN works without a device screen lock, so the option is always available; the method
			// chooser greys out the device-auth choice when biometric/credential auth is unsupported.
			val protectAppSummary = stringResource(R.string.require_unlock_summary)
			val protectTimeoutEntries = remember(resources) {
				AppProtectionTimeout.entries.map { resources.getString(it.titleResId) }
			}
			val protectTimeoutValues = remember { AppProtectionTimeout.entries.names().toList() }
			val screenshotsPolicyEntries = remember(resources) {
				resources.getStringArray(R.array.screenshots_policy).toList()
			}
			val screenshotsPolicyValues = remember { ScreenshotsPolicy.entries.names().toList() }
			SettingsGroup(title = stringResource(R.string.privacy)) {
				item { pos ->
					SwitchSettingsItem(
						title = stringResource(R.string.require_unlock),
						subtitle = protectAppSummary,
						checked = protectApp,
						onCheckedChange = { requested ->
							// The actual pref write happens in the fragment's callback after the
							// user picks a lock method (or confirms a PIN).
							onProtectToggle(requested)
						},
						icon = R.drawable.ic_lock,

						shape = pos.shape,
					)
				}
				item { pos ->
					ListSettingsItem(
						title = stringResource(R.string.require_unlock_after),
						entries = protectTimeoutEntries,
						entryValues = protectTimeoutValues,
						selectedValue = protectAppTimeout,
						onValueChange = { protectAppTimeout = it },
						icon = R.drawable.ic_timer,

						shape = pos.shape,
						enabled = protectApp,
					)
				}
				item { pos ->
					ListSettingsItem(
						title = stringResource(R.string.screenshots_policy),
						entries = screenshotsPolicyEntries,
						entryValues = screenshotsPolicyValues,
						selectedValue = screenshotsPolicy,
						onValueChange = { screenshotsPolicy = it },
						icon = R.drawable.ic_eye,
						
						shape = pos.shape,
					)
				}
			}
		}
		item { Spacer(Modifier.height(24.dp).fillMaxWidth()) }
	}
}

private var cachedAppLocales: List<Pair<String, String>>? = null

private fun getCachedAppLocales(context: android.content.Context): List<Pair<String, String>> {
	cachedAppLocales?.let { return it }
	val loaded = context.getLocalesConfig().toList().sortedWithSafe(LocaleComparator()).map {
		it.getDisplayName(it).toTitleCase(it) to it.toLanguageTag()
	}
	cachedAppLocales = loaded
	return loaded
}


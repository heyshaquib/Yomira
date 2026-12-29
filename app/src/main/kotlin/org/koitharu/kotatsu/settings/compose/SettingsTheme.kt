package org.koitharu.kotatsu.settings.compose

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.view.View
import android.view.Window
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import dagger.hilt.android.EntryPointAccessors
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.prefs.AccentColor
import org.koitharu.kotatsu.core.prefs.AppFont
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.prefs.ThemeMode
import org.koitharu.kotatsu.core.ui.BaseActivityEntryPoint
import org.koitharu.kotatsu.core.ui.BaseFullscreenActivity
import org.koitharu.kotatsu.core.util.ext.findActivity
import org.koitharu.kotatsu.ui.utils.rememberIosOverscrollFactory

// iOS System Red / Mornye accent colors (matched 1:1 to Melodrift Theme.kt).
val AccentRed = Color(0xFFFA2D48)
val SystemRedDark = Color(0xFFFF453A)
val SystemRedLight = Color(0xFFFF3B30)

val LocalAccentColor = staticCompositionLocalOf { AccentColor.RED }
val LocalThemeDark = staticCompositionLocalOf { false }
val LocalAppSettings = staticCompositionLocalOf<AppSettings?> { null }

private val DarkColors = darkColorScheme(
	primary = Color.White,
	onPrimary = Color.Black,
	primaryContainer = Color(0xFF2C2C2E),
	onPrimaryContainer = Color.White,
	secondary = Color(0xFF8E8E93),
	onSecondary = Color.Black,
	secondaryContainer = Color(0xFF1C1C1E),
	onSecondaryContainer = Color.White,
	tertiary = Color.White,
	onTertiary = Color.Black,
	tertiaryContainer = Color(0xFF2C2C2E),
	onTertiaryContainer = Color.White,
	background = Color.Black,
	onBackground = Color.White,
	surface = Color(0xFF0D0D0F),
	onSurface = Color.White,
	surfaceVariant = Color(0xFF1C1C1E),
	onSurfaceVariant = Color(0xFF8E8E93),
	surfaceDim = Color.Black,
	surfaceBright = Color(0xFF2C2C2E),
	surfaceContainerLowest = Color.Black,
	surfaceContainerLow = Color(0xFF0D0D0F),
	surfaceContainer = Color(0xFF1C1C1E),
	surfaceContainerHigh = Color(0xFF242426),
	surfaceContainerHighest = Color(0xFF2C2C2E),
	inverseSurface = Color(0xFFF2F2F7),
	inverseOnSurface = Color.Black,
	error = SystemRedDark,
	onError = Color.Black,
	errorContainer = Color(0xFF4C1116),
	onErrorContainer = Color(0xFFFFDADA),
	outline = Color(0xFF2C2C2E),
	outlineVariant = Color(0xFF2C2C2E),
)

private val LightColors = lightColorScheme(
	primary = Color.Black,
	onPrimary = Color.White,
	primaryContainer = Color(0xFFE5E5EA),
	onPrimaryContainer = Color.Black,
	secondary = Color(0xFF6E6E73),
	onSecondary = Color.White,
	secondaryContainer = Color(0xFFF2F2F7),
	onSecondaryContainer = Color.Black,
	tertiary = Color.Black,
	onTertiary = Color.White,
	tertiaryContainer = Color(0xFFE5E5EA),
	onTertiaryContainer = Color.Black,
	background = Color.White,
	onBackground = Color.Black,
	surface = Color(0xFFF7F7F9),
	onSurface = Color.Black,
	surfaceVariant = Color(0xFFF2F2F7),
	onSurfaceVariant = Color(0xFF6E6E73),
	surfaceDim = Color(0xFFF2F2F7),
	surfaceBright = Color.White,
	surfaceContainerLowest = Color.White,
	surfaceContainerLow = Color(0xFFF7F7F9),
	surfaceContainer = Color(0xFFF2F2F7),
	surfaceContainerHigh = Color(0xFFEBEBF0),
	surfaceContainerHighest = Color(0xFFE5E5EA),
	inverseSurface = Color(0xFF1C1C1E),
	inverseOnSurface = Color.White,
	error = SystemRedLight,
	onError = Color.White,
	errorContainer = Color(0xFFFFDAD6),
	onErrorContainer = Color(0xFF410002),
	outline = Color(0xFFE5E5EA),
	outlineVariant = Color(0xFFE5E5EA),
)

private val RedDarkColors = DarkColors.copy(
	primary = SystemRedDark,
	onPrimary = Color.Black,
	primaryContainer = Color(0xFF4C1116),
	onPrimaryContainer = Color(0xFFFFDADA),
	tertiary = SystemRedDark,
	onTertiary = Color.Black,
	tertiaryContainer = Color(0xFF4C1116),
	onTertiaryContainer = Color(0xFFFFDADA),
	inversePrimary = SystemRedLight,
)

private val RedLightColors = LightColors.copy(
	primary = SystemRedLight,
	onPrimary = Color.White,
	primaryContainer = Color(0xFFFFDAD6),
	onPrimaryContainer = Color(0xFF410002),
	tertiary = SystemRedLight,
	onTertiary = Color.White,
	tertiaryContainer = Color(0xFFFFDAD6),
	onTertiaryContainer = Color(0xFF410002),
	inversePrimary = SystemRedDark,
)

fun yomiraColorScheme(
	darkTheme: Boolean,
	accent: AccentColor = AccentColor.RED,
): ColorScheme = when (accent) {
	AccentColor.RED -> if (darkTheme) RedDarkColors else RedLightColors
	AccentColor.MONOCHROME -> if (darkTheme) DarkColors else LightColors
}

/**
 * SF Pro Display, drawn one weight lighter than it is asked for (exact Melodrift mapping).
 */
val SFProDisplay = FontFamily(
	Font(R.font.sf_pro_display_regular, FontWeight.W400),
	Font(R.font.sf_pro_display_regular, FontWeight.W500),
	Font(R.font.sf_pro_display_medium, FontWeight.W600),
	Font(R.font.sf_pro_display_semibold, FontWeight.W700),
	Font(R.font.sf_pro_display_bold, FontWeight.W800),
)

val SFProDisplayLegacy = FontFamily(
	Font(R.font.sf_pro_display_regular, FontWeight.W400),
	Font(R.font.sf_pro_display_medium, FontWeight.W500),
	Font(R.font.sf_pro_display_semibold, FontWeight.W600),
	Font(R.font.sf_pro_display_bold, FontWeight.W700),
	Font(R.font.sf_pro_display_heavy, FontWeight.W800),
)

val Vazirmatn = FontFamily(
	Font(R.font.vazirmatn_regular, FontWeight.W400),
	Font(R.font.vazirmatn_medium, FontWeight.W500),
	Font(R.font.vazirmatn_semibold, FontWeight.W600),
	Font(R.font.vazirmatn_bold, FontWeight.W700),
	Font(R.font.vazirmatn_extrabold, FontWeight.W800),
)

private val NoFontPadding = PlatformTextStyle(includeFontPadding = false)

private fun Typography.withFamily(family: FontFamily) = Typography(
	displayLarge = displayLarge.copy(fontFamily = family, platformStyle = NoFontPadding),
	displayMedium = displayMedium.copy(fontFamily = family, platformStyle = NoFontPadding),
	displaySmall = displaySmall.copy(fontFamily = family, platformStyle = NoFontPadding),
	headlineLarge = headlineLarge.copy(fontFamily = family, platformStyle = NoFontPadding),
	headlineMedium = headlineMedium.copy(fontFamily = family, platformStyle = NoFontPadding),
	headlineSmall = headlineSmall.copy(fontFamily = family, platformStyle = NoFontPadding),
	titleLarge = titleLarge.copy(fontFamily = family, platformStyle = NoFontPadding),
	titleMedium = titleMedium.copy(fontFamily = family, platformStyle = NoFontPadding),
	titleSmall = titleSmall.copy(fontFamily = family, platformStyle = NoFontPadding),
	bodyLarge = bodyLarge.copy(fontFamily = family, platformStyle = NoFontPadding),
	bodyMedium = bodyMedium.copy(fontFamily = family, platformStyle = NoFontPadding),
	bodySmall = bodySmall.copy(fontFamily = family, platformStyle = NoFontPadding),
	labelLarge = labelLarge.copy(fontFamily = family, platformStyle = NoFontPadding),
	labelMedium = labelMedium.copy(fontFamily = family, platformStyle = NoFontPadding),
	labelSmall = labelSmall.copy(fontFamily = family, platformStyle = NoFontPadding),
)

private val MelodriftTypography = Typography(
	displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.5).sp),
	displayMedium = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.4).sp),
	displaySmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.3).sp),
	headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.4).sp),
	headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.25).sp),
	headlineSmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp),
	titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp),
	titleMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.05.sp),
	titleSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.1.sp),
	bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.2.sp),
	bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.3.sp),
	bodySmall = TextStyle(fontWeight = FontWeight.W400, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.3.sp),
	labelLarge = TextStyle(fontWeight = FontWeight.W600, fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.15.sp),
	labelMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.25.sp),
	labelSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.3.sp),
).withFamily(SFProDisplay)

private val LegacyTypography = Typography(
	displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.8).sp),
	displayMedium = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.7).sp),
	displaySmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.5).sp),
	headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.7).sp),
	headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = (-0.4).sp),
	headlineSmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.3).sp),
	titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.3).sp),
	titleMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = (-0.2).sp),
	titleSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 14.sp, lineHeight = 20.sp),
	bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 16.sp, lineHeight = 22.sp),
	bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 14.sp, lineHeight = 20.sp),
	bodySmall = TextStyle(fontWeight = FontWeight.W400, fontSize = 12.sp, lineHeight = 16.sp),
	labelLarge = TextStyle(fontWeight = FontWeight.W600, fontSize = 15.sp, lineHeight = 20.sp),
	labelMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 12.sp, lineHeight = 16.sp),
	labelSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 11.sp, lineHeight = 14.sp),
).withFamily(SFProDisplayLegacy)

private val VazirmatnTypography = Typography(
	displayLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 34.sp, lineHeight = 40.sp),
	displayMedium = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, lineHeight = 36.sp),
	displaySmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 26.sp, lineHeight = 32.sp),
	headlineLarge = TextStyle(fontWeight = FontWeight.W800, fontSize = 30.sp, lineHeight = 36.sp),
	headlineMedium = TextStyle(fontWeight = FontWeight.W700, fontSize = 22.sp, lineHeight = 28.sp),
	headlineSmall = TextStyle(fontWeight = FontWeight.W700, fontSize = 20.sp, lineHeight = 26.sp),
	titleLarge = TextStyle(fontWeight = FontWeight.W700, fontSize = 20.sp, lineHeight = 26.sp),
	titleMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 16.sp, lineHeight = 22.sp),
	titleSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 14.sp, lineHeight = 20.sp),
	bodyLarge = TextStyle(fontWeight = FontWeight.W400, fontSize = 16.sp, lineHeight = 22.sp),
	bodyMedium = TextStyle(fontWeight = FontWeight.W400, fontSize = 14.sp, lineHeight = 20.sp),
	bodySmall = TextStyle(fontWeight = FontWeight.W400, fontSize = 12.sp, lineHeight = 16.sp),
	labelLarge = TextStyle(fontWeight = FontWeight.W600, fontSize = 15.sp, lineHeight = 20.sp),
	labelMedium = TextStyle(fontWeight = FontWeight.W600, fontSize = 12.sp, lineHeight = 16.sp),
	labelSmall = TextStyle(fontWeight = FontWeight.W600, fontSize = 11.sp, lineHeight = 14.sp),
).withFamily(Vazirmatn)

private val YomiraShapes = Shapes(
	extraSmall = RoundedCornerShape(4.dp),
	small = RoundedCornerShape(8.dp),
	medium = RoundedCornerShape(16.dp),
	large = RoundedCornerShape(24.dp),
	extraLarge = RoundedCornerShape(28.dp),
)

object YomiraFonts {
	@Volatile
	var appFont: AppFont = AppFont.DEFAULT
}

fun TextStyle.asHero(tabularNumbers: Boolean = false): TextStyle = copy(
	fontFamily = if (YomiraFonts.appFont == AppFont.LEGACY) SFProDisplayLegacy else SFProDisplay,
	fontWeight = FontWeight.W800,
	fontFeatureSettings = if (tabularNumbers) "tnum" else fontFeatureSettings,
)

fun TextStyle.asDisplayTitle(tabularNumbers: Boolean = false): TextStyle = copy(
	fontFamily = if (YomiraFonts.appFont == AppFont.LEGACY) SFProDisplayLegacy else SFProDisplay,
	fontWeight = FontWeight.W700,
	fontFeatureSettings = if (tabularNumbers) "tnum" else fontFeatureSettings,
)

/**
 * Draws the status and navigation bar glyphs dark or light.
 */
@Composable
fun SystemBarIcons(dark: Boolean) {
	val view = LocalView.current
	if (view.isInEditMode) return
	val window = findWindow(view) ?: return
	SideEffect {
		WindowCompat.getInsetsController(window, view).apply {
			isAppearanceLightStatusBars = dark
			isAppearanceLightNavigationBars = dark
		}
	}
}

private fun findWindow(view: View): Window? {
	var parent: Any? = view.parent
	while (parent is View) {
		parent = parent.parent
	}
	if (parent is DialogWindowProvider) return parent.window
	var ctx = view.context
	while (ctx is ContextWrapper) {
		if (ctx is Activity) return ctx.window
		ctx = ctx.baseContext
	}
	return null
}

@Composable
fun YomiraTheme(
	darkThemeOverride: Boolean? = null,
	syncSystemBars: Boolean = true,
	useIosOverscroll: Boolean = true,
	content: @Composable () -> Unit,
) {
	val ctx = LocalContext.current
	val settings = remember(ctx) {
		runCatching {
			EntryPointAccessors.fromApplication<BaseActivityEntryPoint>(ctx.applicationContext).settings
		}.getOrNull()
	}
	val themeMode by settings?.themeMode?.collectAsState() ?: remember {
		androidx.compose.runtime.mutableStateOf(ThemeMode.SYSTEM)
	}
	val accent by settings?.accentColor?.collectAsState() ?: remember {
		androidx.compose.runtime.mutableStateOf(AccentColor.RED)
	}
	val appFont by settings?.appFont?.collectAsState() ?: remember {
		androidx.compose.runtime.mutableStateOf(AppFont.DEFAULT)
	}
	YomiraFonts.appFont = appFont

	val systemDark = isSystemInDarkTheme()
	val darkTheme = darkThemeOverride ?: when (themeMode) {
		ThemeMode.SYSTEM -> systemDark
		ThemeMode.LIGHT -> false
		ThemeMode.DARK -> true
	}

	val scheme = remember(darkTheme, accent) {
		yomiraColorScheme(darkTheme = darkTheme, accent = accent)
	}
	val isPersian = LocalConfiguration.current.locales.get(0)?.language == "fa"
	val typography = when {
		isPersian -> VazirmatnTypography
		appFont == AppFont.LEGACY -> LegacyTypography
		else -> MelodriftTypography
	}

	@Suppress("DEPRECATION")
	val rippleConfig = remember(darkTheme) {
		RippleConfiguration(
			rippleAlpha = RippleAlpha(
				draggedAlpha = 0.16f,
				focusedAlpha = 0.12f,
				hoveredAlpha = 0.08f,
				pressedAlpha = if (darkTheme) 0.22f else 0.16f,
			),
		)
	}

	val isFullscreenActivity = remember(ctx) {
		ctx.findActivity() is BaseFullscreenActivity<*>
	}
	if (syncSystemBars && !isFullscreenActivity) {
		SystemBarIcons(dark = !darkTheme)
	}

	val iosOverscroll = rememberIosOverscrollFactory()
	MaterialExpressiveTheme(
		colorScheme = scheme,
		motionScheme = MotionScheme.expressive(),
		shapes = YomiraShapes,
		typography = typography,
	) {
		val baseValues = arrayOf(
			LocalAccentColor provides accent,
			LocalThemeDark provides darkTheme,
			LocalAppSettings provides settings,
			LocalContentColor provides scheme.onSurface,
			LocalRippleConfiguration provides rippleConfig,
		)
		if (useIosOverscroll) {
			CompositionLocalProvider(
				*baseValues,
				LocalOverscrollFactory provides iosOverscroll,
				content = content,
			)
		} else {
			CompositionLocalProvider(
				*baseValues,
				content = content,
			)
		}
	}
}

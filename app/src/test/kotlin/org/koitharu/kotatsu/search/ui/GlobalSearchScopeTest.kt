package org.koitharu.kotatsu.search.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GlobalSearchScopeTest {

	@Test
	fun `all main layouts host the compose top bar and search overlay`() {
		val layouts = listOf(
			"layout/activity_main.xml",
			"layout-w600dp-land/activity_main.xml",
			"layout-w840dp/activity_main.xml",
		)

		assertTrue(layouts.all { resource(it).contains("android:id=\"@+id/layout_search\"") })
		assertTrue(layouts.all { resource(it).contains("android:id=\"@+id/top_banners\"") })
		assertTrue(layouts.all { resource(it).contains("android:id=\"@+id/search_overlay\"") })
	}

	@Test
	fun `scope choice on the results screen is persisted`() {
		val settings = source("core/prefs/AppSettings.kt")
		val search = source("search/ui/multi/SearchViewModel.kt")

		assertTrue(settings.contains("varisGlobalSearchNovelScope:Boolean"))
		assertTrue(settings.contains("KEY_GLOBAL_SEARCH_NOVEL_SCOPE"))
		assertTrue(search.contains("MutableStateFlow(settings.isGlobalSearchNovelScope)"))
		assertTrue(search.contains("settings.isGlobalSearchNovelScope=isNovel"))
	}

	@Test
	fun `global results use the Explore source classification everywhere`() {
		val search = source("search/ui/multi/SearchViewModel.kt")

		assertTrue(search.contains("sources.filter{it.isNovelSource==isNovel}"))
		assertTrue(search.contains(".filter{it.source.isNovelSource==isNovelScope}"))
		assertTrue(search.contains("isNovelScope:Boolean,):SearchResultsListModel?=if(isNovelScope){null}"))
	}

	@Test
	fun `search filters default off and persist later user changes`() {
		val settings = source("core/prefs/AppSettings.kt")
		val search = source("search/ui/multi/SearchViewModel.kt")
		val screen = source("search/ui/multi/SearchResultsScreen.kt")

		assertTrue(settings.contains("varisSearchPinnedOnly:Boolean"))
		assertTrue(settings.contains("varisSearchLocalOnly:Boolean"))
		assertTrue(settings.contains("prefs.getBoolean(KEY_SEARCH_PINNED_ONLY,false)"))
		assertTrue(settings.contains("prefs.getBoolean(KEY_SEARCH_LOCAL_ONLY,false)"))
		assertTrue(settings.contains("putBoolean(KEY_SEARCH_PINNED_ONLY,value)"))
		assertTrue(settings.contains("putBoolean(KEY_SEARCH_LOCAL_ONLY,value)"))
		assertTrue(search.contains("MutableStateFlow(settings.isSearchPinnedOnly)"))
		assertTrue(search.contains("MutableStateFlow(settings.isSearchLocalOnly)"))
		assertTrue(search.contains("settings.isSearchPinnedOnly=value"))
		assertTrue(search.contains("settings.isSearchLocalOnly=value"))
		assertTrue(screen.contains("action_filter_pinned_only)?.run{isChecked=pinnedOnly"))
		assertTrue(screen.contains("action_filter_local_only)?.isChecked=localOnly"))
	}
	private fun resource(relativePath: String): String {
		return sequenceOf(
			File("src/main/res", relativePath),
			File("app/src/main/res", relativePath),
		).firstOrNull(File::isFile)?.readText()
			?: error("Cannot find production resource: $relativePath")
	}

	private fun source(relativePath: String): String {
		return sequenceOf(
			File("src/main/kotlin/org/koitharu/kotatsu", relativePath),
			File("app/src/main/kotlin/org/koitharu/kotatsu", relativePath),
		).firstOrNull(File::isFile)?.readText()
			?.replace(Regex("""//[^\r\n]*"""), "")
			?.replace(Regex("""\s+"""), "")
			?: error("Cannot find production source: $relativePath")
	}
}

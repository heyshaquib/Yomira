package org.koitharu.kotatsu.settings

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.widget.Toast
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.alternatives.domain.MigrateUseCase
import org.koitharu.kotatsu.core.os.isDozeIgnoreAvailable
import org.koitharu.kotatsu.core.parser.MangaDataRepository
import org.koitharu.kotatsu.core.parser.MangaRepository
import org.koitharu.kotatsu.core.prefs.AppSettings
import org.koitharu.kotatsu.core.prefs.TriStateOption
import org.koitharu.kotatsu.core.ui.BaseViewModel
import org.koitharu.kotatsu.core.util.ext.printStackTraceDebug
import org.koitharu.kotatsu.core.util.ext.resolveFile
import org.koitharu.kotatsu.core.util.ext.toFileNameSafe
import org.koitharu.kotatsu.core.util.ext.toLegacyFileNameSafe
import org.koitharu.kotatsu.download.ui.worker.DownloadWorker
import org.koitharu.kotatsu.favourites.domain.FavouritesRepository
import org.koitharu.kotatsu.local.data.LocalStorageManager
import org.koitharu.kotatsu.local.data.MangaIndex
import org.koitharu.kotatsu.local.data.index.LocalMangaIndex
import org.koitharu.kotatsu.local.data.input.LocalMangaParser
import org.koitharu.kotatsu.mihon.MihonExtensionManager
import org.koitharu.kotatsu.parsers.model.MangaChapter
import org.koitharu.kotatsu.parsers.util.nullIfEmpty
import org.koitharu.kotatsu.parsers.util.runCatchingCancellable
import java.io.File
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class DownloadsSettingsViewModel @Inject constructor(
	@ApplicationContext private val appContext: Context,
	private val storageManager: LocalStorageManager,
	private val downloadsScheduler: DownloadWorker.Scheduler,
	private val settings: AppSettings,
	private val favouritesRepository: FavouritesRepository,
	private val localMangaIndex: LocalMangaIndex,
	private val mangaRepositoryFactory: MangaRepository.Factory,
	private val mangaDataRepository: MangaDataRepository,
	private val migrateUseCase: MigrateUseCase,
	private val mihonExtensionManager: MihonExtensionManager,
) : BaseViewModel(), SharedPreferences.OnSharedPreferenceChangeListener {

	enum class MigrationChoice {
		MIGRATE,
		KEEP,
	}

	data class MigrationPrompt(
		val mangaTitle: String,
		val localSource: String,
		val favoriteSource: String,
		val decision: CompletableDeferred<MigrationChoice>,
	)

	private val _storageSummary = MutableStateFlow<String?>(null)
	val storageSummary: StateFlow<String?> = _storageSummary.asStateFlow()

	private val _directoryCount = MutableStateFlow(0)
	val directoryCount: StateFlow<Int> = _directoryCount.asStateFlow()

	private val _pagesDirSummary = MutableStateFlow<String?>(null)
	val pagesDirSummary: StateFlow<String?> = _pagesDirSummary.asStateFlow()

	private val _dozeAvailable = MutableStateFlow(appContext.isDozeIgnoreAvailable())
	val dozeAvailable: StateFlow<Boolean> = _dozeAvailable.asStateFlow()

	private val _migrationPrompt = MutableStateFlow<MigrationPrompt?>(null)
	val migrationPrompt: StateFlow<MigrationPrompt?> = _migrationPrompt.asStateFlow()

	init {
		settings.subscribe(this)
		refreshAsync()
	}

	override fun onCleared() {
		settings.unsubscribe(this)
		_migrationPrompt.value?.decision?.complete(MigrationChoice.KEEP)
		_migrationPrompt.value = null
	}

	override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) {
		when (key) {
			AppSettings.KEY_LOCAL_STORAGE,
			AppSettings.KEY_LOCAL_MANGA_DIRS,
			AppSettings.KEY_PAGES_SAVE_DIR -> refreshAsync()
		}
	}

	fun refreshDozeAvailability() {
		_dozeAvailable.value = appContext.isDozeIgnoreAvailable()
	}

	fun getPagesSaveDirUri(): Uri? = settings.getPagesSaveDir(appContext)?.uri

	fun onDirectoryPicked(uri: Uri) {
		storageManager.takePermissions(uri)
		val doc = DocumentFile.fromTreeUri(appContext, uri)?.takeIf { it.canWrite() }
		settings.setPagesSaveDir(doc?.uri)
	}

	fun updateDownloadsConstraints() {
		viewModelScope.launch {
			try {
				withContext(Dispatchers.Default) {
					val option = when (settings.allowDownloadOnMeteredNetwork) {
						TriStateOption.ENABLED -> true
						TriStateOption.ASK -> return@withContext
						TriStateOption.DISABLED -> false
					}
					downloadsScheduler.updateConstraints(option)
				}
			} catch (e: Exception) {
				e.printStackTraceDebug()
			}
		}
	}

	fun resolveMigrationPrompt(choice: MigrationChoice) {
		val prompt = _migrationPrompt.value ?: return
		_migrationPrompt.value = null
		prompt.decision.complete(choice)
	}

	fun rebuildDownloadsIndex() {
		viewModelScope.launch(Dispatchers.IO) {
			withContext(Dispatchers.Main) {
				Toast.makeText(appContext, R.string.rebuild_downloads_index_started, Toast.LENGTH_SHORT).show()
			}
			var updatedCount = 0
			try {
				val favorites = favouritesRepository.getAllManga()
				val roots = storageManager.getReadableDirs()
				for (favorite in favorites) {
					val safeTitles = setOf(favorite.title.toFileNameSafe(), favorite.title.toLegacyFileNameSafe())
					for (root in roots) for (safeTitle in safeTitles) {
						val mangaFolder = File(root, safeTitle)
						if (mangaFolder.isDirectory) {
							val indexFile = File(mangaFolder, "index.json")
							val oldIndexJson = if (indexFile.isFile) {
								runCatching { JSONObject(indexFile.readText()) }.getOrNull()
							} else {
								null
							}

							var currentFavorite = favorite
							var skipFolder = false

							if (oldIndexJson != null) {
								val oldId = oldIndexJson.optLong("id", 0L)
								val oldSource = oldIndexJson.optString("source").nullIfEmpty()
								if (oldId != 0L && oldId != favorite.id && oldSource != null) {
									if (!isSameOrSimilarSource(oldSource, favorite.source.name)) {
										val localMangaInfo = runCatching { LocalMangaParser(mangaFolder).getMangaInfo() }.getOrNull()
										if (localMangaInfo != null) {
											val choice = askMigrationChoice(
												mangaTitle = favorite.title,
												localSource = localMangaInfo.source.name,
												favoriteSource = favorite.source.name,
											)
											if (choice == MigrationChoice.MIGRATE) {
												migrateUseCase(oldManga = favorite, newManga = localMangaInfo)
												currentFavorite = localMangaInfo
											} else {
												skipFolder = true
											}
										} else {
											skipFolder = true
										}
									}
								}
							}

							if (skipFolder) continue

							var chapters = mangaDataRepository.findMangaById(currentFavorite.id, withChapters = true)?.chapters.orEmpty()
							if (chapters.isEmpty()) {
								runCatchingCancellable {
									val repo = mangaRepositoryFactory.create(currentFavorite.source)
									val remote = repo.getDetails(currentFavorite)
									mangaDataRepository.storeManga(remote, replaceExisting = true, detailsFetched = true)
									chapters = remote.chapters.orEmpty()
								}.onFailure {
									it.printStackTraceDebug()
								}
							}

							val matched = matchChapters(mangaFolder, chapters, oldIndexJson)

							val newIndex = MangaIndex(null)
							newIndex.setMangaInfo(currentFavorite)

							val oldCoverEntry = oldIndexJson?.optString("cover_entry")?.nullIfEmpty()
							val coverName = when {
								oldCoverEntry != null && File(mangaFolder, oldCoverEntry).exists() -> oldCoverEntry
								File(mangaFolder, "cover.jpg").exists() -> "cover.jpg"
								File(mangaFolder, "cover.png").exists() -> "cover.png"
								else -> null
							}
							if (coverName != null) {
								newIndex.setCoverEntry(coverName)
							}

							for ((chapter, filename) in matched) {
								newIndex.addChapter(chapter, filename)
							}

							runCatching {
								indexFile.writeText(newIndex.toString())
								updatedCount++
							}.onFailure {
								it.printStackTraceDebug()
							}
						}
					}
				}

				localMangaIndex.update()
				withContext(Dispatchers.Main) {
					Toast.makeText(
						appContext,
						appContext.getString(R.string.rebuild_downloads_index_completed, updatedCount),
						Toast.LENGTH_LONG,
					).show()
				}
			} catch (e: CancellationException) {
				throw e
			} catch (e: Exception) {
				e.printStackTraceDebug()
				withContext(Dispatchers.Main) {
					Toast.makeText(appContext, "Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
				}
			}
		}
	}

	private fun refreshAsync() {
		viewModelScope.launch {
			val storage = withContext(Dispatchers.IO) { storageManager.getDefaultWriteableDir() }
			_storageSummary.value = if (storage != null) {
				storageManager.getDirectoryDisplayName(storage, isFullPath = true)
			} else {
				appContext.getString(R.string.not_available)
			}
			_directoryCount.value = withContext(Dispatchers.IO) { storageManager.getReadableDirs().size }
			val df = withContext(Dispatchers.IO) { settings.getPagesSaveDir(appContext) }
			_pagesDirSummary.value = df?.uri?.resolveFile(appContext)?.path
				?: df?.uri?.toString()
		}
	}

	private suspend fun askMigrationChoice(
		mangaTitle: String,
		localSource: String,
		favoriteSource: String,
	): MigrationChoice = withContext(Dispatchers.Main) {
		val deferred = CompletableDeferred<MigrationChoice>()
		_migrationPrompt.value = MigrationPrompt(
			mangaTitle = mangaTitle,
			localSource = localSource,
			favoriteSource = favoriteSource,
			decision = deferred,
		)
		deferred.await()
	}

	private fun getNormalizedSourceName(sourceName: String): String {
		val clean = sourceName.removePrefix("MIHON_").substringBefore(':')
		val sourceId = clean.toLongOrNull()
		if (sourceId != null) {
			val mihonSource = mihonExtensionManager.getMihonMangaSourceById(sourceId)
			if (mihonSource != null) {
				return mihonSource.displayName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
			}
		}
		return clean.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
	}

	private fun isSameOrSimilarSource(sourceA: String, sourceB: String): Boolean {
		if (sourceA == sourceB) return true
		val normA = getNormalizedSourceName(sourceA)
		val normB = getNormalizedSourceName(sourceB)
		return normA.isNotEmpty() && normB.isNotEmpty() && (normA == normB || normA.contains(normB) || normB.contains(normA))
	}

	private fun extractChapterNumber(filename: String): Float? {
		val name = filename.substringBeforeLast('.')
		val regexChapter = Regex("(?i)\\b(?:c|ch|chap|chapter)\\.?\\s*([0-9]+(?:\\.[0-9]+)?)")
		regexChapter.find(name)?.groupValues?.get(1)?.toFloatOrNull()?.let { return it }
		val regexNumber = Regex("([0-9]+(?:\\.[0-9]+)?)")
		val matches = regexNumber.findAll(name).toList()
		if (matches.isNotEmpty()) {
			matches.last().groupValues[1].toFloatOrNull()?.let { return it }
		}
		return null
	}

	private fun matchChapters(
		mangaFolder: File,
		chapters: List<MangaChapter>,
		oldIndexJson: JSONObject?,
	): Map<IndexedValue<MangaChapter>, String> {
		val matched = mutableMapOf<IndexedValue<MangaChapter>, String>()
		val remainingChapters = chapters.mapIndexed { idx, ch -> IndexedValue(idx, ch) }.toMutableList()
		val files = mangaFolder.listFiles()?.filter {
			val ext = it.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
			it.isFile && (ext == "cbz" || ext == "zip")
		}.orEmpty()

		if (oldIndexJson != null) {
			val oldChaptersJson = oldIndexJson.optJSONObject("chapters")
			if (oldChaptersJson != null) {
				val keys = oldChaptersJson.keys()
				while (keys.hasNext()) {
					val key = keys.next()
					val chJson = oldChaptersJson.getJSONObject(key)
					val fileName = chJson.optString("file").nullIfEmpty() ?: continue
					val file = File(mangaFolder, fileName)
					if (!file.exists()) continue

					val number = chJson.optDouble("number", Double.NaN)
					val name = chJson.optString("name").nullIfEmpty()
					val branch = chJson.optString("branch").nullIfEmpty()

					val match = remainingChapters.find {
						(!number.isNaN() && it.value.number == number.toFloat() && (branch == null || it.value.branch == branch))
					} ?: remainingChapters.find {
						(!number.isNaN() && it.value.number == number.toFloat())
					} ?: remainingChapters.find {
						(name != null && it.value.title?.equals(name, ignoreCase = true) == true)
					}

					if (match != null) {
						matched[match] = fileName
						remainingChapters.remove(match)
					}
				}
			}
		}

		val remainingFiles = files.filter { it.name !in matched.values }
		for (file in remainingFiles) {
			val nameWithoutExt = file.name.substringBeforeLast('.')
			val indexPart = nameWithoutExt.substringBefore('_').toIntOrNull() ?: nameWithoutExt.toIntOrNull()
			if (indexPart != null) {
				val match = remainingChapters.find { it.index == indexPart }
				if (match != null) {
					matched[match] = file.name
					remainingChapters.remove(match)
					continue
				}
			}

			val numberPart = extractChapterNumber(file.name)
			if (numberPart != null) {
				val match = remainingChapters.find { it.value.number == numberPart }
				if (match != null) {
					matched[match] = file.name
					remainingChapters.remove(match)
					continue
				}
			}
		}
		return matched
	}
}

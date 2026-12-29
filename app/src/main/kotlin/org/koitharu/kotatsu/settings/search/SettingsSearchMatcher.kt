package org.koitharu.kotatsu.settings.search

import java.text.Normalizer

fun filterSettingsItems(items: List<SettingsItem>, query: String): List<SettingsItem> {
	val normalizedQuery = query.normalizeSearchText()
	if (normalizedQuery.isBlank()) {
		return items
	}
	val tokens = normalizedQuery.split(' ').filter { it.isNotBlank() }
	return items.asSequence()
		.mapNotNull { item ->
			item.matchScore(normalizedQuery, tokens)?.let { score -> item to score }
		}
		.sortedWith(
			compareBy<Pair<SettingsItem, Int>> { it.second }
				.thenBy { it.first.breadcrumbs.joinToString(" > ") }
				.thenBy { it.first.title.toString() },
		)
		.map { it.first }
		.toList()
}

private fun SettingsItem.matchScore(query: String, tokens: List<String>): Int? {
	val normalizedTitle = title.toString().normalizeSearchText()
	val normalizedText = searchText.normalizeSearchText()
	return when {
		normalizedTitle == query -> 0
		normalizedTitle.startsWith(query) -> 1
		normalizedText.startsWith(query) -> 2
		tokens.all { normalizedTitle.contains(it) } -> 3
		tokens.all { normalizedText.contains(it) } -> 4
		else -> null
	}
}

private fun String.normalizeSearchText(): String {
	val decomposed = Normalizer.normalize(this, Normalizer.Form.NFD)
	return buildString(decomposed.length) {
		var lastWasSpace = true
		decomposed.forEach { char ->
			when {
				Character.getType(char) == Character.NON_SPACING_MARK.toInt() -> Unit
				char.isLetterOrDigit() -> {
					append(char.lowercaseChar())
					lastWasSpace = false
				}
				!lastWasSpace -> {
					append(' ')
					lastWasSpace = true
				}
			}
		}
	}.trim()
}

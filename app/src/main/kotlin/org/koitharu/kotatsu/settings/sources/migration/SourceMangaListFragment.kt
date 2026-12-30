package org.koitharu.kotatsu.settings.sources.migration

import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.view.ActionMode
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil3.ImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.ui.dialog.showConfirmDialog
import org.koitharu.kotatsu.core.ui.list.fastscroll.ListMarginEnd
import org.koitharu.kotatsu.core.ui.list.fastscroll.ListMarginStart
import org.koitharu.kotatsu.core.ui.list.fastscroll.ScrollbarBox
import org.koitharu.kotatsu.core.ui.util.applySelectionActionLimit
import org.koitharu.kotatsu.core.ui.util.RoundedTopShape
import org.koitharu.kotatsu.core.nav.AppRouter
import org.koitharu.kotatsu.core.nav.router
import org.koitharu.kotatsu.core.util.ext.mangaSourceExtra
import org.koitharu.kotatsu.parsers.model.Manga
import org.koitharu.kotatsu.settings.compose.BaseComposeSettingsFragment
import org.koitharu.kotatsu.settings.compose.ConfirmDialog
import org.koitharu.kotatsu.settings.compose.LocalSettingsContentPadding
import org.koitharu.kotatsu.settings.compose.LocalSettingsSheetStyle
import org.koitharu.kotatsu.settings.compose.ProvideSettingsBackInterceptor
import org.koitharu.kotatsu.settings.compose.ProvideSettingsTopBarActions
import org.koitharu.kotatsu.settings.compose.YomiraTheme
import org.koitharu.kotatsu.settings.compose.rememberSettingsViewModel
import javax.inject.Inject

@AndroidEntryPoint
class SourceMangaListFragment : BaseComposeSettingsFragment(0) {

	@Inject
	lateinit var imageLoader: ImageLoader

	private val viewModel by viewModels<SourceMangaListViewModel>()
	private var actionMode: ActionMode? = null

	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?,
	): View = ComposeView(requireContext()).apply {
		setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
		setContent {
			YomiraTheme {
				SourceMangaListRoute(
					imageLoader = imageLoader,
					onOpenDetails = { router.openDetails(it) },
					viewModel = viewModel,
				)
			}
		}
	}

	override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
		super.onViewCreated(view, savedInstanceState)
		viewLifecycleOwner.lifecycleScope.launch {
			viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
				viewModel.state
					.map { it.selectedIds }
					.distinctUntilChanged()
					.collect(::syncActionMode)
			}
		}
	}

	override fun onResume() {
		super.onResume()
		(activity as? org.koitharu.kotatsu.settings.SettingsActivity)?.setSectionTitle(viewModel.sourceTitle)
	}

	private fun syncActionMode(selectedIds: Set<Long>) {
		if (selectedIds.isEmpty()) {
			actionMode?.finish()
			return
		}
		if (actionMode == null) {
			actionMode = (requireActivity() as AppCompatActivity).startSupportActionMode(actionModeCallback)
		}
		actionMode?.title = selectedIds.size.toString()
		actionMode?.invalidate()
	}

	private val actionModeCallback = object : ActionMode.Callback {
		override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
			menu.add(Menu.NONE, ACTION_REMOVE, Menu.NONE, R.string.remove_from_favourites_and_history).apply {
				setIcon(R.drawable.ic_delete)
				setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
			}
			menu.add(Menu.NONE, ACTION_SELECT_RANGE, Menu.NONE, R.string.select_range).apply {
				setIcon(R.drawable.ic_select_range)
				setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
			}
			menu.add(Menu.NONE, ACTION_SELECT_ALL, Menu.NONE, android.R.string.selectAll).apply {
				setIcon(R.drawable.ic_select_group)
				setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
			}
			return true
		}

		override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean {
			val state = viewModel.state.value
			mode.title = state.selectedIds.size.toString()
			menu.findItem(ACTION_SELECT_ALL)?.isVisible = state.selectedIds.size < state.manga.size
			val selectedIndices = state.manga.mapIndexedNotNull { index, manga ->
				index.takeIf { manga.id in state.selectedIds }
			}
			menu.findItem(ACTION_SELECT_RANGE)?.isVisible =
				selectedIndices.size >= 2 &&
					selectedIndices.last() - selectedIndices.first() + 1 > selectedIndices.size
			menu.applySelectionActionLimit()
			return true
		}

		override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
			return when (item.itemId) {
				ACTION_REMOVE -> {
					showConfirmDialog(
						context = requireContext(),
						icon = R.drawable.ic_delete,
						title = getString(R.string.remove_from_favourites_and_history),
						message = getString(R.string.remove_from_favourites_and_history_confirm),
						confirmLabel = getString(R.string.remove),
						destructive = true,
					) {
						viewModel.removeSelected()
						mode.finish()
					}
					true
				}

				ACTION_SELECT_RANGE -> {
					viewModel.selectRange()
					true
				}

				ACTION_SELECT_ALL -> {
					viewModel.selectAll()
					true
				}

				else -> false
			}
		}

		override fun onDestroyActionMode(mode: ActionMode) {
			actionMode = null
			viewModel.clearSelection()
		}
	}

	companion object {
		private const val ACTION_REMOVE = 0x524D56
		private const val ACTION_SELECT_RANGE = 0x524E47
		private const val ACTION_SELECT_ALL = 0x53414C
		const val ARG_SOURCE_KEYS = "source_keys"
		const val ARG_SOURCE_TITLE = "source_title"

		fun args(sourceKeys: Collection<String>, sourceTitle: String) = Bundle(2).apply {
			putStringArray(ARG_SOURCE_KEYS, sourceKeys.toTypedArray())
			putString(ARG_SOURCE_TITLE, sourceTitle)
		}
	}
}

@Composable
fun SourceMangaListRoute(
	imageLoader: ImageLoader,
	onOpenDetails: (Manga) -> Unit,
	viewModel: SourceMangaListViewModel = rememberSettingsViewModel(),
) {
	val state by viewModel.state.collectAsState()
	val sheetStyle = LocalSettingsSheetStyle.current
	var confirmRemove by remember { mutableStateOf(false) }

	if (sheetStyle) {
		BackHandler(enabled = state.selectedIds.isNotEmpty()) {
			viewModel.clearSelection()
		}
		ProvideSettingsBackInterceptor(enabled = state.selectedIds.isNotEmpty()) {
			viewModel.clearSelection()
			true
		}
		val selectedIndices = remember(state.manga, state.selectedIds) {
			state.manga.mapIndexedNotNull { index, manga -> index.takeIf { manga.id in state.selectedIds } }
		}
		val canSelectRange = selectedIndices.size >= 2 &&
			selectedIndices.last() - selectedIndices.first() + 1 > selectedIndices.size
		val canSelectAll = state.selectedIds.size < state.manga.size
		ProvideSettingsTopBarActions(
			state.selectedIds,
			canSelectRange,
			canSelectAll,
			actions = if (state.selectedIds.isNotEmpty()) {
				{
					Row(verticalAlignment = Alignment.CenterVertically) {
						if (canSelectRange) {
							IconButton(onClick = viewModel::selectRange) {
								Icon(
									painter = painterResource(R.drawable.ic_select_range),
									contentDescription = stringResource(R.string.select_range),
								)
							}
						}
						if (canSelectAll) {
							IconButton(onClick = viewModel::selectAll) {
								Icon(
									painter = painterResource(R.drawable.ic_select_group),
									contentDescription = stringResource(android.R.string.selectAll),
								)
							}
						}
						IconButton(onClick = { confirmRemove = true }) {
							Icon(
								painter = painterResource(R.drawable.ic_delete),
								contentDescription = stringResource(R.string.remove_from_favourites_and_history),
								tint = MaterialTheme.colorScheme.error,
							)
						}
					}
				}
			} else {
				null
			},
		)
	}

	SourceMangaListScreen(
		state = state,
		imageLoader = imageLoader,
		onMangaClick = { manga ->
			if (state.selectedIds.isEmpty()) {
				onOpenDetails(manga)
			} else {
				viewModel.toggleSelection(manga.id)
			}
		},
		onMangaLongClick = { viewModel.toggleSelection(it.id) },
	)

	if (confirmRemove) {
		ConfirmDialog(
			title = stringResource(R.string.remove_from_favourites_and_history),
			message = stringResource(R.string.remove_from_favourites_and_history_confirm),
			confirmLabel = stringResource(R.string.remove),
			icon = R.drawable.ic_delete,
			destructive = true,
			onConfirm = {
				viewModel.removeSelected()
			},
			onDismiss = { confirmRemove = false },
		)
	}
}

@Composable
private fun SourceMangaListScreen(
	state: SourceMangaListState,
	imageLoader: ImageLoader,
	onMangaClick: (Manga) -> Unit,
	onMangaLongClick: (Manga) -> Unit,
) {
	if (state.isLoading) {
		Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
			LoadingIndicator()
		}
		return
	}
	val listState = rememberLazyListState()
	val sheetStyle = LocalSettingsSheetStyle.current
	val contentPadding = if (sheetStyle) {
		PaddingValues(
			top = LocalSettingsContentPadding.current.calculateTopPadding(),
			bottom = LocalSettingsContentPadding.current.calculateBottomPadding(),
		)
	} else {
		PaddingValues()
	}
	ScrollbarBox(
		state = listState,
		modifier = if (sheetStyle) Modifier else Modifier.navigationBarsPadding(),
		sectionTitleAt = { state.manga.getOrNull(it)?.title },
	) {
		LazyColumn(
			state = listState,
			contentPadding = contentPadding,
			modifier = Modifier
				.fillMaxSize()
				// cut rows under the toolbar with a row's own radius, at a row's own edges
				.then(
					if (sheetStyle) {
						Modifier
					} else {
						Modifier.clip(RoundedTopShape(radius = 12.dp, startInset = ListMarginStart, endInset = ListMarginEnd))
					},
				),
		) {
			items(state.manga, key = Manga::id) { manga ->
				SourceMangaRow(
					manga = manga,
					imageLoader = imageLoader,
					isSelected = manga.id in state.selectedIds,
					onClick = { onMangaClick(manga) },
					onLongClick = { onMangaLongClick(manga) },
				)
				HorizontalDivider(
					modifier = Modifier.padding(start = 92.dp, end = ListMarginEnd),
					color = MaterialTheme.colorScheme.outlineVariant,
				)
			}
		}
	}
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SourceMangaRow(
	manga: Manga,
	imageLoader: ImageLoader,
	isSelected: Boolean,
	onClick: () -> Unit,
	onLongClick: () -> Unit,
) {
	val context = LocalContext.current
	val coverRequest = remember(manga.id, manga.coverUrl, manga.source) {
		manga.coverUrl?.takeIf { it.isNotBlank() }?.let { coverUrl ->
			ImageRequest.Builder(context)
				.data(coverUrl)
				.mangaSourceExtra(manga.source)
				.build()
		}
	}
	Row(
		modifier = Modifier
			.fillMaxWidth()
			.padding(start = ListMarginStart, end = ListMarginEnd, top = 2.dp, bottom = 2.dp)
			.clip(RoundedCornerShape(12.dp))
			.heightIn(min = 84.dp)
			.background(
				if (isSelected) {
					MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
				} else {
					Color.Transparent
				},
			)
			.then(
				if (isSelected) {
					Modifier.border(
						width = 1.dp,
						color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
						shape = RoundedCornerShape(12.dp),
					)
				} else {
					Modifier
				},
			)
			.combinedClickable(onClick = onClick, onLongClick = onLongClick)
			.padding(horizontal = 8.dp, vertical = 6.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Box(
			modifier = Modifier
				.width(60.dp)
				.aspectRatio(0.72f)
				.clip(RoundedCornerShape(8.dp))
				.background(MaterialTheme.colorScheme.surfaceContainerHighest),
			contentAlignment = Alignment.Center,
		) {
			Icon(
				painter = painterResource(R.drawable.ic_placeholder),
				contentDescription = null,
				tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
				modifier = Modifier.size(36.dp),
			)
			if (coverRequest != null) {
				AsyncImage(
					model = coverRequest,
					imageLoader = imageLoader,
					contentDescription = null,
					contentScale = ContentScale.Crop,
					modifier = Modifier.fillMaxSize(),
				)
			}
		}
		Spacer(Modifier.width(16.dp))
		Column(modifier = Modifier.weight(1f)) {
			Text(
				text = manga.title,
				style = MaterialTheme.typography.titleMedium,
				color = MaterialTheme.colorScheme.onSurface,
				maxLines = 2,
			)
			manga.authors.firstOrNull()?.let { author ->
				Text(
					text = author,
					style = MaterialTheme.typography.bodySmall,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					maxLines = 1,
				)
			}
		}
	}
}

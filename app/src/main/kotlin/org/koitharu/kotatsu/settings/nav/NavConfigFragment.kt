package org.koitharu.kotatsu.settings.nav

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import androidx.fragment.app.viewModels
import dagger.hilt.android.AndroidEntryPoint
import org.koitharu.kotatsu.R
import org.koitharu.kotatsu.core.prefs.NavItem
import org.koitharu.kotatsu.core.ui.dialog.DialogCornerAction
import org.koitharu.kotatsu.core.ui.dialog.ExpressiveDialogCard
import org.koitharu.kotatsu.core.ui.dialog.ExpressiveOptionGroupItem
import org.koitharu.kotatsu.core.util.ext.HapticEffect
import org.koitharu.kotatsu.core.util.ext.rememberHapticEffect
import org.koitharu.kotatsu.list.ui.model.TipModel
import org.koitharu.kotatsu.main.ui.nav.rememberAnyDrawablePainter
import org.koitharu.kotatsu.settings.compose.ActionSettingsItem
import org.koitharu.kotatsu.settings.compose.BaseComposeSettingsFragment
import org.koitharu.kotatsu.settings.compose.LocalSettingsItemColor
import org.koitharu.kotatsu.settings.compose.LocalSettingsSheetStyle
import org.koitharu.kotatsu.settings.compose.PlainInfoSettingsItem
import org.koitharu.kotatsu.settings.compose.SettingsGroup
import org.koitharu.kotatsu.settings.compose.SettingsScaffold
import org.koitharu.kotatsu.settings.compose.YomiraTheme
import org.koitharu.kotatsu.settings.compose.groupItemShape
import org.koitharu.kotatsu.settings.nav.model.NavItemAddModel
import org.koitharu.kotatsu.settings.nav.model.NavItemConfigModel
import org.koitharu.kotatsu.settings.reader.DragHandle
import org.koitharu.kotatsu.settings.reader.rememberReorderSlide
import kotlin.math.roundToInt

@AndroidEntryPoint
class NavConfigFragment : BaseComposeSettingsFragment(R.string.main_screen_sections) {

	private val viewModel by viewModels<NavConfigViewModel>()

	override fun onCreateView(
		inflater: LayoutInflater,
		container: ViewGroup?,
		savedInstanceState: Bundle?,
	): View = ComposeView(requireContext()).apply {
		setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
		setContent {
			YomiraTheme {
				NavConfigRoute(viewModel = viewModel)
			}
		}
	}
}

@Composable
fun NavConfigRoute(
	viewModel: NavConfigViewModel = org.koitharu.kotatsu.settings.compose.rememberSettingsViewModel(),
) {
	val content by viewModel.content.collectAsState()
	val navItems = remember(content) { content.filterIsInstance<NavItemConfigModel>() }
	val addModel = remember(content) { content.filterIsInstance<NavItemAddModel>().firstOrNull() }
	val tipModel = remember(content) { content.filterIsInstance<TipModel>().firstOrNull() }
	var showAddDialog by remember { mutableStateOf(false) }

	NavConfigScreen(
		items = navItems,
		canAdd = addModel?.canAdd == true,
		hasAddEntry = addModel != null,
		tooManyTip = tipModel,
		onReorder = viewModel::reorder,
		onRemove = viewModel::removeItem,
		onOpenAddDialog = { showAddDialog = true },
	)

	if (showAddDialog) {
		val available = remember(content) { viewModel.availableItems }
		AddNavSectionDialog(
			items = available,
			onSelect = { item ->
				showAddDialog = false
				viewModel.addItem(item)
			},
			onDismiss = { showAddDialog = false },
		)
	}
}

@Composable
private fun NavConfigScreen(
	items: List<NavItemConfigModel>,
	canAdd: Boolean,
	hasAddEntry: Boolean,
	tooManyTip: TipModel?,
	onReorder: (from: Int, to: Int) -> Unit,
	onRemove: (NavItem) -> Unit,
	onOpenAddDialog: () -> Unit,
) {
	val haptic = rememberHapticEffect()
	val gap = with(LocalDensity.current) { ROW_GAP.toPx() }
	var rowPitch by remember { mutableFloatStateOf(0f) }
	var dragIndex by remember { mutableIntStateOf(-1) }
	var dragOffset by remember { mutableFloatStateOf(0f) }

	val onDrag: (Float) -> Unit = { dy ->
		dragOffset += dy
		if (rowPitch > 0f && dragIndex >= 0 && items.isNotEmpty()) {
			val target = (dragIndex + (dragOffset / rowPitch).roundToInt()).coerceIn(0, items.lastIndex)
			if (target != dragIndex) {
				onReorder(dragIndex, target)
				dragOffset -= (target - dragIndex) * rowPitch
				dragIndex = target
				haptic(HapticEffect.LIGHT_TICK)
			}
		}
	}

	SettingsScaffold {
		item {
			Column {
				items.forEachIndexed { index, model ->
					key(model.item) {
						val isDragging = index == dragIndex
						val slide = rememberReorderSlide(index, rowPitch, isDragging)
						NavConfigRow(
							model = model,
							canRemove = items.size > 1,
							shape = groupItemShape(index, items.size),
							modifier = Modifier
								.zIndex(if (isDragging) 1f else 0f)
								.graphicsLayer {
									translationY = if (isDragging) dragOffset else slide.floatValue
									shadowElevation = if (isDragging) DRAG_ELEVATION.toPx() else 0f
								}
								.onSizeChanged { rowPitch = it.height + gap },
							onRemove = { onRemove(model.item) },
							onDragStart = {
								dragIndex = index
								dragOffset = 0f
								haptic(HapticEffect.GESTURE_START)
							},
							onDrag = onDrag,
							onDragEnd = {
								dragIndex = -1
								dragOffset = 0f
								haptic(HapticEffect.GESTURE_END)
							},
						)
					}
					if (index < items.lastIndex) {
						Spacer(Modifier.height(ROW_GAP))
					}
				}
			}
		}
		if (hasAddEntry) {
			item { Spacer(Modifier.height(12.dp).fillMaxWidth()) }
			item {
				SettingsGroup {
					item { pos ->
						ActionSettingsItem(
							title = stringResource(R.string.add),
							icon = R.drawable.ic_add,
							shape = pos.shape,
							enabled = canAdd,
							onClick = onOpenAddDialog,
						)
					}
				}
			}
		}
		if (tooManyTip != null) {
			item { Spacer(Modifier.height(8.dp).fillMaxWidth()) }
			item {
				PlainInfoSettingsItem(
					text = "${stringResource(tooManyTip.title)} — ${stringResource(tooManyTip.text)}",
					icon = tooManyTip.icon,
				)
			}
		}
		item { Spacer(Modifier.height(24.dp).fillMaxWidth()) }
	}
}

@Composable
private fun NavConfigRow(
	model: NavItemConfigModel,
	canRemove: Boolean,
	shape: Shape,
	modifier: Modifier = Modifier,
	onRemove: () -> Unit,
	onDragStart: () -> Unit,
	onDrag: (Float) -> Unit,
	onDragEnd: () -> Unit,
) {
	val cs = MaterialTheme.colorScheme
	val sheetStyle = LocalSettingsSheetStyle.current
	Surface(
		modifier = modifier.fillMaxWidth(),
		shape = if (sheetStyle) RoundedCornerShape(18.dp) else shape,
		color = LocalSettingsItemColor.current ?: cs.surfaceContainer,
		contentColor = cs.onSurface,
	) {
		Row(
			modifier = Modifier
				.heightIn(min = 60.dp)
				.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			DragHandle(
				onDragStart = onDragStart,
				onDrag = onDrag,
				onDragEnd = onDragEnd,
			)
			Spacer(Modifier.width(8.dp))
			Image(
				painter = rememberAnyDrawablePainter(model.item.icon),
				contentDescription = null,
				modifier = Modifier.size(22.dp),
				colorFilter = ColorFilter.tint(cs.onSurfaceVariant),
			)
			Spacer(Modifier.width(14.dp))
			Column(modifier = Modifier.weight(1f)) {
				Text(
					text = stringResource(model.item.title),
					style = if (sheetStyle) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.titleMedium,
					color = cs.onSurface,
				)
				if (model.disabledHintResId != 0) {
					Text(
						text = stringResource(model.disabledHintResId),
						style = MaterialTheme.typography.bodySmall,
						color = cs.error,
					)
				}
			}
			if (canRemove) {
				IconButton(onClick = onRemove) {
					Icon(
						painter = painterResource(R.drawable.ic_close),
						contentDescription = stringResource(R.string.remove),
						tint = cs.onSurfaceVariant,
						modifier = Modifier.size(18.dp),
					)
				}
			}
		}
	}
}

@Composable
private fun AddNavSectionDialog(
	items: List<NavItem>,
	onSelect: (NavItem) -> Unit,
	onDismiss: () -> Unit,
) {
	Dialog(
		onDismissRequest = onDismiss,
		properties = DialogProperties(usePlatformDefaultWidth = false),
	) {
		ExpressiveDialogCard(
			icon = painterResource(R.drawable.ic_add),
			title = stringResource(R.string.add),
			cornerAction = DialogCornerAction(
				icon = painterResource(R.drawable.ic_close),
				label = stringResource(android.R.string.cancel),
				onClick = onDismiss,
			),
		) {
			items.forEachIndexed { index, item ->
				ExpressiveOptionGroupItem(
					index = index,
					count = items.size,
					onClick = { onSelect(item) },
				) {
					Icon(
						painter = rememberAnyDrawablePainter(item.icon),
						contentDescription = null,
						tint = MaterialTheme.colorScheme.onSurfaceVariant,
					)
					Spacer(Modifier.width(16.dp))
					Text(
						text = stringResource(item.title),
						style = MaterialTheme.typography.bodyLarge,
						modifier = Modifier.weight(1f),
					)
				}
			}
		}
	}
}

private val ROW_GAP = 4.dp
private val DRAG_ELEVATION = 6.dp

package com.izedra.listacompra.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.izedra.listacompra.R
import com.izedra.listacompra.data.ShoppingItem
import com.izedra.listacompra.data.ShoppingList
import com.izedra.listacompra.ui.theme.ListacompraTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShoppingListScreen(
    viewModel: ShoppingListViewModel,
    listsViewModel: ListsViewModel,
    syncViewModel: SyncViewModel,
    updateViewModel: UpdateViewModel,
) {
    val listsState by listsViewModel.uiState.collectAsStateWithLifecycle()
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    val updateMessage by updateViewModel.message.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Respuesta a «Buscar actualizaciones» cuando no hay nada que instalar.
    updateMessage?.let { message ->
        val text = when (message) {
            UpdateMessage.UpToDate -> stringResource(R.string.up_to_date)
            is UpdateMessage.Failed -> stringResource(R.string.update_check_failed, message.detail)
        }
        LaunchedEffect(message) {
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            updateViewModel.clearMessage()
        }
    }

    val current = listsState.selected
    if (listsState.isLoading || current == null) {
        Box(Modifier.fillMaxSize()) { LoadingIndicator(Modifier.align(Alignment.Center)) }
    } else {
        ListsScreen(
            listsState, current, viewModel, listsViewModel, syncViewModel,
            appVersion = updateViewModel.currentVersion,
            onCheckUpdates = { updateViewModel.check(manual = true) },
        )
    }

    updateState?.let { update ->
        UpdateDialog(
            state = update,
            onUpdate = {
                // Sin permiso, se abre el ajuste; al volver, se pulsa otra vez «Actualizar».
                if (updateViewModel.canInstall()) {
                    updateViewModel.install()
                } else {
                    context.startActivity(updateViewModel.permissionIntent())
                }
            },
            onDismiss = updateViewModel::dismiss,
        )
    }
}

/** Diálogo abierto: null = ninguno; item null = añadir; item no null = editar. */
private data class DialogTarget(val item: ShoppingItem?)

/** Diálogos de gestión de listas. */
private sealed interface ListDialog {
    data object Add : ListDialog
    data class Rename(val list: ShoppingList) : ListDialog
    data class Remove(val list: ShoppingList) : ListDialog
}

/**
 * Pestañas arriba, una por lista y «+» al final, y debajo la lista abierta. Se cambia
 * de lista tocando su pestaña o deslizando. La barra flotante actúa sobre la lista abierta.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ListsScreen(
    listsState: ListsUiState,
    current: ShoppingList,
    viewModel: ShoppingListViewModel,
    listsViewModel: ListsViewModel,
    syncViewModel: SyncViewModel,
    appVersion: String,
    onCheckUpdates: () -> Unit,
) {
    val syncState by syncViewModel.state.collectAsStateWithLifecycle()
    val syncBusy by syncViewModel.busy.collectAsStateWithLifecycle()
    val syncError by syncViewModel.actionError.collectAsStateWithLifecycle()
    val tabs = listsState.tabs

    var itemDialog by remember { mutableStateOf<DialogTarget?>(null) }
    var listDialog by remember { mutableStateOf<ListDialog?>(null) }
    var showShare by rememberSaveable { mutableStateOf(false) }
    var createError by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deletedMessage = stringResource(R.string.item_deleted)
    val undoLabel = stringResource(R.string.undo)

    val pagerState = rememberPagerState(initialPage = listsState.selectedIndex) { tabs.size }
    val currentTabs by rememberUpdatedState(tabs)
    // Al terminar de deslizar, la página visible pasa a ser la lista abierta.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            currentTabs.getOrNull(page)?.let { listsViewModel.select(it.list) }
        }
    }
    // Y al abrir una lista desde fuera (nueva, unida o tras borrar otra), se va a su página.
    LaunchedEffect(listsState.selectedIndex, tabs.size) {
        if (pagerState.currentPage != listsState.selectedIndex) {
            pagerState.animateScrollToPage(listsState.selectedIndex)
        }
    }

    val onDelete: (ShoppingItem) -> Unit = { item ->
        viewModel.deleteItem(item)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = deletedMessage,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.restoreItem(item)
        }
    }
    val shareAvailable = syncState.available

    Scaffold(
        topBar = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().statusBarsPadding(),
            ) {
                PrimaryScrollableTabRow(
                    selectedTabIndex = pagerState.currentPage.coerceIn(0, (tabs.size - 1).coerceAtLeast(0)),
                    edgePadding = 8.dp,
                    divider = {},
                    modifier = Modifier.weight(1f),
                ) {
                    tabs.forEachIndexed { index, tab ->
                        ListTabItem(
                            tab = tab,
                            selected = index == pagerState.currentPage,
                            canRemove = !tab.list.owned || listsState.ownedCount > 1,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                            onRename = { listDialog = ListDialog.Rename(tab.list) },
                            onRemove = { listDialog = ListDialog.Remove(tab.list) },
                        )
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { createError = null; listDialog = ListDialog.Add }
                            .padding(horizontal = 16.dp),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_list))
                    }
                }
                SyncIconButton(syncState, current) { showShare = true }
                MoreMenu(appVersion, onCheckUpdates)
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = { itemDialog = DialogTarget(null) }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_item))
            }
        },
    ) { padding ->
        // Deslizar hacia abajo sincroniza, solo en las listas compartidas.
        PullToRefreshBox(
            isRefreshing = syncState.syncing,
            onRefresh = syncViewModel::syncNow,
            enabled = shareAvailable && current.isShared,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            HorizontalPager(
                state = pagerState,
                key = { page -> tabs.getOrNull(page)?.list?.id ?: page },
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val listId = tabs.getOrNull(page)?.list?.id ?: return@HorizontalPager
                val state by remember(listId) { viewModel.uiState(listId) }.collectAsStateWithLifecycle()
                ShoppingListContent(
                    state = state,
                    onToggle = viewModel::togglePurchased,
                    onEdit = { itemDialog = DialogTarget(it) },
                    onDelete = onDelete,
                    onClearPurchased = { viewModel.clearPurchased(listId) },
                )
            }
        }
    }

    itemDialog?.let { target ->
        val editing = target.item
        ItemDialog(
            title = stringResource(if (editing == null) R.string.add_item else R.string.edit_item),
            initialName = editing?.name.orEmpty(),
            initialQuantity = editing?.quantity ?: 1,
            onDismiss = { itemDialog = null },
            onConfirm = { name, quantity ->
                val ok = if (editing == null) viewModel.addItem(current.id, name, quantity)
                else viewModel.editItem(editing, name, quantity)
                if (ok) itemDialog = null
            },
        )
    }

    if (showShare) {
        val close = {
            showShare = false
            syncViewModel.clearActionError()
        }
        ShareDialog(
            list = current,
            state = syncState,
            busy = syncBusy,
            actionError = syncError,
            onShare = { syncViewModel.shareList(current.id) },
            onStopSharing = { syncViewModel.stopSharing(current.id) },
            onSyncNow = syncViewModel::syncNow,
            onLeave = {
                close()
                listDialog = ListDialog.Remove(current)
            },
            onDismiss = close,
        )
    }

    when (val dialog = listDialog) {
        null -> Unit
        ListDialog.Add -> {
            val close = {
                listDialog = null
                syncViewModel.clearActionError()
            }
            AddListDialog(
                canCreate = listsState.canCreate,
                canJoin = syncState.available,
                busy = syncBusy,
                createError = createError,
                joinError = syncError,
                onCreate = { name ->
                    listsViewModel.create(name) { error ->
                        createError = error
                        if (error == null) listDialog = null
                    }
                },
                onJoin = { code -> syncViewModel.joinSharedList(code, onJoined = close) },
                onDismiss = close,
            )
        }
        is ListDialog.Rename -> RenameListDialog(
            initialName = dialog.list.name,
            onConfirm = { name ->
                listsViewModel.rename(dialog.list, name)
                listDialog = null
            },
            onDismiss = { listDialog = null },
        )
        is ListDialog.Remove -> RemoveListDialog(
            name = dialog.list.name,
            owned = dialog.list.owned,
            onConfirm = {
                listsViewModel.remove(dialog.list)
                listDialog = null
            },
            onDismiss = { listDialog = null },
        )
    }
}

/** Menú ⋮ de la barra superior: versión instalada y búsqueda de actualizaciones. */
@Composable
private fun MoreMenu(appVersion: String, onCheckUpdates: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.more_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.check_updates)) },
                leadingIcon = { Icon(Icons.Filled.SystemUpdate, contentDescription = null) },
                onClick = { open = false; onCheckUpdates() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.app_version, appVersion)) },
                enabled = false,
                onClick = {},
            )
        }
    }
}

/**
 * Pestaña de una lista: nombre, artículos por comprar y, si es ajena, un icono.
 * Al mantenerla pulsada, un menú para renombrarla y borrarla (o salir, si es ajena).
 */
@Composable
private fun ListTabItem(
    tab: ListTab,
    selected: Boolean,
    canRemove: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onRemove: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(48.dp)
            .combinedClickable(onClick = onClick, onLongClick = { menu = true })
            .padding(horizontal = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!tab.list.owned) {
                Icon(
                    Icons.Filled.Group,
                    contentDescription = stringResource(R.string.joined_list),
                    tint = color,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = if (tab.pending > 0) stringResource(R.string.tab_label, tab.list.name, tab.pending)
                else tab.list.name,
                style = MaterialTheme.typography.titleSmall,
                color = color,
                maxLines = 1,
            )
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.rename_list)) },
                onClick = { menu = false; onRename() },
            )
            DropdownMenuItem(
                text = {
                    Text(stringResource(if (tab.list.owned) R.string.delete_list else R.string.exit_list))
                },
                enabled = canRemove,
                onClick = { menu = false; onRemove() },
            )
        }
    }
}

/** Contenido de una lista: por comprar y comprados. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShoppingListContent(
    state: ShoppingListUiState,
    onToggle: (ShoppingItem) -> Unit,
    onEdit: (ShoppingItem) -> Unit,
    onDelete: (ShoppingItem) -> Unit,
    onClearPurchased: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        when {
            state.isLoading -> LoadingIndicator(Modifier.align(Alignment.Center))
            // En una lista desplazable, para que también se pueda deslizar y sincronizar.
            state.isEmpty -> LazyColumn(Modifier.fillMaxSize()) {
                item {
                    Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.empty_list),
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(32.dp),
                        )
                    }
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                if (state.pending.isNotEmpty()) {
                    item(key = "header_pending", contentType = "header") {
                        SectionHeader(stringResource(R.string.pending_header, state.pending.size))
                    }
                    itemsIndexed(
                        state.pending,
                        key = { _, it -> it.id },
                        contentType = { _, _ -> "item" },
                    ) { index, item ->
                        ShoppingItemRow(
                            item, index, state.pending.size, onToggle,
                            { onEdit(item) }, onDelete, Modifier.animateItem(),
                        )
                    }
                }
                if (state.purchased.isNotEmpty()) {
                    item(key = "header_purchased", contentType = "header") {
                        SectionHeader(stringResource(R.string.purchased_header, state.purchased.size)) {
                            TextButton(onClick = onClearPurchased) {
                                Icon(Icons.Filled.ClearAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.clear_purchased))
                            }
                        }
                    }
                    itemsIndexed(
                        state.purchased,
                        key = { _, it -> it.id },
                        contentType = { _, _ -> "item" },
                    ) { index, item ->
                        ShoppingItemRow(
                            item, index, state.purchased.size, onToggle,
                            { onEdit(item) }, onDelete, Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String, action: @Composable () -> Unit = {}) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp).heightIn(min = 48.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        action()
    }
}

@Composable
private fun ShoppingItemRow(
    item: ShoppingItem,
    index: Int,
    count: Int,
    onToggle: (ShoppingItem) -> Unit,
    onClick: () -> Unit,
    onDelete: (ShoppingItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        modifier = modifier,
        leadingContent = {
            Checkbox(checked = item.purchased, onCheckedChange = { onToggle(item) })
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (item.quantity > 1) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.quantity_format, item.quantity),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                IconButton(onClick = { onDelete(item) }) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                }
            }
        },
    ) {
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (item.purchased) TextDecoration.LineThrough else null,
            color = if (item.purchased) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

// Esquinas del grupo de botones unidos: redondas por fuera y estrechas por dentro.
private val LeadingShape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 8.dp, bottomEnd = 8.dp)
private val TrailingShape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 28.dp, bottomEnd = 28.dp)

@Composable
private fun ItemDialog(
    title: String,
    initialName: String,
    initialQuantity: Int,
    onDismiss: () -> Unit,
    onConfirm: (String, Int) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var quantityText by rememberSaveable { mutableStateOf(initialQuantity.toString()) }
    val quantity = quantityText.toIntOrNull()?.takeIf { it > 0 }
    val canSave = name.isNotBlank() && quantity != null
    val focusRequester = remember { FocusRequester() }
    val submit = { if (canSave) onConfirm(name, quantity!!) }

    // El diálogo tiene su propia ventana: hay que esperar a que tenga el foco
    // antes de pedirlo para el campo, o la petición se pierde.
    val windowInfo = LocalWindowInfo.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(windowInfo) {
        snapshotFlow { windowInfo.isWindowFocused }.first { it }
        focusRequester.requestFocus()
        keyboard?.show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.ShoppingCart, contentDescription = null) },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.item_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
                OutlinedTextField(
                    value = quantityText,
                    onValueChange = { new -> quantityText = new.filter(Char::isDigit).take(4) },
                    label = { Text(stringResource(R.string.item_quantity)) },
                    singleLine = true,
                    isError = quantity == null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        // Cancelar y Guardar como grupo de botones unidos.
        confirmButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FilledTonalButton(
                    onClick = onDismiss,
                    shape = LeadingShape,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.cancel)) }
                Button(
                    onClick = submit,
                    enabled = canSave,
                    shape = TrailingShape,
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.save)) }
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun ShoppingListPreview() {
    ListacompraTheme(dynamicColor = false) {
        ShoppingListContent(
            state = ShoppingListUiState(
                pending = listOf(
                    ShoppingItem(id = "1", name = "Leche", quantity = 2),
                    ShoppingItem(id = "2", name = "Pan"),
                ),
                purchased = listOf(ShoppingItem(id = "3", name = "Huevos", quantity = 12, purchased = true)),
                isLoading = false,
            ),
            onToggle = {},
            onEdit = {},
            onDelete = {},
            onClearPurchased = {},
        )
    }
}

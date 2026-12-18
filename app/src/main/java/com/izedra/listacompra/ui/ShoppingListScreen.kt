package com.izedra.listacompra.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import com.izedra.listacompra.ui.theme.ListacompraTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun ShoppingListScreen(
    viewModel: ShoppingListViewModel,
    syncViewModel: SyncViewModel,
    updateViewModel: UpdateViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val syncState by syncViewModel.state.collectAsStateWithLifecycle()
    val syncBusy by syncViewModel.busy.collectAsStateWithLifecycle()
    val syncError by syncViewModel.actionError.collectAsStateWithLifecycle()
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showShare by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deletedMessage = stringResource(R.string.item_deleted)
    val undoLabel = stringResource(R.string.undo)

    ShoppingListContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onAdd = viewModel::addItem,
        onEdit = viewModel::editItem,
        onToggle = viewModel::togglePurchased,
        onDelete = { item ->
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
        },
        onClearPurchased = viewModel::clearPurchased,
        syncStatus = { SyncIconButton(syncState) { showShare = true } },
        shareAction = if (syncState.available) {
            {
                ShareIconButton { showShare = true }
                if (syncState.code != null) SyncNowButton(syncState.syncing, syncViewModel::syncNow)
            }
        } else {
            null
        },
    )

    if (showShare) {
        ShareDialog(
            state = syncState,
            busy = syncBusy,
            actionError = syncError,
            onCreate = syncViewModel::createSharedList,
            onJoin = syncViewModel::joinSharedList,
            onLeave = syncViewModel::leaveSharedList,
            onDismiss = {
                showShare = false
                syncViewModel.clearActionError()
            },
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShoppingListContent(
    state: ShoppingListUiState,
    snackbarHostState: SnackbarHostState,
    onAdd: (String, Int) -> Boolean,
    onEdit: (ShoppingItem, String, Int) -> Boolean,
    onToggle: (ShoppingItem) -> Unit,
    onDelete: (ShoppingItem) -> Unit,
    onClearPurchased: () -> Unit,
    syncStatus: @Composable () -> Unit = {},
    shareAction: (@Composable () -> Unit)? = null,
) {
    var dialog by remember { mutableStateOf<DialogTarget?>(null) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val hasPurchased = state.purchased.isNotEmpty()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                subtitle = if (!state.isLoading && state.pending.isNotEmpty()) {
                    { Text(stringResource(R.string.pending_count, state.pending.size)) }
                } else {
                    null
                },
                actions = { syncStatus() },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.isLoading -> LoadingIndicator(Modifier.align(Alignment.Center))
                state.isEmpty -> Text(
                    stringResource(R.string.empty_list),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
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
                                { dialog = DialogTarget(item) }, onDelete, Modifier.animateItem(),
                            )
                        }
                    }
                    if (hasPurchased) {
                        item(key = "header_purchased", contentType = "header") {
                            SectionHeader(stringResource(R.string.purchased_header, state.purchased.size))
                        }
                        itemsIndexed(
                            state.purchased,
                            key = { _, it -> it.id },
                            contentType = { _, _ -> "item" },
                        ) { index, item ->
                            ShoppingItemRow(
                                item, index, state.purchased.size, onToggle,
                                { dialog = DialogTarget(item) }, onDelete, Modifier.animateItem(),
                            )
                        }
                    }
                }
            }

            HorizontalFloatingToolbar(
                expanded = shareAction != null || hasPurchased,
                floatingActionButton = {
                    FloatingToolbarDefaults.StandardFloatingActionButton(
                        onClick = { dialog = DialogTarget(null) },
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_item))
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp)
                    .offset(y = -FloatingToolbarDefaults.ScreenOffset),
            ) {
                shareAction?.invoke()
                if (hasPurchased) {
                    Button(onClick = onClearPurchased) {
                        Icon(Icons.Filled.ClearAll, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.clear_purchased))
                    }
                }
            }
        }
    }

    dialog?.let { target ->
        val editing = target.item
        ItemDialog(
            title = stringResource(if (editing == null) R.string.add_item else R.string.edit_item),
            initialName = editing?.name.orEmpty(),
            initialQuantity = editing?.quantity ?: 1,
            onDismiss = { dialog = null },
            onConfirm = { name, quantity ->
                val ok = if (editing == null) onAdd(name, quantity) else onEdit(editing, name, quantity)
                if (ok) dialog = null
            },
        )
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
    )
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
            snackbarHostState = remember { SnackbarHostState() },
            onAdd = { _, _ -> true },
            onEdit = { _, _, _ -> true },
            onToggle = {},
            onDelete = {},
            onClearPurchased = {},
        )
    }
}

package com.izedra.listacompra.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
fun ShoppingListScreen(viewModel: ShoppingListViewModel, syncViewModel: SyncViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val syncState by syncViewModel.state.collectAsStateWithLifecycle()
    val syncBusy by syncViewModel.busy.collectAsStateWithLifecycle()
    val syncError by syncViewModel.actionError.collectAsStateWithLifecycle()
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
        extraActions = { SyncIconButton(syncState) { showShare = true } },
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
}

/** Diálogo abierto: null = ninguno; item null = añadir; item no null = editar. */
private data class DialogTarget(val item: ShoppingItem?)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingListContent(
    state: ShoppingListUiState,
    snackbarHostState: SnackbarHostState,
    onAdd: (String, Int) -> Boolean,
    onEdit: (ShoppingItem, String, Int) -> Boolean,
    onToggle: (ShoppingItem) -> Unit,
    onDelete: (ShoppingItem) -> Unit,
    onClearPurchased: () -> Unit,
    extraActions: @Composable () -> Unit = {},
) {
    var dialog by remember { mutableStateOf<DialogTarget?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    extraActions()
                    if (state.purchased.isNotEmpty()) {
                        IconButton(onClick = onClearPurchased) {
                            Icon(
                                Icons.Filled.DeleteSweep,
                                contentDescription = stringResource(R.string.clear_purchased),
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { dialog = DialogTarget(null) }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_item))
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                CircularProgressIndicator()
            }
            state.isEmpty -> Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), Alignment.Center) {
                Text(
                    stringResource(R.string.empty_list),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = 88.dp),
            ) {
                if (state.pending.isNotEmpty()) {
                    item(key = "header_pending") {
                        SectionHeader(stringResource(R.string.pending_header, state.pending.size))
                    }
                    items(state.pending, key = { it.id }) { item ->
                        ShoppingItemRow(item, onToggle, { dialog = DialogTarget(item) }, onDelete)
                    }
                }
                if (state.purchased.isNotEmpty()) {
                    item(key = "header_purchased") {
                        SectionHeader(stringResource(R.string.purchased_header, state.purchased.size))
                    }
                    items(state.purchased, key = { it.id }) { item ->
                        ShoppingItemRow(item, onToggle, { dialog = DialogTarget(item) }, onDelete)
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
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun ShoppingItemRow(
    item: ShoppingItem,
    onToggle: (ShoppingItem) -> Unit,
    onClick: () -> Unit,
    onDelete: (ShoppingItem) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = item.purchased, onCheckedChange = { onToggle(item) })
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = if (item.purchased) TextDecoration.LineThrough else null,
                color = if (item.purchased) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.weight(1f),
            )
            if (item.quantity > 1) {
                Text(
                    text = stringResource(R.string.quantity_format, item.quantity),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = { onDelete(item) }) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
            }
        }
        HorizontalDivider()
    }
}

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
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = submit, enabled = canSave) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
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

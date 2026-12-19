package com.izedra.listacompra.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.izedra.listacompra.R
import com.izedra.listacompra.data.ListStore

/** Diálogo de la pestaña «+»: crear una lista propia o unirse a una ajena con su código. */
@Composable
fun AddListDialog(
    canCreate: Boolean,
    canJoin: Boolean,
    busy: Boolean,
    createError: String?,
    joinError: String?,
    onCreate: (String) -> Unit,
    onJoin: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_list)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(ListStore.MAX_NAME_LENGTH) },
                    label = { Text(stringResource(R.string.list_name)) },
                    enabled = canCreate,
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { onCreate(name) },
                    enabled = canCreate && name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.create_list)) }
                val createMessage = if (canCreate) createError
                else stringResource(R.string.list_limit, ListStore.MAX_OWN_LISTS)
                createMessage?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                if (canJoin) {
                    HorizontalDivider()
                    Text(stringResource(R.string.join_intro))
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.take(16) },
                        label = { Text(stringResource(R.string.list_code)) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FilledTonalButton(
                        onClick = { onJoin(code) },
                        enabled = !busy && code.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.join_list)) }
                    if (busy) LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                    joinError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
fun RenameListDialog(initialName: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_list)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(ListStore.MAX_NAME_LENGTH) },
                label = { Text(stringResource(R.string.list_name)) },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Confirma borrar una lista propia o salir de una ajena. */
@Composable
fun RemoveListDialog(name: String, owned: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (owned) R.string.delete_list_title else R.string.exit_list_title, name)) },
        text = { Text(stringResource(if (owned) R.string.delete_list_message else R.string.exit_list_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(if (owned) R.string.delete else R.string.exit_list))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

package com.izedra.listacompra.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.izedra.listacompra.R
import com.izedra.listacompra.sync.SyncState

/** Icono de la barra superior: indica si la lista está compartida y si sincroniza bien. */
@Composable
fun SyncIconButton(state: SyncState, onClick: () -> Unit) {
    if (!state.available) return
    val icon = when {
        state.code == null -> Icons.Filled.Share
        state.error != null -> Icons.Filled.CloudOff
        state.lastSyncAt == null -> Icons.Filled.Sync
        else -> Icons.Filled.CloudDone
    }
    IconButton(onClick = onClick) {
        Icon(icon, contentDescription = stringResource(R.string.share_list))
    }
}

/** Botón de la barra flotante que abre el diálogo de compartir. */
@Composable
fun ShareIconButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.share_list))
    }
}

/** Botón de la barra flotante que sincroniza la lista compartida a petición del usuario. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SyncNowButton(syncing: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = !syncing) {
        if (syncing) {
            LoadingIndicator(Modifier.size(24.dp))
        } else {
            Icon(Icons.Filled.Sync, contentDescription = stringResource(R.string.sync_now))
        }
    }
}

@Composable
fun ShareDialog(
    state: SyncState,
    busy: Boolean,
    actionError: String?,
    onCreate: () -> Unit,
    onJoin: (String) -> Unit,
    onLeave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var code by rememberSaveable { mutableStateOf("") }
    val shared = state.code

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.share_list)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (shared != null) {
                    Text(stringResource(R.string.share_code_label))
                    Text(
                        formatCode(shared),
                        style = MaterialTheme.typography.headlineSmall,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        state.error?.let { stringResource(R.string.sync_error, it) }
                            ?: stringResource(if (state.lastSyncAt != null) R.string.sync_ok else R.string.sync_pending),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.error != null) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val shareText = stringResource(R.string.share_message, formatCode(shared))
                    Button(
                        onClick = {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, shareText)
                            context.startActivity(Intent.createChooser(send, null))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.send_code)) }
                    OutlinedButton(onClick = onLeave, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.leave_list))
                    }
                } else {
                    Text(stringResource(R.string.share_intro))
                    Button(onClick = onCreate, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.create_shared_list))
                    }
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
                    actionError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

/** "ABCDEFGHJK" → "ABCDE-FGHJK", más fácil de leer y dictar. */
private fun formatCode(code: String) = code.chunked(5).joinToString("-")

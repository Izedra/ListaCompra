package com.izedra.listacompra.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.izedra.listacompra.R
import com.izedra.listacompra.data.ShoppingList
import com.izedra.listacompra.sync.SyncState

/** Icono de la barra superior: indica si la lista abierta está compartida y si sincroniza bien. */
@Composable
fun SyncIconButton(state: SyncState, list: ShoppingList?, onClick: () -> Unit) {
    if (!state.available || list == null) return
    val icon = when {
        list.code == null -> Icons.Filled.Share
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

/**
 * Compartir la lista abierta. Una lista propia sin compartir ofrece compartirla; una
 * compartida muestra su código. Desde una lista ajena se puede salir de ella.
 */
@Composable
fun ShareDialog(
    list: ShoppingList,
    state: SyncState,
    busy: Boolean,
    actionError: String?,
    onShare: () -> Unit,
    onStopSharing: () -> Unit,
    onLeave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val shared = list.code

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(list.name) },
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
                    if (list.owned) {
                        OutlinedButton(onClick = onStopSharing, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.leave_list))
                        }
                    } else {
                        OutlinedButton(onClick = onLeave, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.exit_list))
                        }
                    }
                } else {
                    Text(stringResource(R.string.share_intro))
                    Button(onClick = onShare, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.create_shared_list))
                    }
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

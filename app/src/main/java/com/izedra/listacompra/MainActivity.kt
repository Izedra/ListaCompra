package com.izedra.listacompra

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.izedra.listacompra.ui.ShoppingListScreen
import com.izedra.listacompra.ui.ShoppingListViewModel
import com.izedra.listacompra.ui.SyncViewModel
import com.izedra.listacompra.ui.theme.ListacompraTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val app get() = application as ListacompraApp

    private val viewModel: ShoppingListViewModel by viewModels {
        ShoppingListViewModel.factory(app.repository)
    }
    private val syncViewModel: SyncViewModel by viewModels {
        SyncViewModel.factory(app.syncManager)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Sincroniza solo mientras la app está visible.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { app.syncManager.runWhileVisible() }
        }
        setContent {
            ListacompraTheme {
                ShoppingListScreen(viewModel, syncViewModel)
            }
        }
    }
}

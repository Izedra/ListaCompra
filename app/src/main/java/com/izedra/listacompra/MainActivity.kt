package com.izedra.listacompra

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.izedra.listacompra.ui.ListsViewModel
import com.izedra.listacompra.ui.ShoppingListScreen
import com.izedra.listacompra.ui.ShoppingListViewModel
import com.izedra.listacompra.ui.SyncViewModel
import com.izedra.listacompra.ui.UpdateViewModel
import com.izedra.listacompra.update.UpdateInstaller
import com.izedra.listacompra.ui.theme.ListacompraTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val app get() = application as ListacompraApp

    private val viewModel: ShoppingListViewModel by viewModels {
        ShoppingListViewModel.factory(app.repository)
    }
    private val listsViewModel: ListsViewModel by viewModels {
        ListsViewModel.factory(app.listStore)
    }
    private val syncViewModel: SyncViewModel by viewModels {
        SyncViewModel.factory(app.syncManager)
    }
    private val updateViewModel: UpdateViewModel by viewModels {
        UpdateViewModel.factory(UpdateInstaller(applicationContext), BuildConfig.VERSION_NAME)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Cada vez que la app pasa a primer plano: busca actualización y sincroniza.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                updateViewModel.check()
                app.syncManager.syncNow()
            }
        }
        setContent {
            ListacompraTheme {
                ShoppingListScreen(viewModel, listsViewModel, syncViewModel, updateViewModel)
            }
        }
    }
}

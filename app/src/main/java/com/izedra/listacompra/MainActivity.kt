package com.izedra.listacompra

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.izedra.listacompra.ui.ShoppingListScreen
import com.izedra.listacompra.ui.ShoppingListViewModel
import com.izedra.listacompra.ui.theme.ListacompraTheme

class MainActivity : ComponentActivity() {
    private val viewModel: ShoppingListViewModel by viewModels {
        ShoppingListViewModel.factory((application as ListacompraApp).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ListacompraTheme {
                ShoppingListScreen(viewModel)
            }
        }
    }
}

package br.com.arquivosacessiveis.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/** Raiz Compose da interface 4.1; telas existentes serão migradas para este host. */
@Composable
fun AndroidSpaceApp(darkTheme: Boolean = false) {
    AndroidSpaceTheme(darkTheme = darkTheme) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Android Space 4.1", modifier = Modifier.semantics { heading() })
            }
        }
    }
}

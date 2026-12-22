package com.ultragaming.control.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Destino atual. Também é usado por comandos, widget, barra flutuante e notificações. */
object Nav {
    var tab by mutableStateOf("central")
    var page by mutableStateOf<String?>(null)

    fun go(tab: String, page: String? = null) {
        this.tab = tab
        this.page = page
    }

    fun reset() = go("central")
}

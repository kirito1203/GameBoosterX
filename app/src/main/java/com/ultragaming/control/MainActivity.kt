package com.ultragaming.control

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ultragaming.control.core.Command
import com.ultragaming.control.data.Store
import com.ultragaming.control.device.Actions
import com.ultragaming.control.ui.App
import com.ultragaming.control.ui.Look
import com.ultragaming.control.ui.UltraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        Look.load(Store(this))
        if (savedInstanceState == null) handle(intent)
        setContent { UltraTheme { App() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    /** Atalhos do widget, da barra flutuante e das notificações. */
    private fun handle(intent: Intent?) {
        val name = intent?.getStringExtra(EXTRA_COMMAND) ?: return
        intent.removeExtra(EXTRA_COMMAND)
        Command.entries.firstOrNull { it.name == name }?.let { Actions.run(this, it) }
    }

    companion object {
        const val EXTRA_COMMAND = "command"
    }
}

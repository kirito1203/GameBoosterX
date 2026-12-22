package com.ultragaming.control

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ultragaming.control.data.Store
import com.ultragaming.control.service.MonitorService
import com.ultragaming.control.ui.App
import com.ultragaming.control.ui.Look
import com.ultragaming.control.ui.UltraTheme
import com.ultragaming.control.widget.BoosterWidget

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        Look.load(Store(this))
        setContent { UltraTheme { App() } }
    }

    override fun onResume() {
        super.onResume()
        val store = Store(this)
        if ((store.overlayOn || store.autoGame) && !MonitorService.running) MonitorService.start(this)
        BoosterWidget.updateAll(this)
    }
}

package com.ultragaming.control.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import com.ultragaming.control.CommandActivity
import com.ultragaming.control.core.Command
import com.ultragaming.control.core.Health
import com.ultragaming.control.core.Profile
import com.ultragaming.control.data.Store
import com.ultragaming.control.device.Device
import com.ultragaming.control.device.Tuner
import com.ultragaming.control.ui.Look
import kotlin.math.abs

/** Barra lateral sobre outros apps. Começa recolhida para não cobrir os controles do jogo. */
class OverlayBar(private val context: Context, private val onClose: () -> Unit) {
    private val wm = context.getSystemService(WindowManager::class.java)
    private val dp = context.resources.displayMetrics.density
    private val color = Store(context).let { Look.load(it); Look.palette.primary.toArgb() }

    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = 0
        y = (120 * dp).toInt()
    }

    private val panel = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
    }
    private val info = label("").apply { setTextColor(Color.WHITE) }
    private val turbo = button("Turbo") {
        if (Store(context).activeProfile == Profile.ULTRA) Tuner.restore(context) else Tuner.apply(context, Profile.ULTRA)
        refresh()
    }
    private val handle = label("⚡").apply {
        textSize = 20f
        gravity = Gravity.CENTER
        contentDescription = "Barra do Booster Ultra"
    }
    private val root = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            setColor(Color.argb(215, 20, 12, 36))
            setStroke((1.5f * dp).toInt(), color)
            cornerRadius = 18 * dp
        }
        addView(handle)
        addView(panel)
    }

    init {
        panel.addView(info)
        panel.addView(button("Memória") { open(Command.MEMORY) })
        panel.addView(button("Temperatura") { open(Command.TEMPERATURE) })
        panel.addView(button("Jogos") { open(Command.GAMES) })
        panel.addView(turbo)
        panel.addView(button("Recolher") { toggle() })
        panel.addView(button("Fechar") { onClose() })
        drag()
    }

    private fun label(text: String) = TextView(context).apply {
        this.text = text
        textSize = 13f
        setTextColor(color)
        setPadding((12 * dp).toInt(), (8 * dp).toInt(), (12 * dp).toInt(), (8 * dp).toInt())
    }

    private fun button(text: String, action: () -> Unit) = label(text).apply { setOnClickListener { action() } }

    private fun open(command: Command) {
        runCatching { context.startActivity(CommandActivity.intent(context, command)) }
        toggle()
    }

    private fun toggle() {
        panel.visibility = if (panel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        root.alpha = if (panel.visibility == View.VISIBLE) 1f else 0.6f
        refresh()
    }

    private fun drag() {
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        var startX = 0f
        var startY = 0f
        var originX = 0
        var originY = 0
        var moved = false
        handle.setOnTouchListener { view, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = e.rawX
                    startY = e.rawY
                    originX = params.x
                    originY = params.y
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - startX
                    val dy = e.rawY - startY
                    if (abs(dx) > slop || abs(dy) > slop) moved = true
                    if (moved) {
                        params.x = originX + dx.toInt()
                        params.y = originY + dy.toInt()
                        runCatching { wm.updateViewLayout(root, params) }
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) {
                    view.performClick()
                    toggle()
                }
            }
            true
        }
    }

    fun refresh() {
        if (panel.visibility != View.VISIBLE) return
        val s = Device.snapshot(context)
        info.text = "RAM livre %.1f GB\nBateria %s".format(
            s.freeRam.toDouble() / Health.GB,
            s.battery.temp?.let { "%.1f °C".format(it) } ?: "—",
        )
        turbo.text = if (Store(context).activeProfile == Profile.ULTRA) "Turbo: ligado" else "Turbo: desligado"
    }

    fun show() {
        root.alpha = 0.6f
        visible = runCatching { wm.addView(root, params) }.isSuccess
    }

    fun hide() {
        runCatching { wm.removeView(root) }
        visible = false
    }

    companion object {
        @Volatile
        var visible = false
            private set
    }
}

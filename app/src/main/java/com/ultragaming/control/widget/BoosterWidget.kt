package com.ultragaming.control.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.ultragaming.control.CommandActivity
import com.ultragaming.control.R
import com.ultragaming.control.core.Command
import com.ultragaming.control.core.Health
import com.ultragaming.control.data.Store
import com.ultragaming.control.device.Device

class BoosterWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    companion object {
        fun views(c: Context): RemoteViews {
            val s = Device.snapshot(c)
            val v = RemoteViews(c.packageName, R.layout.widget_booster)
            val temp = s.battery.temp?.let { " • %.1f °C".format(it) } ?: ""
            v.setTextViewText(R.id.widget_battery, "Bateria ${s.battery.percent ?: "?"}%$temp")
            v.setTextViewText(R.id.widget_ram, "RAM livre %.1f GB".format(s.freeRam.toDouble() / Health.GB))
            v.setTextViewText(R.id.widget_turbo, if (Store(c).activeProfile?.name == "ULTRA") "TURBO ✓" else "TURBO")
            fun command(code: Int, cmd: Command) = PendingIntent.getActivity(
                c, code, CommandActivity.intent(c, cmd), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            v.setOnClickPendingIntent(R.id.widget_turbo, command(20, Command.TURBO_ON))
            v.setOnClickPendingIntent(R.id.widget_games, command(21, Command.GAMES))
            val refresh = Intent(c, BoosterWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids(c))
            v.setOnClickPendingIntent(
                R.id.widget_info,
                PendingIntent.getBroadcast(c, 22, refresh, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )
            return v
        }

        private fun ids(c: Context) = AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c, BoosterWidget::class.java))

        fun updateAll(c: Context) {
            val ids = ids(c)
            if (ids.isNotEmpty()) AppWidgetManager.getInstance(c).updateAppWidget(ids, views(c))
        }

        fun requestPin(c: Context) {
            val manager = AppWidgetManager.getInstance(c)
            if (manager.isRequestPinAppWidgetSupported) {
                manager.requestPinAppWidget(ComponentName(c, BoosterWidget::class.java), null, null)
            }
        }
    }
}

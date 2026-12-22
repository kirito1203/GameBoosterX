package com.ultragaming.control.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import com.ultragaming.control.MainActivity
import com.ultragaming.control.R
import com.ultragaming.control.core.Health
import com.ultragaming.control.data.Store
import com.ultragaming.control.device.Device

/** Acompanha a temperatura da bateria enquanto você joga. Só roda quando você inicia. */
class MonitorService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var store: Store
    private var lastAlert = 0L
    private var lastBreak = 0L

    private val tick = object : Runnable {
        override fun run() {
            val snapshot = Device.snapshot(this@MonitorService)
            val temp = snapshot.battery.temp
            store.addRam(Health.usedPercent(snapshot.totalRam, snapshot.freeRam))
            val nm = getSystemService(NotificationManager::class.java)
            val now = SystemClock.elapsedRealtime()
            if (temp != null) {
                store.addTemp(temp)
                nm.notify(ID, status("Bateria: %.1f °C".format(temp)))
                if (store.alertsOn && temp >= store.tempLimit && (lastAlert == 0L || now - lastAlert > 5 * 60_000)) {
                    lastAlert = now
                    nm.notify(2, alert("Aparelho aquecendo", "Bateria em %.1f °C. Faça uma pausa.".format(temp)))
                    store.addLog("Aviso de aquecimento: %.1f °C".format(temp))
                }
            }
            if (store.alertsOn && store.breakMinutes > 0 && now - lastBreak >= store.breakMinutes * 60_000L) {
                lastBreak = now
                nm.notify(3, alert("Hora da pausa", "Já se passaram ${store.breakMinutes} minutos. Descanse um pouco."))
            }
            handler.postDelayed(this, 30_000)
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        lastBreak = SystemClock.elapsedRealtime()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("monitor", "Monitoramento", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel("alerts", "Avisos", NotificationManager.IMPORTANCE_HIGH))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = status("Monitorando temperatura")
        if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(ID, n)
        running = true
        handler.removeCallbacks(tick)
        handler.post(tick)
        return START_NOT_STICKY
    }

    private fun builder(channel: String, title: String, text: String) = Notification.Builder(this, channel)
        .setSmallIcon(R.drawable.ic_stat)
        .setContentTitle(title)
        .setContentText(text)
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))

    private fun status(text: String) = builder("monitor", "Booster Ultra", text).setOngoing(true).setOnlyAlertOnce(true).build()
    private fun alert(title: String, text: String) = builder("alerts", title, text).setAutoCancel(true).build()

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val ID = 1

        @Volatile
        var running = false
            private set

        fun start(c: Context) = runCatching { c.startForegroundService(Intent(c, MonitorService::class.java)) }.isSuccess
        /** Desliga o serviço quando nada mais precisa dele. */
        fun release(c: Context) {
            val store = Store(c)
            if (store.session == null) stop(c)
        }

        fun stop(c: Context) {
            running = false
            c.stopService(Intent(c, MonitorService::class.java))
        }
    }
}

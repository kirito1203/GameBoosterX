package com.ultragaming.control.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import com.ultragaming.control.MainActivity
import com.ultragaming.control.R
import com.ultragaming.control.core.Game
import com.ultragaming.control.core.GameEvent
import com.ultragaming.control.core.GameWatcher
import com.ultragaming.control.core.Health
import com.ultragaming.control.device.Apps
import com.ultragaming.control.device.Tuner
import com.ultragaming.control.overlay.OverlayBar
import com.ultragaming.control.widget.BoosterWidget
import com.ultragaming.control.data.Store
import com.ultragaming.control.device.Device

/** Acompanha a temperatura da bateria enquanto você joga. Só roda quando você inicia. */
class MonitorService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var store: Store
    private var lastAlert = 0L
    private var lastBreak = 0L
    private var lastMemory = 0L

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
            if (store.alertStorage && snapshot.freeStorage < 5 * Health.GB &&
                System.currentTimeMillis() - store.lastStorageAlert > 6 * 3_600_000L
            ) {
                store.lastStorageAlert = System.currentTimeMillis()
                nm.notify(5, alert("Armazenamento quase cheio", "Restam %.1f GB livres.".format(snapshot.freeStorage.toDouble() / Health.GB)))
                store.addLog("Aviso de armazenamento")
            }
            if (store.alertMemory && snapshot.lowMemory && (lastMemory == 0L || now - lastMemory > 10 * 60_000)) {
                lastMemory = now
                nm.notify(6, alert("Memória baixa", "O Android informa pouca RAM. Feche apps que não está usando."))
            }
            BoosterWidget.updateAll(this@MonitorService)
            handler.postDelayed(this, 30_000)
        }
    }

    private val watcher = GameWatcher()
    private var foreground: String? = null
    private var lastQuery = 0L
    private var bar: OverlayBar? = null

    /** A cada 3 s: barra flutuante e detecção de jogo aberto ou fechado. */
    private val watch = object : Runnable {
        override fun run() {
            syncBar()
            if (store.autoGame && Apps.hasUsageAccess(this@MonitorService)) detectGames()
            handler.postDelayed(this, 3000)
        }
    }

    private fun syncBar() {
        val wanted = store.overlayOn && Settings.canDrawOverlays(this)
        if (wanted && bar == null) bar = OverlayBar(this) { store.overlayOn = false; syncBar(); release(this) }.also { it.show() }
        if (!wanted) {
            bar?.hide()
            bar = null
        }
        bar?.refresh()
    }

    private fun detectGames() {
        val now = System.currentTimeMillis()
        val from = if (lastQuery == 0L) now - 10_000 else lastQuery - 1000
        lastQuery = now
        val events = getSystemService(UsageStatsManager::class.java).queryEvents(from, now)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) foreground = event.packageName
        }
        val games = store.games().filter { it.packageName.isNotBlank() }
        watcher.update(foreground, games.associate { it.packageName to it.id }, now).forEach { e ->
            when (e) {
                is GameEvent.Opened -> games.firstOrNull { it.id == e.gameId }?.let(::opened)
                is GameEvent.Closed -> closed(e.gameId)
            }
        }
    }

    private fun opened(game: Game) {
        val nm = getSystemService(NotificationManager::class.java)
        val used = store.selectedApps.let { chosen ->
            if (chosen.isEmpty()) emptyList() else Apps.recent(this).filter { it.app.packageName in chosen }.map { it.app.name }
        }
        val text = if (used.isEmpty()) "Ativar o perfil ${game.profile.title}?" else "Sugestão: feche ${used.joinToString()}."
        val apply = PendingIntent.getService(
            this, 10, Intent(this, MonitorService::class.java).setAction(ACTION_APPLY).putExtra(EXTRA_GAME, game.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        nm.notify(
            4,
            builder("alerts", "Jogo aberto: ${game.name}", text).setAutoCancel(true)
                .addAction(Notification.Action.Builder(null, "Ativar ${game.profile.title}", apply).build())
                .build(),
        )
        store.addLog("Jogo aberto: ${game.name}")
    }

    private fun closed(gameId: Long) {
        getSystemService(NotificationManager::class.java).cancel(4)
        if (store.appliedFor != gameId) return
        store.appliedFor = null
        val previous = store.previousProfile
        if (previous != null) Tuner.apply(this, previous) else Tuner.restore(this)
        store.addLog("Jogo fechado: perfil anterior restaurado")
    }

    private fun applyFor(gameId: Long) {
        val game = store.games().firstOrNull { it.id == gameId } ?: return
        if (store.appliedFor == null) store.previousProfile = store.activeProfile
        Tuner.apply(this, game.profile)
        store.appliedFor = gameId
        getSystemService(NotificationManager::class.java).cancel(4)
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
        handler.removeCallbacks(watch)
        if (intent?.action == ACTION_STOP) {
            store.overlayOn = false
            store.autoGame = false
            stop(this)
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_APPLY) applyFor(intent.getLongExtra(EXTRA_GAME, 0))
        handler.post(tick)
        handler.post(watch)
        return START_NOT_STICKY
    }

    private fun builder(channel: String, title: String, text: String) = Notification.Builder(this, channel)
        .setSmallIcon(R.drawable.ic_stat)
        .setContentTitle(title)
        .setContentText(text)
        .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))

    private fun status(text: String) = builder("monitor", "Booster Ultra", text).setOngoing(true).setOnlyAlertOnce(true)
        .addAction(
            Notification.Action.Builder(
                null, "Parar",
                PendingIntent.getService(this, 11, Intent(this, MonitorService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE),
            ).build(),
        )
        .build()
    private fun alert(title: String, text: String) = builder("alerts", title, text).setAutoCancel(true).build()

    override fun onDestroy() {
        running = false
        handler.removeCallbacks(tick)
        handler.removeCallbacks(watch)
        bar?.hide()
        bar = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val ID = 1
        private const val ACTION_APPLY = "apply"
        private const val ACTION_STOP = "stop"
        private const val EXTRA_GAME = "game"

        @Volatile
        var running = false
            private set

        fun start(c: Context) = runCatching { c.startForegroundService(Intent(c, MonitorService::class.java)) }.isSuccess
        /** Desliga o serviço quando nada mais precisa dele. */
        fun release(c: Context) {
            val store = Store(c)
            val needed = store.session != null || store.overlayOn || store.autoGame || store.activeProfile?.monitor == true
            if (!needed) stop(c)
        }

        fun stop(c: Context) {
            running = false
            c.stopService(Intent(c, MonitorService::class.java))
        }
    }
}

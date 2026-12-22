package com.ultragaming.control.device

import android.content.Context
import android.provider.Settings
import com.ultragaming.control.core.Profile
import com.ultragaming.control.data.Store
import com.ultragaming.control.service.MonitorService

/** Aplica perfis e desfaz exatamente o que o próprio app mudou. */
object Tuner {
    fun canWrite(c: Context) = Settings.System.canWrite(c)

    private val keys = listOf(
        Settings.System.SCREEN_BRIGHTNESS_MODE,
        Settings.System.SCREEN_BRIGHTNESS,
        Settings.System.SCREEN_OFF_TIMEOUT,
    )

    private fun read(c: Context, key: String) = runCatching { Settings.System.getInt(c.contentResolver, key) }.getOrNull()
    private fun put(c: Context, key: String, value: Int) =
        runCatching { Settings.System.putInt(c.contentResolver, key, value) }.getOrDefault(false)

    /** @return linhas do que foi e do que não foi feito. */
    fun apply(c: Context, profile: Profile): List<String> {
        val store = Store(c)
        val done = mutableListOf<String>()
        if (canWrite(c)) {
            // Guarda o original só uma vez, antes da primeira mudança.
            keys.forEach { key -> if (store.original(key) == null) read(c, key)?.let { store.setOriginal(key, it) } }
            store.original(Settings.System.SCREEN_OFF_TIMEOUT)?.let {
                if (put(c, Settings.System.SCREEN_OFF_TIMEOUT, profile.screenTimeoutMs)) done += "Tempo de tela: ${profile.screenTimeoutMs / 1000} s"
            }
            val percent = profile.brightnessPercent
            if (percent != null) {
                put(c, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                if (put(c, Settings.System.SCREEN_BRIGHTNESS, 255 * percent / 100)) done += "Brilho: $percent%"
            } else {
                // Este perfil não mexe no brilho: devolve o que estava antes.
                listOf(Settings.System.SCREEN_BRIGHTNESS, Settings.System.SCREEN_BRIGHTNESS_MODE)
                    .forEach { key -> store.original(key)?.let { put(c, key, it) } }
                done += "Brilho: como estava antes"
            }
        } else done += "Brilho e tempo de tela não alterados (falta a permissão \"Modificar configurações\")"

        if (profile.dnd) {
            if (Apps.setDnd(c, true)) {
                store.dndByApp = true
                done += "Não Perturbe ligado"
            } else done += "Não Perturbe não alterado (sem permissão)"
        } else if (store.dndByApp) {
            Apps.setDnd(c, false)
            store.dndByApp = false
            done += "Não Perturbe desligado"
        }

        store.activeProfile = profile
        if (profile.monitor) {
            if (MonitorService.start(c)) done += "Monitor de temperatura ligado"
        } else MonitorService.release(c)
        store.addLog("Perfil ${profile.title}: ${done.joinToString("; ")}")
        return done
    }

    fun restore(c: Context): List<String> {
        val store = Store(c)
        val done = mutableListOf<String>()
        if (canWrite(c)) {
            var restored = false
            keys.asReversed().forEach { key ->
                store.original(key)?.let { if (put(c, key, it)) restored = true }
                store.setOriginal(key, null)
            }
            if (restored) done += "Brilho e tempo de tela restaurados"
        } else if (keys.any { store.original(it) != null }) {
            done += "Libere \"Modificar configurações\" para restaurar brilho e tempo de tela"
        }
        if (store.dndByApp) {
            Apps.setDnd(c, false)
            store.dndByApp = false
            done += "Não Perturbe desligado"
        }
        store.activeProfile = null
        store.appliedFor = null
        MonitorService.release(c)
        if (done.isEmpty()) done += "Nada para restaurar"
        store.addLog("Restaurar: ${done.joinToString("; ")}")
        return done
    }
}

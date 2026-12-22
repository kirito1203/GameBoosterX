package com.ultragaming.control.device

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs

data class Battery(val percent: Int?, val temp: Float?, val charging: Boolean, val health: String)

data class Snapshot(
    val totalRam: Long,
    val freeRam: Long,
    val lowMemory: Boolean,
    val battery: Battery,
    val totalStorage: Long,
    val freeStorage: Long,
    val thermalStatus: Int?,
)

/** Somente APIs públicas. O que o aparelho não informar fica null. */
object Device {
    private fun battery(c: Context): Battery {
        val i = c.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val temp = i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val health = when (i?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Boa"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Superaquecida"
            BatteryManager.BATTERY_HEALTH_COLD -> "Fria"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Com defeito"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Sobretensão"
            else -> "Não informada"
        }
        return Battery(
            percent = if (level >= 0 && scale > 0) level * 100 / scale else null,
            temp = if (temp == Int.MIN_VALUE) null else temp / 10f,
            charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL,
            health = health,
        )
    }

    fun snapshot(c: Context): Snapshot {
        val mem = ActivityManager.MemoryInfo()
        c.getSystemService(ActivityManager::class.java).getMemoryInfo(mem)
        val fs = StatFs(Environment.getDataDirectory().path)
        val thermal = if (Build.VERSION.SDK_INT >= 29) c.getSystemService(PowerManager::class.java).currentThermalStatus else null
        return Snapshot(mem.totalMem, mem.availMem, mem.lowMemory, battery(c), fs.totalBytes, fs.availableBytes, thermal)
    }

    /** Frequência média atual e máxima dos núcleos, em MHz. Não é "uso de CPU". */
    fun cpuFrequency(): Pair<Int, Int>? {
        fun read(i: Int, f: String) = runCatching {
            java.io.File("/sys/devices/system/cpu/cpu$i/cpufreq/$f").readText().trim().toInt()
        }.getOrNull()
        val pairs = (0 until Runtime.getRuntime().availableProcessors()).mapNotNull { i ->
            val cur = read(i, "scaling_cur_freq")
            val max = read(i, "cpuinfo_max_freq")
            if (cur != null && max != null) cur to max else null
        }
        if (pairs.isEmpty()) return null
        return pairs.map { it.first }.average().toInt() / 1000 to pairs.maxOf { it.second } / 1000
    }

    fun processor(): String {
        val soc = if (Build.VERSION.SDK_INT >= 31) {
            listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL).filter { it.isNotBlank() && it != Build.UNKNOWN }.joinToString(" ")
        } else ""
        return soc.ifBlank { Build.HARDWARE }
    }

    /** Contexto OpenGL temporário só para perguntar o nome real da GPU. */
    val gpu: Pair<String, String>? by lazy {
        runCatching {
            val dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val ver = IntArray(2)
            check(EGL14.eglInitialize(dpy, ver, 0, ver, 1))
            val cfg = arrayOfNulls<EGLConfig>(1)
            val n = IntArray(1)
            EGL14.eglChooseConfig(
                dpy,
                intArrayOf(EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE),
                0, cfg, 0, 1, n, 0,
            )
            val ctx = EGL14.eglCreateContext(dpy, cfg[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            val surf = EGL14.eglCreatePbufferSurface(dpy, cfg[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            EGL14.eglMakeCurrent(dpy, surf, surf, ctx)
            val renderer: String? = GLES20.glGetString(GLES20.GL_RENDERER)
            val version: String? = GLES20.glGetString(GLES20.GL_VERSION)
            EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(dpy, surf)
            EGL14.eglDestroyContext(dpy, ctx)
            renderer?.let { it to version.orEmpty() }
        }.getOrNull()
    }
}

package com.ultragaming.control.device

import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings

data class AppInfo(val name: String, val packageName: String, val isGame: Boolean)
data class RecentApp(val app: AppInfo, val lastUsed: Long, val sizeBytes: Long?)

object Apps {
    fun installed(c: Context): List<AppInfo> {
        val pm = c.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(main, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != c.packageName }
            .map {
                @Suppress("DEPRECATION")
                val game = it.category == ApplicationInfo.CATEGORY_GAME || it.flags and ApplicationInfo.FLAG_IS_GAME != 0
                AppInfo(pm.getApplicationLabel(it).toString(), it.packageName, game)
            }
            .sortedWith(compareByDescending<AppInfo> { it.isGame }.thenBy { it.name.lowercase() })
    }

    fun hasUsageAccess(c: Context): Boolean {
        val ops = c.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * Apps usados nas últimas 3 horas. O Android não informa a um app comum quais processos
     * dos outros estão ativos nem quanta RAM ou CPU cada um usa.
     */
    fun recent(c: Context): List<RecentApp> {
        if (!hasUsageAccess(c)) return emptyList()
        val since = System.currentTimeMillis() - 3 * 3_600_000L
        val stats = c.getSystemService(UsageStatsManager::class.java).queryAndAggregateUsageStats(since, System.currentTimeMillis())
        val apps = installed(c).associateBy { it.packageName }
        val storage = c.getSystemService(StorageStatsManager::class.java)
        return stats.values
            .filter { it.lastTimeUsed >= since && it.packageName in apps }
            .sortedByDescending { it.lastTimeUsed }
            .take(15)
            .map { u ->
                val size = runCatching {
                    val s = storage.queryStatsForPackage(StorageManager.UUID_DEFAULT, u.packageName, Process.myUserHandle())
                    s.appBytes + s.dataBytes
                }.getOrNull()
                RecentApp(apps.getValue(u.packageName), u.lastTimeUsed, size)
            }
    }

    private fun start(c: Context, intent: Intent): Boolean =
        runCatching { c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

    fun launch(c: Context, pkg: String): Boolean =
        pkg.isNotBlank() && (c.packageManager.getLaunchIntentForPackage(pkg)?.let { start(c, it) } ?: false)

    fun details(c: Context, pkg: String) =
        start(c, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))

    fun open(c: Context, action: String) {
        if (!start(c, Intent(action))) start(c, Intent(Settings.ACTION_SETTINGS))
    }

    fun hasDndAccess(c: Context) = c.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted

    fun setDnd(c: Context, on: Boolean): Boolean = runCatching {
        if (!hasDndAccess(c)) return false
        c.getSystemService(NotificationManager::class.java).setInterruptionFilter(
            if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL,
        )
        true
    }.getOrDefault(false)
}

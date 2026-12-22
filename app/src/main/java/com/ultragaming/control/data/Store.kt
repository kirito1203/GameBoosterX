package com.ultragaming.control.data

import android.content.Context
import com.ultragaming.control.core.*
import org.json.JSONArray
import org.json.JSONObject

/** Persistência local em JSON nas preferências privadas do app. */
class Store(context: Context) {
    private val p = context.applicationContext.getSharedPreferences("ubu", Context.MODE_PRIVATE)

    private fun <T> read(key: String, parse: (JSONObject) -> T): List<T> = runCatching {
        val a = JSONArray(p.getString(key, "[]"))
        (0 until a.length()).map { parse(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    private fun <T> write(key: String, list: List<T>, encode: (T) -> JSONObject) =
        p.edit().putString(key, JSONArray(list.map(encode)).toString()).apply()

    private fun Config.json() = JSONObject().put("res", resolution).put("dxvk", dxvk).put("vkd", vkd3d)
        .put("gfx", graphics).put("fps", fpsLimit).put("drv", driver)

    private fun config(o: JSONObject) = Config(
        o.optString("res"), o.optString("dxvk"), o.optString("vkd"),
        o.optString("gfx"), o.optString("fps"), o.optString("drv"),
    )

    fun games(): List<Game> {
        if (!p.contains("games")) saveGames(
            listOf(
                Triple("Roblox", Platform.ANDROID, "com.roblox.client"),
                Triple("Minecraft", Platform.ANDROID, "com.mojang.minecraftpe"),
                Triple("Friday Night Funkin'", Platform.ANDROID, ""),
                Triple("Hollow Knight", Platform.WINLATOR, ""),
            ).mapIndexed { i, (n, pf, pkg) -> Game(i + 1L, n, pf, pkg, Advisor.recommended(n, pf)) },
        )
        return read("games") {
            Game(
                it.getLong("id"), it.getString("name"), Platform.valueOf(it.getString("pf")),
                it.optString("pkg"), config(it.getJSONObject("cfg")), it.optString("notes"),
            )
        }
    }

    fun saveGames(list: List<Game>) = write("games", list) {
        JSONObject().put("id", it.id).put("name", it.name).put("pf", it.platform.name)
            .put("pkg", it.packageName).put("cfg", it.config.json()).put("notes", it.notes)
    }

    fun saveGame(g: Game) {
        val list = games()
        saveGames(if (list.any { it.id == g.id }) list.map { if (it.id == g.id) g else it } else list + g)
    }

    fun deleteGame(id: Long) {
        saveGames(games().filter { it.id != id })
        saveResults(results().filter { it.gameId != id })
        if (session?.gameId == id) session = null
    }

    fun results(): List<TestResult> = read("results") {
        TestResult(
            it.getLong("id"), it.getLong("game"), it.getLong("time"), config(it.getJSONObject("cfg")),
            if (it.has("avg")) it.getInt("avg") else null,
            if (it.has("min")) it.getInt("min") else null,
            if (it.has("t0")) it.getDouble("t0").toFloat() else null,
            if (it.has("t1")) it.getDouble("t1").toFloat() else null,
            it.optInt("dur"),
        )
    }

    fun saveResults(list: List<TestResult>) = write("results", list) { r ->
        JSONObject().put("id", r.id).put("game", r.gameId).put("time", r.time).put("cfg", r.config.json())
            .put("dur", r.minutes).apply {
                r.avgFps?.let { put("avg", it) }
                r.minFps?.let { put("min", it) }
                r.startTemp?.let { put("t0", it.toDouble()) }
                r.endTemp?.let { put("t1", it.toDouble()) }
            }
    }

    fun temps(): List<TempSample> = read("temps") { TempSample(it.getLong("t"), it.getDouble("c").toFloat()) }

    fun addTemp(c: Float) {
        val now = System.currentTimeMillis()
        val list = temps()
        if (list.isNotEmpty() && now - list.last().time < 25_000) return
        write("temps", (list + TempSample(now, c)).takeLast(720)) { JSONObject().put("t", it.time).put("c", it.celsius.toDouble()) }
    }

    fun log(): List<LogEntry> = read("log") { LogEntry(it.getLong("t"), it.getString("x")) }

    fun addLog(text: String) = write("log", (log() + LogEntry(System.currentTimeMillis(), text)).takeLast(200)) {
        JSONObject().put("t", it.time).put("x", it.text)
    }

    fun clearHistory() = p.edit().remove("log").remove("temps").apply()

    var session: Session?
        get() = if (!p.contains("sGame")) null else Session(
            p.getLong("sGame", 0), p.getLong("sStart", 0),
            if (p.contains("sTemp")) p.getFloat("sTemp", 0f) else null,
        )
        set(v) {
            val e = p.edit().remove("sGame").remove("sStart").remove("sTemp")
            if (v != null) {
                e.putLong("sGame", v.gameId).putLong("sStart", v.start)
                v.startTemp?.let { e.putFloat("sTemp", it) }
            }
            e.apply()
        }

    var alertsOn: Boolean
        get() = p.getBoolean("alerts", true)
        set(v) = p.edit().putBoolean("alerts", v).apply()

    var tempLimit: Int
        get() = p.getInt("limit", 40)
        set(v) = p.edit().putInt("limit", v).apply()

    var breakMinutes: Int
        get() = p.getInt("break", 45)
        set(v) = p.edit().putInt("break", v).apply()

    var dndWithSession: Boolean
        get() = p.getBoolean("dnd", false)
        set(v) = p.edit().putBoolean("dnd", v).apply()

    var lastBench: Pair<Long, Long>?
        get() = if (!p.contains("bCpu")) null else p.getLong("bCpu", 0) to p.getLong("bMem", 0)
        set(v) {
            if (v != null) p.edit().putLong("bCpu", v.first).putLong("bMem", v.second).apply()
        }
}

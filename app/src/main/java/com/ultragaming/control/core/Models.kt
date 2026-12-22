package com.ultragaming.control.core

enum class Platform(val label: String) { ANDROID("Android"), GAMEHUB("GameHub"), WINLATOR("Winlator") }

data class Config(
    val resolution: String = "1280x720",
    val dxvk: String = "",
    val vkd3d: String = "",
    val graphics: String = "Baixo",
    val fpsLimit: String = "30",
    val driver: String = "",
)

data class Game(
    val id: Long,
    val name: String,
    val platform: Platform,
    val packageName: String = "",
    val config: Config = Config(),
    val notes: String = "",
    /** Perfil oferecido quando o jogo é aberto. */
    val profile: Profile = Profile.ULTRA,
    /** Configuração que o usuário guardou como a melhor para este jogo. */
    val favorite: Config? = null,
)

/** O FPS é sempre informado pelo usuário (null = não informado). */
data class TestResult(
    val id: Long,
    val gameId: Long,
    val time: Long,
    val config: Config,
    val avgFps: Int?,
    val minFps: Int?,
    val startTemp: Float?,
    val endTemp: Float?,
    val minutes: Int,
)

data class TempSample(val time: Long, val celsius: Float)
data class LogEntry(val time: Long, val text: String)
data class Session(val gameId: Long, val start: Long, val startTemp: Float?)

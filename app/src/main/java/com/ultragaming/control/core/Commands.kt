package com.ultragaming.control.core

import java.text.Normalizer

enum class Command(val label: String) {
    TURBO_ON("Iniciar Turbo"),
    TURBO_OFF("Desativar Turbo"),
    BOOST("Otimizar celular"),
    GAMES("Abrir jogos"),
    TEMPERATURE("Ver temperatura"),
    MEMORY("Ver memória"),
    BATTERY("Ver bateria"),
    GAMEHUB("Abrir GameHub"),
    WINLATOR("Abrir Winlator"),
    DIAGNOSIS("Abrir diagnóstico"),
    HISTORY("Ver histórico"),
}

object Commands {
    private fun plain(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    /** Interpreta texto digitado ou falado. Retorna null quando não reconhece. */
    fun parse(text: String): Command? {
        val t = plain(text)
        fun has(vararg w: String) = w.any { it in t }
        return when {
            has("turbo") && has("desativ", "desligar", "parar", "restaurar") -> Command.TURBO_OFF
            has("turbo") -> Command.TURBO_ON
            has("otimiz", "boost") -> Command.BOOST
            has("gamehub", "game hub") -> Command.GAMEHUB
            has("winlator", "win lator") -> Command.WINLATOR
            has("diagnostico") -> Command.DIAGNOSIS
            has("temperatura") -> Command.TEMPERATURE
            has("memoria", "ram") -> Command.MEMORY
            has("bateria") -> Command.BATTERY
            has("historico") -> Command.HISTORY
            has("jogo", "biblioteca") -> Command.GAMES
            else -> null
        }
    }
}

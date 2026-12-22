package com.ultragaming.control.core

sealed interface GameEvent {
    data class Opened(val gameId: Long) : GameEvent
    data class Closed(val gameId: Long) : GameEvent
}

/** Decide quando um jogo abriu ou foi fechado a partir do app que está na frente. */
class GameWatcher(private val graceMs: Long = 10_000) {
    private var current: Long? = null
    private var awaySince: Long? = null

    fun update(foreground: String?, games: Map<String, Long>, now: Long): List<GameEvent> {
        if (foreground == null) return emptyList()
        val id = games[foreground]
        val open = current
        if (id != null) {
            awaySince = null
            if (id == open) return emptyList()
            current = id
            return listOfNotNull(open?.let { GameEvent.Closed(it) }, GameEvent.Opened(id))
        }
        if (open == null) return emptyList()
        // Saídas rápidas (notificação, resposta de mensagem) não contam como fechar o jogo.
        val since = awaySince ?: now.also { awaySince = it }
        if (now - since < graceMs) return emptyList()
        current = null
        awaySince = null
        return listOf(GameEvent.Closed(open))
    }
}

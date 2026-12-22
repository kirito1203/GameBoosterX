package com.ultragaming.control.core

/** Cada perfil altera só o que um app comum pode alterar, e tudo pode ser restaurado. */
enum class Profile(
    val title: String,
    val description: String,
    val dnd: Boolean,
    val brightnessPercent: Int?,
    val screenTimeoutMs: Int,
    val monitor: Boolean,
) {
    PERFORMANCE("PERFORMANCE", "Fluidez e estabilidade: Não Perturbe, tela acesa por 10 min e monitor de temperatura.", true, null, 600_000, true),
    BALANCED("EQUILIBRADO", "Uso normal: notificações liberadas, tela por 1 min, brilho como está.", false, null, 60_000, false),
    ECONOMY("ECONOMIA", "Tarefas leves: brilho em 30% e tela por 30 s.", false, 30, 30_000, false),
    ULTRA("ULTRA GAMING", "Jogos pesados: Não Perturbe, brilho em 70% para aquecer menos, tela por 30 min e monitor.", true, 70, 1_800_000, true),
}

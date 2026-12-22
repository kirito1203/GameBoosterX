package com.ultragaming.control.core

/** Regras fixas e transparentes. São pontos de partida para testar, não garantias de FPS. */
object Advisor {
    fun recommended(name: String, platform: Platform): Config {
        val n = name.lowercase()
        if (platform == Platform.ANDROID) return when {
            "minecraft" in n -> Config("Nativa", graphics = "Simples, 8 chunks, simulação 4", fpsLimit = "60")
            "roblox" in n -> Config("Nativa", graphics = "Qualidade manual 2 a 4", fpsLimit = "60")
            else -> Config("Nativa", graphics = "Médio", fpsLimit = "60")
        }
        return Config(
            resolution = if ("hollow" in n || "funkin" in n) "1280x720" else "960x544",
            dxvk = "1.10.3",
            graphics = "Baixo",
            fpsLimit = "30",
            driver = "Compatível com Mali (Vortek/Wrapper)",
        )
    }

    fun forGame(game: Game, gpu: String?, freeRam: Long, batteryTemp: Float?, thermalStatus: Int?): List<Advice> {
        val out = mutableListOf<Advice>()
        val c = game.config
        val mali = gpu?.contains("mali", ignoreCase = true) == true
        if (game.platform != Platform.ANDROID) {
            if (mali && c.driver.contains("turnip", true))
                out += Advice(Level.CRITICO, "Turnip só funciona em GPU Adreno. Na Mali use Vortek, Wrapper, Gladio ou VirGL, conforme sua versão.")
            if (c.vkd3d.isNotBlank())
                out += Advice(Level.ATENCAO, "VKD3D é para DirectX 12, que dificilmente roda bem nesta classe de GPU. Prefira o modo DX11 ou DX9 do jogo.")
            if (mali && c.dxvk.trim().startsWith("2"))
                out += Advice(Level.ATENCAO, "DXVK 2.x exige mais do driver Vulkan. Se der tela preta ou fechar, teste o 1.10.3.")
            val height = c.resolution.lowercase().substringAfter('x', "").trim().toIntOrNull()
            if (height != null && height > 720)
                out += Advice(Level.ATENCAO, "Acima de 720p pesa muito na GPU. Teste 1280x720 ou 960x544.")
            if (freeRam < 3 * Health.GB)
                out += Advice(Level.ATENCAO, "Jogos de PC usam muita memória. Tente ter 3 GB livres antes de abrir.")
        }
        out += Health.check(freeRam, false, batteryTemp, thermalStatus, Long.MAX_VALUE)
        val r = recommended(game.name, game.platform)
        out += Advice(
            Level.OK,
            "Ponto de partida: resolução ${r.resolution}, gráficos ${r.graphics}, limite ${r.fpsLimit} FPS" +
                if (r.dxvk.isNotBlank()) ", DXVK ${r.dxvk} (DirectX 9 a 11)." else ".",
        )
        return out
    }

    fun steps(platform: Platform): List<String> = when (platform) {
        Platform.WINLATOR -> listOf(
            "Abra o Winlator e edite o contêiner ou o atalho do jogo.",
            "Em Screen Size, escolha a resolução do perfil.",
            "Em Graphics Driver, escolha a opção para Mali (nunca Turnip).",
            "Em DX Wrapper, escolha DXVK e a versão do perfil.",
            "Ative o HUD de FPS, se a sua versão tiver.",
            "Jogue a mesma cena e anote o FPS aqui.",
        )
        Platform.GAMEHUB -> listOf(
            "No GameHub, abra o jogo e entre nas configurações dele.",
            "Ajuste resolução e limite de FPS conforme o perfil.",
            "Escolha o driver compatível com Mali e a versão do DXVK.",
            "Ative o contador de desempenho, se disponível.",
            "Jogue a mesma cena e anote o FPS aqui.",
        )
        Platform.ANDROID -> listOf(
            "Abra as configurações de vídeo dentro do jogo.",
            "Aplique a qualidade gráfica do perfil.",
            "Ative o contador de FPS do jogo, se existir.",
            "Jogue a mesma cena por alguns minutos e anote o resultado.",
        )
    }
}

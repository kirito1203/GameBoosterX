# REALME BOOSTER ULTRA (Kotlin + Jetpack Compose)

Feito para o realme C71, Android 16, sem root. Link creator.

## Funções
Painel, Modo Turbo, biblioteca e perfis, sessões com comparação antes/depois, teste de fluidez,
temperatura com avisos, modo inteligente, teste de desempenho, diagnóstico e histórico.

Limites do Android sem root: não fecha outros apps sozinho, não lê o FPS de outro jogo,
não lê temperatura da CPU e não altera GameHub/Winlator.

## Compilar
JDK 17 + Android SDK 36: `./gradlew testDebugUnitTest assembleRelease`
No GitHub, o workflow "Booster Ultra APK" testa e publica o APK em Releases.

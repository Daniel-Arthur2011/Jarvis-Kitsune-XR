# Kitsune XR

Aplicativo Android nativo (**Kotlin + Jetpack Compose + Material 3**, *single Activity / single module*) projetado como um ambiente futurista de realidade mista e VR Box, otimizado para dispositivos de entrada como o **Motorola Moto G04 (Android 14, 4 GB RAM, sem giroscópio físico)**.

## Funcionalidades Implementadas

1. **Menu Principal Kitsune XR**: Identidade visual preta/vermelha neon/laranja tecnológica/azul elétrico, fontes empacotadas (`Orbitron`, `Rajdhani`, `JetBrains Mono`), emblema oficial da raposa cibernética, botão **PLAY**, telemetria ao vivo (RAM, bateria, sensores, controles) e acesso direto aos módulos:
   - VR MODE, HAND TRACKING, ASSISTENTE JARVIS, NAVEGADOR, APLICATIVOS, JOGOS, EMULADORES, FAVORITOS, MODO COMBATE, PASSTHROUGH, SENSOR DE PAREDE e CONFIGURAÇÕES.
2. **Sistema VR Box**: Modo horizontal com tela dividida (olho esquerdo/direito), ajustes de distância IPD, escala, curvatura visual e posição vertical, paralaxe pelo Fake Gyro e **gesto especial de segurar ~1 segundo e soltar** para alternar o modo imersivo fullscreen (`WindowInsetsControllerCompat`).
3. **CameraX Passthrough Compartilhado**: Uma única instância de câmera (`320x240` para análise) com controle de brilho/contraste por matriz de cor, troca frontal/traseira e gerenciador de prioridade entre módulos.
4. **Fake Gyroscope (Fluxo Óptico Experimental)**: Estimativa visual de deslocamento horizontal/vertical baseada nas projeções de luminância da câmera, com suavização, sensibilidade, deadzone e recalibração manual.
5. **Hand Tracking Experimental**: Segmentação óptica YCbCr + movimento no fluxo CameraX com malha vermelha semitransparente inspirada em rastreamento espacial (21 pontos articulados + cursor branco no indicador) renderizada **sempre acima** dos painéis virtuais. Classifica pinça (clique/arraste/borda), mão aberta, punho fechado e dois dedos. A detecção de mão **nunca** abre o menu inicial automaticamente.
6. **Assistente JARVIS**: Interface futurista com orbe animado, `SpeechRecognizer` (pt-BR), `TextToSpeech` (pt-BR), **comandos locais offline** (abrir módulos, apps instalados, lanterna, modo econômico, recalibrar giroscópio, telemetria) e **Gemini via Firebase AI Logic** (`gemini-4-hydrogen` com fallback automático para `gemini-3.5-flash-lite`) sem chaves de API no código-fonte.
7. **Navegador Integrado**: `WebView` com abas, barra de endereço/busca, voltar/avançar/atualizar, favoritos, histórico persistente e tela cheia.
8. **Launcher de Aplicativos / Jogos / Emuladores**: Usa `PackageManager` com `<queries>` (compatível com políticas do Google Play), lista ícones reais, busca, categorias, favoritos e detecta emuladores instalados (PPSSPP, RetroArch, Dolphin, DuckStation, etc.) e controles Bluetooth/USB OTG/teclado/mouse com remapeamento de botões.
9. **Janelas Flutuantes**: Janelas internas arrastáveis, redimensionáveis, minimizáveis, maximizáveis e fecháveis (Telemetria, Controles Rápidos, Gamepad Virtual e Notas XR).
10. **Modo Combate**: HUD tático independente vermelho/preto com mira animada, medidores reais de bateria/RAM e barra de habilidades.
11. **Sensor de Escuridão e Lanterna**: Usa `Sensor.TYPE_LIGHT` quando presente ou fallback pela luminância da câmera, com acionamento manual/automático do flash via `CameraManager.setTorchMode`.
12. **Sensor de Parede Experimental**: Grade 3x3 sobre o CameraX analisando energia de bordas e expansão temporal com aviso de baixa confiança.
13. **Configurações Completas (DataStore)** + **Validador Seguro de Atualização ZIP** (via SAF `OpenDocument`, com proteção contra *ZIP Slip*, limite de tamanho/entradas, validação de `manifest.json` e bloqueio de scripts/executáveis).

## Limitações Conhecidas e Transparência Técnica

- **VR Box**: Exibe visualização **duplicada** em tela dividida para lentes VR Box. Não há estereoscopia real de duas câmeras.
- **Fake Gyroscope**: Estimativa óptica pela câmera; sujeita a deriva e baixa confiança em ambientes escuros ou lisos. Não substitui giroscópio físico nem rastreamento 6DoF.
- **Hand Tracking**: Usa motor óptico leve em Kotlin puro sobre CameraX (para preservar RAM/CPU no Moto G04). O arquivo de pesos `.task` do MediaPipe Hand Landmarker não está embutido neste build.
- **Sensor de Parede**: Estimativa monocular de bordas; **não** mede distância exata e **não** é um sistema de segurança.
- **Aplicativos Externos / Emuladores**: Por restrição de segurança do Android, aplicativos externos e emuladores são abertos via `Intent` fora da janela virtual do Kitsune XR.
- **Atualização por ZIP**: Valida estrutura e manifesto com segurança; **não** executa código arbitrário (`.dex`, `.jar`, `.so`, `.sh`) nem substitui arquivos internos. Atualizações do APK seguem o instalador oficial do Android com confirmação do usuário.
- **Gemini / Firebase AI Logic**: Requer o projeto Firebase provisionado (já configurado em `app/google-services.json` e App Check via `configureAppCheck(this, intent)`).

## Como Compilar (Android Studio / AndroidIDE)

1. Exporte o projeto como ZIP no AI Studio e extraia em seu computador ou celular.
2. Abra a pasta raiz do projeto no **Android Studio** ou no **AndroidIDE**.
3. Aguarde a sincronização do Gradle (`AGP 9.1.1`, `Kotlin 2.4.21`, `JDK 17`).
4. Para gerar o APK de debug pelo terminal (incluindo AndroidIDE):
   ```sh
   chmod +x gradlew
   ./gradlew assembleDebug
   ```
5. O APK será gerado em:
   ```
   app/build/outputs/apk/debug/app-debug.apk
   ```
6. Para rodar os testes unitários locais (Robolectric + JUnit):
   ```sh
   ./gradlew :app:testDebugUnitTest
   ```

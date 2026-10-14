# RecordNow

Reconstrução independente de um gravador de tela Android usando somente APIs
públicas da plataforma. O projeto não contém código, recursos visuais,
certificados, credenciais ou identidade do aplicativo analisado.

## Recursos

- Captura da tela com consentimento explícito via `MediaProjection`.
- Vídeo H.264 em contêiner MP4.
- Áudio opcional: microfone ou reprodução do dispositivo no Android 10+.
- Pausar, retomar e encerrar pela notificação.
- Tela limpa (padrão): nada é desenhado sobre a gravação e a pausa e o encerramento ficam só na
  notificação.
- Botão flutuante opcional, quando a permissão de sobreposição é concedida. O Android não permite
  excluir uma janela da gravação de tela cheia, então esse botão **aparece no vídeo**.
- Galeria local para reproduzir, compartilhar e apagar gravações.

## Compilar

Use JDK 17 ou superior e Android SDK 36 (`compileSdk 36`, `targetSdk 35`):

```powershell
./gradlew.bat assembleDebug
./gradlew.bat testDebugUnitTest lintDebug
```

O APK de depuração é gerado em `app/build/outputs/apk/debug/`.

As versões do Compose e do AndroidX estão fixadas no catálogo
`gradle/libs.versions.toml` nas últimas que funcionam com o AGP 8.13. As
versões mais novas exigem AGP 9.1+ e `compileSdk 37`.

## Arquitetura

Kotlin, um único módulo `:app`, UI em Jetpack Compose (Material 3) e injeção de
dependências manual. Pacotes em `com.silas.screenrecorder`:

| Pacote | Responsabilidade |
| --- | --- |
| `recording/` | Núcleo de gravação sem UI: `RecorderEngine` (orquestra), `VideoEncoder`, `AudioCapture`, `MuxerSink`, `PauseClock`, `CaptureSizeCalculator` e as configurações `VideoQuality`/`AudioMode`. |
| `service/` | `ScreenRecordService` (foreground service), notificação, botão flutuante e `RecordingStateHolder`, o `StateFlow` com o estado da gravação lido pela UI. |
| `data/` | `RecordingsRepository` (listar, apagar, nomear arquivos), `RecordingProvider` (ContentProvider somente leitura) e a validação de caminhos. |
| `ui/home`, `ui/gallery` | Telas Compose com seus `ViewModel`s. `RecordingStarter` cuida de permissões e do consentimento de captura. |

O motor de gravação roda o loop de codificação em uma `suspend fun` (`RecorderEngine.encode`)
em uma thread dedicada; o serviço é dono do escopo de coroutines e o cancela em `onDestroy`.

## Limites

- O áudio interno depende da autorização do sistema e da política de captura
  definida pelos aplicativos que estão produzindo o som.
- Conteúdo protegido por DRM ou marcado como seguro não é capturável.
- A câmera frontal e um editor de vídeo não fazem parte desta versão.


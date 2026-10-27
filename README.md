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
- Galeria local com miniaturas, busca e ordenação, para reproduzir, compartilhar e apagar gravações.
- Contagem regressiva opcional (3 ou 5 segundos) antes de começar; ela não entra no vídeo.
- Ao gravar com microfone, o volume de mídia fica limitado a 40%; o volume anterior volta ao terminar. Aparelhos com volume absoluto por Bluetooth podem ignorar o limite.
- Ao terminar, um cartão no meio da tela mostra uma imagem do vídeo com Deletar, Visualizar e fechar; sem a permissão de sobreposição, o aviso continua sendo uma notificação.
- Configurações: pasta das gravações, lembrar as últimas escolhas e tema (sistema, claro ou escuro).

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
| `data/` | `RecordingsRepository` guarda e lista as gravações na pasta atual por meio de um `RecordingStore`: `AppFolderStore` (pasta do app, o padrão) ou `TreeFolderStore` (pasta escolhida pelo seletor do sistema). Se a pasta escolhida falhar, a gravação fica na pasta do app. `SettingsRepository` guarda as configurações em DataStore. `RecordingProvider` serve só a pasta do app. |
| `ui/home`, `ui/gallery` | Telas Compose com seus `ViewModel`s. `RecordingStarter` cuida de permissões e do consentimento de captura. |

O motor de gravação roda o loop de codificação em uma `suspend fun` (`RecorderEngine.encode`)
em uma thread dedicada; o serviço é dono do escopo de coroutines e o cancela em `onDestroy`.

## Pasta das gravações

Por padrão as gravações ficam na pasta do app (`Android/data/…/files/Movies/Recordings`). Em
Configurações dá para escolher outra pasta do armazenamento do aparelho ou de um cartão SD. A
gravação é escrita primeiro num arquivo local e copiada para a pasta escolhida quando termina.
Pastas em nuvem (como o Google Drive) não funcionam, e as gravações antigas ficam na pasta anterior.

## Limites

- O áudio interno depende da autorização do sistema e da política de captura
  definida pelos aplicativos que estão produzindo o som.
- Conteúdo protegido por DRM ou marcado como seguro não é capturável.
- A câmera frontal e um editor de vídeo não fazem parte desta versão.


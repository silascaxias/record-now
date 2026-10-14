# RecordNow

Reconstrução independente de um gravador de tela Android usando somente APIs
públicas da plataforma. O projeto não contém código, recursos visuais,
certificados, credenciais ou identidade do aplicativo analisado.

## Recursos

- Captura da tela com consentimento explícito via `MediaProjection`.
- Vídeo H.264 em contêiner MP4.
- Áudio opcional: microfone ou reprodução do dispositivo no Android 10+.
- Pausar, retomar e encerrar pela notificação.
- Botão flutuante opcional, quando a permissão de sobreposição é concedida.
- Galeria local para reproduzir, compartilhar e apagar gravações.

## Compilar

Use JDK 17 ou superior e Android SDK 35:

```powershell
./gradlew.bat assembleDebug
```

O APK de depuração é gerado em `app/build/outputs/apk/debug/`.

## Limites

- O áudio interno depende da autorização do sistema e da política de captura
  definida pelos aplicativos que estão produzindo o som.
- Conteúdo protegido por DRM ou marcado como seguro não é capturável.
- A câmera frontal e um editor de vídeo não fazem parte desta versão.


# Evidência e decisões de reconstrução

## Observado estaticamente no APK fornecido

- APK fornecido, versão `3.11.2.5`.
- `minSdk 23`, `targetSdk 35` e sete arquivos DEX.
- O manifesto declara um serviço foreground de projeção de mídia e atividades
  que solicitam consentimento por `MediaProjectionManager`.
- A atividade de permissão cria `createScreenCaptureIntent()` e encaminha o
  token aceito a um serviço foreground.
- O serviço de projeção inicia a notificação antes de redistribuir o token de
  captura para o restante do aplicativo.
- Há uma API interna com operações equivalentes a iniciar, parar, pausar,
  retomar e consultar estado, além de um serviço de controles flutuantes.

Evidências REA principais:

- pacote/manifesto: `ev_9c7906a9ccefe3092f734b2379466fad7539abba1c4a927b8e3117916f5cffd8`
- atividade de permissão: `ev_ea4b778e575b9753f03a0f6bf2a38f0b708d20b3701aeb26f9b77ca1e36c1594`
- encaminhamento do token: `ev_43925b3b5edaff7a364dc2fbd3d8c0173c2d9c58b3b0c7279c1291f58000f7bc`
- serviço de projeção: `ev_d686a9238de8d563084ea84d5d460a08bed45e3f9bcd418574192c7b8de3f34c`
- serviço de controles: `ev_d125dc260f1e8b20ceda87e13a550cf124af55e66b48e136f108d2cf27b5de81`

Essa evidência é de decompilação estática; o APK original não foi executado.

## Escolhas desta implementação

- Nova identidade: `com.silas.screenrecorder`, nome “RecordNow”.
- Implementação limpa com `MediaProjection`, `MediaCodec`, `MediaMuxer` e
  `AudioRecord`; nenhuma classe decompilada foi copiada.
- Arquivos ficam no diretório externo privado do app e são expostos somente
  por `FileProvider` ao compartilhar ou reproduzir.
- Não foram implementados anúncios, analytics, cobrança, assinatura, login,
  serviços remotos, casting, editor avançado, GIF, Knox ou qualquer ativo da
  marca original.

## Desconhecido ou não validado

- A análise estática não comprova comportamento em execução.
- Bibliotecas nativas e caminhos carregados dinamicamente do APK não foram
  necessários para esta reconstrução e não foram reutilizados.
- A compatibilidade real de codecs, áudio interno e sobreposição depende do
  fabricante e deve ser verificada em aparelho ou emulador.

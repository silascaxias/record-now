# Publicação no Google Play — RecordNow

## Checklist

- [ ] Criar keystore e `keystore.properties` (seção abaixo)
- [ ] Gerar o `.aab` assinado
- [ ] Publicar a política de privacidade em URL pública (`docs/privacy-policy.md`)
- [ ] Ficha da loja: nome, descrição curta/longa, ícone 512x512, imagem de destaque 1024x500, capturas de tela
- [ ] Categoria, classificação de conteúdo, público-alvo
- [ ] Formulário de Segurança dos dados
- [ ] Declarações de serviço em primeiro plano (+ vídeo de demonstração)
- [ ] Justificativas de permissões sensíveis
- [ ] Teste fechado, se exigido (veja o fim do documento)

## Build e assinatura

Criar a keystore (guarde o arquivo e as senhas em local seguro; perder a chave impede atualizações. Considere usar o Play App Signing, que é o padrão):

```
keytool -genkeypair -v -keystore release/recordnow.jks -alias recordnow -keyalg RSA -keysize 2048 -validity 10000
```

Criar `keystore.properties` na raiz do projeto (já está no `.gitignore`):

```
storeFile=release/recordnow.jks
storePassword=<senha-da-keystore>
keyAlias=recordnow
keyPassword=<senha-da-chave>
```

Gerar o bundle:

```
./gradlew bundleRelease
```

Saída: `app/build/outputs/bundle/release/app-release.aab`. O mapping do R8 fica em `app/build/outputs/mapping/release/mapping.txt` (pode ser enviado ao Play Console para desofuscar crashes).

Sem `keystore.properties`, o release sai sem assinatura (útil para CI); para publicar é preciso assinar.

## Dados e categoria

- **Categoria:** Ferramentas (alternativa: Players e editores de vídeo).
- **Público-alvo:** 18+ ou 13+ (não direcionado a crianças). Responda "não" para "voltado a crianças".
- **Anúncios:** não contém.
- **Classificação de conteúdo:** app utilitário, sem violência, sem conteúdo sexual, sem jogos de azar, sem conteúdo gerado por usuários compartilhado entre usuários, sem compartilhamento de localização. Resultado esperado: Livre / Todos.

## Segurança dos dados (Data safety)

| Pergunta | Resposta |
|---|---|
| O app coleta ou compartilha dados do usuário obrigatórios? | **Não** |
| Dados coletados | Nenhum |
| Dados compartilhados | Nenhum |
| Dados criptografados em trânsito | Não se aplica (sem internet) |
| Usuário pode pedir exclusão dos dados | Não se aplica; dados ficam só no aparelho e somem ao desinstalar |
| URL da política de privacidade | `<url-publica-da-politica>` |

Observação: o microfone e a tela são processados somente no aparelho e nunca saem dele, portanto não contam como "coleta" segundo a definição do Google. Confira a redação atual do formulário.

## Serviços em primeiro plano (declaração)

**mediaProjection** (`ScreenRecordService`)
> O app é um gravador de tela. O serviço em primeiro plano do tipo mediaProjection captura a tela e grava o vídeo em arquivo local enquanto o usuário usa outros apps. A gravação só começa após o usuário aceitar o diálogo de captura do sistema e é sempre indicada por uma notificação persistente com botão de parar. Sem o serviço, a gravação seria interrompida ao sair do app.

**microphone** (`ScreenRecordService`)
> Quando o usuário ativa o áudio do microfone, o mesmo serviço grava a voz junto com a tela. É usado apenas durante uma gravação iniciada pelo usuário.

**specialUse** (`BubbleService`)
- Subtipo declarado no manifesto: `Floating bubble that starts screen recordings from any app`
> O serviço mantém um botão flutuante sobre outros apps que permite iniciar e controlar gravações de tela de qualquer lugar do sistema. Precisa ficar ativo em segundo plano para que o botão continue visível; nenhum outro tipo de serviço em primeiro plano descreve esse caso de uso. O usuário o liga e desliga nas configurações do app, e há notificação persistente.

### Roteiro do vídeo de demonstração (Play Console pede vídeo)

1. Abrir o app e mostrar a tela inicial; ativar o botão flutuante e conceder "exibir sobre outros apps".
2. Mostrar a notificação do serviço do botão e o botão flutuante sobre a tela inicial do Android.
3. Abrir outro app (ex.: navegador) e tocar no botão flutuante para iniciar a gravação.
4. Aceitar o diálogo do sistema de captura de tela e conceder o microfone (se ativado).
5. Mostrar a notificação de gravação em andamento e o indicador de captura do sistema.
6. Navegar entre apps por alguns segundos para mostrar que a gravação continua.
7. Parar pela notificação ou pelo botão; abrir a galeria do app e reproduzir o vídeo salvo.
8. Mostrar nas configurações como desligar o botão flutuante.

Grave em português ou com legendas; envie como link do YouTube (não listado).

## Justificativas de permissões

**SYSTEM_ALERT_WINDOW (exibir sobre outros apps)**
> A funcionalidade principal do app é um botão flutuante para iniciar, pausar e parar gravações de tela enquanto o usuário está em qualquer outro app. Isso exige desenhar sobre outros apps. A permissão é concedida manualmente pelo usuário nas configurações do sistema e o botão pode ser desativado a qualquer momento.

**RECORD_AUDIO**
> Permite gravar a voz do usuário (microfone) junto com a gravação de tela, mediante opção ativada pelo usuário. O áudio é salvo apenas no aparelho e nunca é transmitido.

**POST_NOTIFICATIONS**
> Exibe a notificação obrigatória de serviço em primeiro plano durante a gravação, com controles de parar.

## Contas pessoais novas

Contas de desenvolvedor pessoais criadas recentemente podem precisar executar um **teste fechado com um número mínimo de testadores por um período mínimo** (historicamente 12 testadores por 14 dias consecutivos) antes de solicitar acesso à produção. **Confirme a regra atual no Play Console** (Painel > "Executar o teste fechado"), pois ela muda.

## Requisito de API alvo

O app usa `targetSdk = 36`, exigido para novos apps e atualizações a partir de 31/08/2026.

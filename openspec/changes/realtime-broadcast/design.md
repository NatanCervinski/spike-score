# Design

## Context

O backend já expõe todo o ciclo de pontuação (`MatchScoringService`,
`MatchService.startMatch`) retornando `MatchStateResponse` completo — é o
payload natural do push. O legado (`~/projects/spike-score-legacy`) tem o
desenho WebSocket validado: API Gateway WebSocket + lambdas `$connect`/
`$disconnect` + push via management API. Diferença decidida nesta change
(ver proposal): o registro de conexões sai do Postgres/HTTP interno e vai
para o DynamoDB, gravado diretamente pelas lambdas. Este é o primeiro código
Terraform do repo (`infra/` ainda não existe).

## Goals / Non-Goals

**Goals:**

- Espectador conectado recebe o estado completo a cada mutação de placar,
  sem recarregar, com canal desacoplado da transação de pontuação.
- Caminho de `$connect` independente do backend (sem HTTP interno, sem
  shared secret, sem tabela `ws_connections` no Postgres).
- Dev local continua funcionando sem nenhuma infra AWS (no-op + polling).
- Terraform do canal revisável em PR (`fmt`/`validate`/`plan`), pronto para
  o `apply` da fase de CI/CD.

**Non-Goals:**

- Validar o código de espectador no handshake (decisão abaixo).
- Keepalive/heartbeat próprio no protocolo (ver riscos: timeouts do API GW).
- Backend remoto do Terraform (S3 + lock) — chega na change de infra (ECS).
- Testes de carga do fan-out.

## Decisions

### 1. Registro de conexões no DynamoDB, escrito pelas lambdas

Tabela `spikescore-ws-connections`: PK `connectionId` (String), atributo
`spectatorCode` com GSI (é a chave que o backend conhece na hora do
fan-out), atributo `expiresAt` (epoch seconds) com TTL habilitado —
`now + 6h` na conexão, folga sobre o teto de 2h de duração de conexão do
API Gateway. Billing `PAY_PER_REQUEST` (volume baixíssimo, zero gestão).

- **Por quê:** registro de conexão é efêmero, alto-churn e consultado por
  chave — caso textbook de DynamoDB; elimina o endpoint `/internal/*`, o
  filtro de shared secret e a dependência do backend no handshake. É a
  resposta "escolhido, não default" para "por que não uma tabela no
  Postgres?".
- **Alternativa rejeitada (legado):** lambda → HTTP → backend → Postgres.
  Funciona, mas acopla o handshake à disponibilidade do backend, adiciona
  um salto de latência e exige gestão de secret.
- **Custo aceito:** código inválido registra conexão "órfã" que nunca
  recebe fan-out (o backend consulta o GSI pelo código real da partida) e
  expira pelo TTL. Spec registra: código inexistente ⇒ aceita, sem
  atualizações.

### 2. Fan-out com client síncrono + virtual threads (Java 25)

`MatchBroadcastService.broadcast(matchId, spectatorCode, state)`:
consulta o GSI por `spectatorCode`, serializa o `MatchStateResponse` uma
única vez e dispara um `postToConnection` por conexão em
`Executors.newVirtualThreadPerTaskExecutor()` (fire-and-forget: o método
retorna sem aguardar). `GoneException` ⇒ delete do registro; demais erros
são logados e engolidos. Bean condicionado a
`spikescore.realtime.endpoint` não-blank (mesmo padrão de `Condition`
customizada do legado — `@ConditionalOnProperty` trata valor em branco
como presente); sem endpoint, o listener vira no-op.

- **Por quê:** convenção do projeto (config.yaml: "virtual threads para
  fan-out"); tratamento de erro síncrono e legível por conexão, sem
  composição de `CompletableFuture`.
- **Alternativa considerada:** `ApiGatewayManagementApiAsyncClient`
  (escolha do legado). Também correta; trocada para honrar a convenção e
  simplificar o fluxo de erro. Client síncrono `ApiGatewayManagementApiClient`
  com `endpointOverride` (management endpoint é `https://`, não `wss://`).

### 3. Gatilho: evento de domínio pós-commit

`MatchScoringService` (scorePoint, callTimeout, undoLast) e
`MatchService.startMatch` publicam `MatchStateChanged(MatchStateResponse)`
via `ApplicationEventPublisher` ao final do método transacional.
`MatchBroadcastListener` com `@TransactionalEventListener(AFTER_COMMIT)`
recebe e delega ao `MatchBroadcastService`.

- **Por quê:** garante o requisito "sem envio antes do commit" por
  construção (rollback ⇒ evento descartado) e mantém o broadcast fora do
  caminho transacional; o service de pontuação não conhece WebSocket.
- **Alternativa rejeitada:** chamar `broadcast()` inline no service (como
  no legado) — acopla e pode disparar push de transação que sofre rollback.

### 4. Lambdas Python 3.13, portadas do legado e simplificadas

`connect`: lê `connectionId` + `queryStringParameters.spectatorCode`, grava
`{connectionId, spectatorCode, expiresAt}` na tabela (boto3), 200 aceita o
handshake; sem código ⇒ 400. `disconnect`: delete por `connectionId`,
best-effort. Sem chamada HTTP ao backend — as env vars `BACKEND_URL` e
`INTERNAL_WS_SHARED_SECRET` do legado desaparecem; entra `TABLE_NAME`.
IAM da role: `dynamodb:PutItem`/`DeleteItem` na tabela + logs básicos.

- **Por quê Python:** 30 linhas de cola; Java/SnapStart seria
  over-engineering para webhook forwarder.
- **Sem rota `$default`:** clientes nunca enviam mensagens; tráfego de
  pontuação mantém a conexão ativa (ver riscos).

### 5. Frontend: hook `useMatchWebSocket` com polling de fallback

`Watch.tsx`: estado inicial via REST existente (`getMatchByCode`) — o canal
não entrega snapshot inicial. Hook abre `WebSocket` em
`VITE_WS_URL?spectatorCode=...`; a cada mensagem, substitui o estado
(mensagens são estado completo). `onclose` ⇒ modo "reconectando":
reconnect com backoff exponencial (1s → teto 30s, com jitter) **e** polling
REST a cada 5s enquanto desconectado; ao reconectar, para o polling.
`VITE_WS_URL` ausente ⇒ modo polling permanente (dev local). Indicador de
canal no cabeçalho do placar ("Ao vivo" / "Reconectando…"), seguindo
`docs/design.md` (amarelo `--signal` = acontecendo agora).

- **Alternativa rejeitada:** SSE — unidirecional serviria, mas WebSocket +
  API Gateway é o caso canônico de portfólio já decidido no contexto.

### 6. Terraform: módulo `infra/` autocontido, state local por ora

Arquivos: `main.tf` (provider AWS ~> 6.0, backend local),
`apigateway.tf` (API WEBSOCKET, integrações AWS_PROXY payload 1.0, rotas
`$connect`/`$disconnect`, stage `prod` auto_deploy, `lambda_permission`),
`lambda.tf` (`archive_file` dos zips), `dynamodb.tf` (tabela + GSI + TTL),
`iam.tf`, `variables.tf` (`project_name`, `aws_region`), `outputs.tf`
(`client_websocket_url` wss, `management_api_endpoint` https — este vira
`spikescore.realtime.endpoint` do backend). Base copiada do legado com o
provider atualizado e o bloco de backend HTTP/secret removido.

- State remoto (S3 + lock DynamoDB) fica para a change de infra: este
  módulo será importado, não reescrito.

## Risks / Trade-offs

- [Idle timeout de 10 min e duração máxima de 2h do API Gateway WS] →
  tráfego de pontuação reseta o idle; pausas longas e o teto de 2h derrubam
  a conexão e o reconnect do frontend reestabelece — comportamento coberto
  pela spec (reconexão + polling enquanto caído).
- [Entrega fora de ordem em rajadas de pontos] → cada mensagem é o estado
  completo, então a dessincronia é transitória e se autocorrige no próximo
  evento; envelope com versão monotônica foi considerado e adiado (custo de
  contrato não compensa o ganho cosmético).
- [GSI é eventualmente consistente: conexão registrada milissegundos antes
  de um ponto pode perder aquele push] → autocorrige no próximo evento;
  aceitável para placar ao vivo.
- [Conexões órfãs de códigos inválidos] → nunca recebem fan-out e expiram
  pelo TTL de 6h; custo desprezível em PAY_PER_REQUEST.
- [Endpoint de management público] → `postToConnection` exige credenciais
  IAM da task do backend; sem credenciais não há push — nada a proteger além
  do padrão AWS.

## Migration Plan

Mudança 100% aditiva: sem endpoint configurado, backend e frontend se
comportam exatamente como hoje (no-op + polling só se `VITE_WS_URL`
existir). Rollback = não configurar as variáveis. `terraform apply` fica
para a fase de CI/CD; nesta change o módulo é validado com `fmt`/
`validate` e revisado em PR.

## Open Questions

- Nome/região definitivos dos recursos na conta AWS real (afeta apenas
  `terraform.tfvars`, não o desenho).

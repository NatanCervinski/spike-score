# Tasks

## 1. Infra Terraform do canal WebSocket

- [x] 1.1 Criar scaffold de `infra/`: `main.tf` (Terraform >= 1.17, provider
  `hashicorp/aws` ~> 6.0, backend local), `variables.tf` (`project_name`,
  `aws_region`), `outputs.tf` e `.gitignore` (state, `build/`) — verificar com
  `terraform -chdir=infra init -backend=false` concluindo sem erro
- [x] 1.2 Criar `dynamodb.tf`: tabela `spikescore-ws-connections` (PK
  `connectionId`, GSI `spectatorCode`, TTL em `expiresAt`,
  `PAY_PER_REQUEST`) — verificar com `terraform -chdir=infra validate`
- [x] 1.3 Portar lambdas `connect`/`disconnect` de
  `~/projects/spike-score-legacy/lambdas/` trocando a chamada HTTP ao backend
  por escrita/leitura direta na tabela via boto3 (env `TABLE_NAME`; sem
  `BACKEND_URL`/`INTERNAL_WS_SHARED_SECRET`), e adaptar a suíte pytest do
  legado (mock do boto3) — verificar `pytest` verde em `lambdas/`
- [x] 1.4 Criar `lambda.tf` e `iam.tf`: zips via `archive_file`, role com
  `dynamodb:PutItem`/`DeleteItem` restrito à tabela + logs básicos,
  `aws_lambda_permission` para o API Gateway — verificar
  `terraform -chdir=infra validate`
- [x] 1.5 Criar `apigateway.tf`: API WEBSOCKET, integrações AWS_PROXY
  (payload 1.0), rotas `$connect`/`$disconnect`, stage `prod` com
  auto_deploy, outputs `client_websocket_url` (wss) e
  `management_api_endpoint` (https) — verificar `terraform -chdir=infra fmt
  -check` e `validate` limpos

## 2. Backend: broadcast pós-commit

- [x] 2.1 Adicionar dependências AWS SDK v2 (`apigatewaymanagementapi`,
  `dynamodb`) ao `pom.xml` e properties `spikescore.realtime.endpoint`
  (default vazio), `.region`, `.connections-table` — verificar
  `cd backend && ./mvnw compile` sem erro
- [x] 2.2 Criar config condicional (mesmo padrão de `Condition` do legado,
  endpoint não-blank): beans `ApiGatewayManagementApiClient` (com
  `endpointOverride`) e `DynamoDbClient`; sem endpoint, nenhum bean é criado
  — verificar teste de contexto subindo sem a property e com ela em branco
- [x] 2.3 Implementar `MatchBroadcastService`: query no GSI por
  `spectatorCode`, serialização única do `MatchStateResponse`, fan-out em
  `Executors.newVirtualThreadPerTaskExecutor()` (fire-and-forget),
  `GoneException` remove o registro, demais erros logados e engolidos;
  no-op sem endpoint — verificar testes unitários com clients mockados
  cobrindo: entrega a N conexões, remoção em `GoneException`, falha genérica
  não propaga
- [x] 2.4 Criar evento `MatchStateChanged(MatchStateResponse)` + listener
  `@TransactionalEventListener(AFTER_COMMIT)` delegando ao broadcast, e
  publicar nos 4 fluxos (`scorePoint`, `callTimeout`, `undoLast`,
  `startMatch`) — verificar testes: evento entregue após commit e descartado
  em rollback (exceção no meio da transação)
- [x] 2.5 Rodar a suíte completa (`cd backend && ./mvnw test`) — verificar
  os 56 testes existentes verdes mais os novos, sem regressão

## 3. Frontend: Arquibancada em tempo real

- [ ] 3.1 Criar hook `useMatchWebSocket(spectatorCode)`: conecta em
  `VITE_WS_URL?spectatorCode=...`, entrega mensagens (estado completo) ao
  estado React, expõe `connected`, reconecta com backoff exponencial
  (1s → teto 30s, com jitter) — verificar `npm run lint` e `npm run build`
  limpos
- [ ] 3.2 Integrar na `Watch.tsx`: estado inicial via REST existente,
  atualizações pelo hook, polling REST a cada 5s enquanto desconectado ou
  sem `VITE_WS_URL` (parando ao conectar), e indicador de canal
  ("Ao vivo" / "Reconectando…") no cabeçalho do placar conforme
  `docs/design.md` — verificar `npm run build` e comportamento observado no
  dev server em modo polling
- [ ] 3.3 Documentar `VITE_WS_URL` em `.env.example` do frontend e comentar
  o modo polling — verificar que `npm run dev` sem a variável sobe em modo
  polling sem erros de console

## 4. Verificação integrada e documentação

- [ ] 4.1 E2E local: `docker compose up -d`, backend e frontend no ar;
  criar partida, iniciar, pontuar via API/cURL e observar a Arquibancada
  atualizar (modo polling local) sem recarregar — verificar checklist manual
  dos 3 papéis (criar/painel/arquibancada)
- [ ] 4.2 Atualizar `README.md` (arquitetura tempo real, `VITE_WS_URL`,
  status/roadmap) e `docs/contexto.md` (estado da sessão, decisões DynamoDB
  e pós-commit) — verificar comandos do README executando como escritos
- [ ] 4.3 Rodar `openspec validate realtime-broadcast --strict` — verificar
  validação limpa antes do archive

## Workflow follow-up

- Arquivar a change (`openspec-archive-change`) após a revisão do usuário,
  sincronizando a spec viva `realtime-broadcast`.
- `terraform apply` e o deploy real ficam para a fase de CI/CD (OIDC), fora
  desta change.

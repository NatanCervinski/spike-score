# Proposal

## Why

Hoje o espectador só vê o placar se recarregar a página — a Arquibancada faz
uma única chamada REST e o estado congela. Tempo real é o caso de uso central
do produto ("placar ao vivo") e a peça de arquitetura mais forte do portfólio:
API Gateway WebSocket + Lambda + push a partir do backend, tudo em Terraform.

## What Changes

- Novo canal WebSocket gerenciado: API Gateway WebSocket (`$connect` /
  `$disconnect`) com duas lambdas Python que registram/removem conexões
  **direto no DynamoDB** (tabela com TTL), sem endpoint interno no backend e
  sem shared secret — o desenho do legado (HTTP + `X-Internal-Secret` +
  tabela `ws_connections` no Postgres) é substituído por registro
  serverless nativo.
- Backend passa a fazer fan-out do estado da partida via
  `ApiGatewayManagementApiAsyncClient` para as conexões da partida, disparado
  por evento de domínio **após o commit** da transação de pontuação
  (`@TransactionalEventListener`), nunca bloqueando nem falhando a operação
  do árbitro. Conexões mortas (`GoneException`) são removidas do registro.
  Sem endpoint configurado (dev local), o broadcast é no-op.
- Frontend da Arquibancada conecta no WebSocket com reconnect exponencial e
  indicador de conexão; se o canal falhar ou não estiver configurado, cai
  para **polling REST** a cada poucos segundos (no legado o fallback era só
  um warning).
- Terraform novo no repo (`infra/`): API WebSocket, rotas, lambdas, tabela
  DynamoDB de conexões e permissões — primeiro módulo da fase de infra.

## Capabilities

### New Capabilities

- `realtime-broadcast`: entrega do estado da partida aos espectadores em
  tempo real — conexão de espectadores via código, registro e ciclo de vida
  das conexões, fan-out após cada mutação de placar e comportamento de
  fallback da Arquibancada.

### Modified Capabilities

(nenhuma — os endpoints de pontuação mantêm contrato e resposta; o push é
efeito colateral pós-commit)

## Impact

- **Backend**: novos `MatchBroadcastService`, listener de evento pós-commit,
  publisher nos fluxos de pontuação/início; dependência AWS SDK v2
  (`apigatewaymanagementapi`, `dynamodb`). Nenhuma mudança de API pública.
- **Frontend**: hook `useMatchWebSocket`, indicador de conexão e polling de
  fallback na página Arquibancada; `VITE_WS_URL` nova.
- **Infra**: diretório `infra/` criado (Terraform 1.17.2, provider AWS) —
  WebSocket API, 2 lambdas Python 3.13, tabela DynamoDB, IAM mínimo.
- **Legado**: `~/projects/spike-score-legacy` serve de referência para
  Terraform e lambdas; o registro de conexões via backend/Postgres **não**
  será portado.

## Non-goals

- Autenticação de espectador no WebSocket (canal é público por código, como o
  REST de acompanhamento).
- Mensagens cliente→servidor pelo canal (só `$connect`/`$disconnect`; sem
  rotas de ação).
- Infra do backend/frontend (ECS, ALB, CloudFront) e CI/CD — changes futuras.
- Observabilidade do broadcast (métricas/traces) — change de observabilidade.
- Deploy real na AWS: o Terraform fica pronto e validado (`validate`/
  `plan` local), mas `apply` depende de credenciais e fica para a fase de CI/CD.

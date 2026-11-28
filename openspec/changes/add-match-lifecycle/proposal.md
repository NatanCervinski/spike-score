# Proposal

## Why

O Spike Score precisa de um ponto de entrada: sem uma partida criada e
identificável, não existe nem administrador para pontuar nem espectador para
assistir. Esta change estabelece o núcleo do domínio — a partida com seus dois
papeis de acesso (administrador e espectador) e seu ciclo de vida de estados.

## What Changes

- Nova API REST para criar uma partida: nomes dos times (A e B) e formato
  (melhor de 3 ou melhor de 5 sets).
- Ao criar, o sistema gera dois identificadores de acesso:
  - um **PIN de administrador**, exigido em todas as operações de controle da
    partida (enviado em header);
  - um **código de espectador** curto (ex.: 8 caracteres), usado para
    acompanhar a partida sem autenticação.
- Consulta do estado da partida por id + PIN (admin) e por código de
  espectador (público).
- Listagem das partidas ativas (criadas ou em andamento).
- Transição de estado da partida: `CREATED` → `LIVE` (início), com registro de
  qual time começa sacando. Encerramento (`FINISHED`) ficará para a change de
  pontuação, que é quem determina o fim da partida.

## Capabilities

### New Capabilities

- `match-lifecycle`: ciclo de vida de uma partida — criação com times e
  formato, geração dos identificadores de acesso (PIN de admin e código de
  espectador), consulta de estado nos dois papéis, listagem de partidas
  ativas e transições de estado (`CREATED`, `LIVE`).

### Modified Capabilities

Nenhuma (projeto em início; não há specs existentes).

## Impact

- **Backend (novo)**: entidades `Match` e estado inicial, repositórios,
  endpoints REST em `/api/matches`, geração de PIN/código, validações.
- **Banco de dados**: schema inicial (PostgreSQL 19) com tabelas de partida.
- **Frontend (novo)**: telas de criação de partida e de visualização do estado
  (sem placar dinâmico ainda — sem tempo real nesta change).
- **Não afeta**: infraestrutura AWS (deploy local via Docker Compose nesta
  fase), autenticação de usuários, tempo real.

## Non-goals

- Pontuação, sets, timeouts e desfazer ação (change seguinte, `scoring`).
- Broadcast tempo real via WebSocket (change dedicada).
- Autenticação de administradores como usuários do sistema (a autorização da
  partida é o próprio PIN nesta fase; Cognito é candidato futuro, decidido em
  change própria).
- Deploy em AWS e CI/CD (fases posteriores do roadmap).

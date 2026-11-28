# Design

## Context

Greenfield: nenhum código existe ainda. A capability de ciclo de vida é a base
sobre a qual as changes de pontuação e tempo real serão construídas. Requisitos
comportamentais em `specs/match-lifecycle/spec.md`; motivação em `proposal.md`.

## Goals / Non-Goals

**Goals:**
- Backend Spring Boot 4.2 / Java 25 com a API de ciclo de vida completa e
  testada, rodando localmente com PostgreSQL 19 via Docker Compose.
- Frontend mínimo funcional (criar partida, acompanhar estado estático).
- Fundação pronta para a change de pontuação (estado da partida já persistido).

**Non-Goals:**
- Nenhuma regra de pontuação além do saque inicial (fica na change `scoring`).
- Tempo real, autenticação de usuários, infra AWS, CI/CD.

## Decisions

### D1: Maven como build do backend
Mantém a ferramenta do projeto anterior (familiaridade, `.mvnw` versionado).
Alternativa considerada: Gradle Kotlin DSL — rejeitado por não agregar nada ao
objetivo do portfólio neste momento.

### D2: PIN de administrador de 6 dígitos numéricos, armazenado como hash
- Gerado com `SecureRandom`, exibido apenas na resposta de criação.
- Armazenado como SHA-256 de `pin + pepper` global (configurado por variável de
  ambiente), nunca em texto claro — protege contra vazamento de logs/backups.
- Recebido em header `X-Match-Pin` em toda operação de controle.
- Erros: PIN ausente/incorreto → 403; partida inexistente → 404; operação em
  estado inválido → 409.
- Alternativas consideradas: PIN longo aleatório (estilo legado, 64 chars) —
  seguro sem esforço mas ruim de dictar/usar na quadra; PIN em texto claro —
  rejeitado (vazamento em logs). Trade-off do PIN curto: baixa entropia, aceito
  porque o escopo de dano é uma partida e a resposta a abuso (rate limiting)
  fica registrada como trabalho futuro.

### D3: Código de espectador de 8 caracteres sem ambiguidade
- Alfabeto alfanumérico maiúsculo sem `O/0` e `I/1`; gerado com `SecureRandom`.
- Único no banco (constraint); em colisão, regenera antes de concluir a criação.
- Público por design — quem tem o código pode ver o estado; não é segredo.
- Alternativa considerada: UUID — rejeitado por ser longo demais pra ditar de
  viva voz; códigos curtos com retry em colisão são o padrão de salas/jogos.

### D4: Flyway para migrations desde o V1
Esquema inicial versionado em `backend/src/main/resources/db/migration/`,
validado no boot (`ddl-auto: validate`). Alternativa considerada: `schema.sql`
do legado — funciona, mas não versiona evoluções nem roda de forma confiável no
CI; Flyway resolve os dois.

Tabelas do V1:
- `matches`: id, team_a_name, team_b_name, match_format, pin_hash,
  spectator_code (único), status, created_at, finished_at.
- `match_states`: match_id (PK, FK), current_set, score_a, score_b,
  sets_won_a, sets_won_b, timeouts_a, timeouts_b, serving_team — linha criada
  junto com a partida, para o estado existir desde `CREATED`.

### D5: Monólito modular em camadas
Controller (REST + validação Jakarta) → Service (regras/transações) →
Repository (Spring Data JPA). Sem divisão em módulos/microsserviços — o
domínio inteiro cabe em um processo e a fronteira de deploy (ECS Fargate) vem
na change de infra.

### D6: Frontend mínimo nesta change
Vite 8 + React 19 + TypeScript 7, com proxy de dev para o backend. Escopo: uma
tela de criação (form: times + formato → mostra PIN e código gerados) e uma
tela de acompanhamento por código (estado estático, polling não incluído).
Alternativa considerada: backend apenas, frontend só depois — rejeitado porque
a especificação do produto é a experiência de quadra; validar cedo que a API
serve as duas telas principais.

### D7: Execução local via Docker Compose
`docker-compose.yml` na raiz com Postgres 19 (único serviço nesta change;
backend sobe local com `./mvnw spring-boot:run`). Espelha a versão de produção.

## Risks / Trade-offs

- **[PIN de 6 dígitos é brute-forceável]** → mitigação imediata: hash com
  pepper; mitigação futura (change de segurança/observabilidade): rate limiting
  e lockout progressivo por partida.
- **[Código de espectador descobrivel por tentativa]** → aceito: o código dá
  acesso apenas ao estado público da partida, sem dados sensíveis.
- **[Estado da partida criado antes do início]** → aceito: simplifica `start`
  e a change de pontuação; colunas de placar nascem zeradas.

## Migration Plan

Greenfield — sem migração. Esquema criado pelo Flyway V1 no primeiro boot.
Rollback: destruir o volume do Postgres local; nenhum dado real existe.

## Open Questions

Nenhuma que mude specs, abordagem ou tasks.

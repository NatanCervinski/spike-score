# Tasks

Convenção: um commit convencional por grupo de tarefas (ex.: `feat(backend): ...`,
`feat(frontend): ...`). Requisitos em `specs/match-lifecycle/spec.md`, decisões
em `design.md`.

## 1. Scaffolding do backend

- [x] 1.1 Criar projeto Spring Boot 4.2.0 / Java 25 via Spring Initializr (Maven, deps: web, data-jpa, validation, flyway, postgresql, test; incluir Testcontainers) e verificar que `./mvnw -q compile` passa
- [x] 1.2 Criar `docker-compose.yml` na raiz com PostgreSQL 19 e `application.yml` apontando para ele, e verificar que `docker compose up -d` deixa o banco saudável (`pg_isready` responde)

## 2. Persistência: esquema e entidades

- [x] 2.1 Escrever migration Flyway V1 com as tabelas `matches` e `match_states` (colunas conforme design D4) e verificar que o backend sobe com `ddl-auto: validate` sem erros
- [ ] 2.2 Implementar entidades JPA `Match` e `MatchState` com repositórios, e verificar com teste `@DataJpaTest` (Testcontainers) que salvar e buscar uma partida com estado funciona

## 3. Geração de PIN e código de espectador

- [ ] 3.1 Implementar gerador de código de espectador (8 caracteres, alfabeto sem `O/0/I/1`, retry em colisão de constraint única) e verificar com testes unitários cobrindo formato, alfabeto e colisão
- [ ] 3.2 Implementar hash de PIN (SHA-256 de `pin + pepper` global via variável de ambiente) e verificar com testes unitários que o mesmo par gera o mesmo hash, pares diferentes geram hashes diferentes e o pepper vem do ambiente

## 4. API de ciclo de vida

- [ ] 4.1 Implementar `POST /api/matches` (cria partida + estado, gera PIN e código, retorna 201 com ambos) e verificar com testes os cenários de criação válida, nome ausente e formato inválido
- [ ] 4.2 Implementar `GET /api/matches` (apenas `CREATED`/`LIVE`, sem PIN, mais recentes primeiro) e verificar com teste contendo partidas em estados mistos
- [ ] 4.3 Implementar `GET /api/matches/{id}` com header `X-Match-Pin` e verificar com testes os casos 200, 403 (PIN inválido) e 404
- [ ] 4.4 Implementar `GET /api/matches/watch/{code}` e verificar com testes os casos 200 e 404
- [ ] 4.5 Implementar `POST /api/matches/{id}/start` e verificar com testes os cenários: início bem-sucedido (`CREATED`→`LIVE`, time A sacando), 409 em partida já `LIVE` e 403 com PIN inválido

## 5. Frontend mínimo

- [ ] 5.1 Criar projeto Vite 8 + React 19 + TypeScript 7 com proxy de dev para o backend e verificar que `npm run dev` sobe e o proxy alcança a API
- [ ] 5.2 Implementar tela de criação de partida (form com times e formato; ao criar, exibe PIN de admin e código de espectador) e verificar manualmente que o fluxo completo funciona contra o backend local
- [ ] 5.3 Implementar tela de acompanhamento por código (busca estado estático; mostra mensagem clara para código inexistente) e verificar manualmente os dois casos contra o backend local

## 6. Verificação de integração

- [ ] 6.1 Subir `docker compose` + backend e exercitar os seis endpoints com `curl` seguindo cada cenário de `specs/match-lifecycle/spec.md`, verificando que todos passam
- [ ] 6.2 Atualizar o README com as instruções de execução end-to-end (compose + backend + frontend) e verificar que um terceiro consegue rodar o sistema seguindo apenas o README

## Workflow follow-up

- Revisar a change e arquivá-la com `openspec archive` quando os requisitos de
  revisão do projeto estiverem satisfeitos.
- Verificar o resultado do archive (delta fundido em `openspec/specs/`).

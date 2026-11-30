# Spike Score

Placar de voleibol em tempo real. Um administrador controla a pontuação da
partida (pontos, sets, timeouts) autenticado por um PIN; espectadores acompanham
o placar ao vivo através de um código curto gerado na criação da partida, com
atualizações push via WebSocket.

Projeto de portfólio com foco em arquitetura: infraestrutura 100% Terraform,
deploy automático via GitHub Actions (OIDC, sem chaves de acesso) e processo de
desenvolvimento spec-driven com [OpenSpec](https://github.com/Fission-AI/OpenSpec).

## Stack

Versões latest stable verificadas em 28/11/2026:

| Tecnologia    | Versão | Nota                              |
|---------------|--------|-----------------------------------|
| Java          | 25     | última LTS (26 é non-LTS)         |
| Spring Boot   | 4.2.0  |                                   |
| React         | 19.3.1 |                                   |
| Vite          | 8.4.0  |                                   |
| TypeScript    | 7.0.2  |                                   |
| PostgreSQL    | 19     |                                   |
| Terraform     | 1.17.2 |                                   |
| Node          | >= 24  | tooling do frontend               |
| OpenSpec CLI  | 2.2.0  | `npm i -g @fission-ai/openspec`   |

Arquitetura-alvo: Spring Boot no ECS Fargate atrás de ALB, PostgreSQL para
estado, API Gateway WebSocket + Lambda para o canal tempo real dos espectadores,
frontend estático no S3/CloudFront.

## Desenvolvimento spec-driven

Todo o trabalho nasce de uma *change* no OpenSpec:

1. **Propor** — `openspec-propose`: proposta (o quê/por quê), design (como, com
   alternativas consideradas), delta de spec e lista de tarefas.
2. **Aplicar** — `openspec-apply-change`: implementar as tarefas, uma etapa lógica
   por commit.
3. **Arquivar** — `openspec-archive-change`: o delta é fundido na spec viva em
   `openspec/specs/`, e a change vai para `openspec/changes/archive/`.

Specs vivas ficam em `openspec/specs/`; mudanças em andamento em
`openspec/changes/`. O histórico do git conta a história: cada feature tem sua
proposta, seu design e seus passos de implementação rastreáveis.

## Estrutura

```
backend/    # Spring Boot 4.2 (Java 25): API REST da partida
frontend/   # React 19 + Vite 8 + TypeScript 7: telas de criar e acompanhar
infra/      # Terraform — ainda não criado (fase de infra AWS)
openspec/   # specs vivas e changes (fonte da verdade do processo)
```

## Como rodar

Pré-requisitos: JDK 25 (SDKMAN: `sdk install java 25-tem`), Docker e Node >= 24.

```bash
# 1. Banco de dados (PostgreSQL 19)
docker compose up -d

# 2. Backend (porta 8080)
cd backend && ./mvnw spring-boot:run

# 3. Frontend (porta 5173, com proxy /api -> 8080)
cd frontend && npm install && npm run dev
```

Testes do backend (Testcontainers, não precisa do compose):

```bash
cd backend && ./mvnw test
```

## Jogando uma partida

1. **Criar** — aba "Criar": informe os times e o formato. Anote o código da
   galera (para os espectadores) e o seu PIN.
2. **Controlar** — aba "Painel": entre com o id da partida e o PIN. Os botões
   pontuam, pedem tempo (2 por set) e desfazem o último lance.
3. **Assistir** — aba "Arquibancada": qualquer pessoa com o código acompanha o
   placar e o histórico de sets.

Regras oficiais (sets a 25, decisivo a 15, vantagem de 2) vivem isoladas em
`ScoringRules` e são **congeladas por partida** na criação — uma mudança de
regulamento não afeta partidas em andamento nem exige mexer no motor.

## Status e próximos passos

**Pronto:** ciclo de vida da partida (change 1) e pontuação completa com
regras isoladas e congeladas por partida (change 2). Specs vivas em
`openspec/specs/` são o contrato atual do sistema; as decisões de cada fase
ficam no `design.md` da change arquivada em `openspec/changes/archive/`.

**Próxima change:** `realtime-broadcast` — espectadores recebem o estado em
tempo real via WebSocket (API Gateway WebSocket + Lambda), com os endpoints
de pontuação como gatilho do push. Direção de design em `docs/design.md`.

**Continuando em outra sessão:** todo o contexto vive no repo — `openspec/specs/`
(comportamento), `docs/design.md` (identidade visual), `openspec/config.yaml`
(stack pinada + convenções Java 25) e os `design.md` arquivados (decisões e
alternativas rejeitadas). Rode `openspec list` e
`openspec status --change <nome>` para o estado de qualquer change.

### Roadmap restante

1. ~~Ciclo de vida da partida~~ ✅
2. ~~Motor de pontuação~~ ✅
3. Broadcast tempo real (API Gateway WebSocket + Lambda)
4. Infra Terraform (ECS, ALB, S3/CloudFront)
5. CI/CD (GitHub Actions com OIDC)
6. Observabilidade (OTel → ADOT collector → X-Ray/AMP/AMG)

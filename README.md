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
backend/    # Spring Boot (Java 21+) — ainda não criado
frontend/   # React + Vite + TypeScript — ainda não criado
infra/      # Terraform — ainda não criado
openspec/   # specs vivas e changes (fonte da verdade do processo)
```

## Roadmap

1. Ciclo de vida da partida (criação, PIN de admin, código de espectador)
2. Motor de pontuação (sets, tie-break, timeouts, desfazer)
3. Broadcast tempo real (API Gateway WebSocket + Lambda)
4. Infra Terraform (ECS, ALB, RDS, S3/CloudFront)
5. CI/CD (GitHub Actions com OIDC)

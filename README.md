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
backend/    # Spring Boot 4.2 (Java 25): API REST da partida + broadcast tempo real
frontend/   # React 19 + Vite 8 + TypeScript 7: telas de criar, controlar e assistir
infra/      # Terraform: toda a AWS (rede, RDS, ECS/ALB, CloudFront, canal WS) + bootstrap/
lambdas/    # $connect/$disconnect do canal — registram conexões no DynamoDB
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

Sem `VITE_WS_URL` a Arquibancada roda em **modo polling** (REST a cada 5s) —
nenhuma infra AWS é necessária para desenvolver. Com o canal provisionado
(`terraform -chdir=infra apply`), copie o output `client_websocket_url` para
`frontend/.env` (ver `frontend/.env.example`) e o backend passa a empurrar
cada ponto via WebSocket (`SPIKESCORE_REALTIME_ENDPOINT` = output
`management_api_endpoint`). Com o canal ligado, o backend local usa as
credenciais AWS do ambiente — com `aws login`, o módulo `signin` do SDK
(dependência do `pom.xml`) resolve a `login_session` automaticamente; em
produção serão as credenciais da task role do ECS.

Testes do backend (Testcontainers, não precisa do compose):

```bash
cd backend && ./mvnw test
```

## Produção (AWS)

Toda a infra é Terraform (`infra/`). Arquitetura:

```
browser ──HTTPS──> CloudFront ──┬─ /* ─────> S3 (frontend estático, privado via OAC)
                                └─ /api/* ─> ALB ─> ECS Fargate ─> RDS Postgres
                                    (header X-Origin-Verify)    (subnet privada)
espectador ──wss──> API Gateway WS ─> lambdas ─> DynamoDB (registro de conexões)
ECS Fargate ──postToConnection──> API Gateway WS (push do placar, task role mínima)
```

HTTPS termina na CloudFront (certificado default `*.cloudfront.net`); o ALB só
aceita tráfego vindo dela (prefix list + header verificado) e o banco vive em
subnet privada. Segredos (senha do banco, pepper do PIN) são gerados pelo
Terraform no Secrets Manager e injetados na task por referência.

### CI/CD (fluxo oficial)

O deploy é 100% via GitHub Actions (`.github/workflows/`), autenticado na AWS
por **OIDC** — nenhuma access key existe no repositório; cada job troca o token
do GitHub por credenciais temporárias de uma role de escopo mínimo:

```
pull request ──> ci.yml: gates de qualidade (backend, lambdas, frontend)
                 + terraform plan comentado no PR (só se infra/ mudou)

merge na main ─> cd.yml: gates de qualidade
                 ├─ terraform apply      (só se infra/ mudou)
                 ├─ deploy-backend       build/push :<sha> → CodeDeploy
                 │                       blue/green (health check → virada,
                 │                       5 min de bake, rollback automático)
                 └─ deploy-frontend      build → s3 sync → invalidação
```

As roles (`spikescore-ci-read` para plan, `spikescore-deploy` para
apply/deploy) e o provider OIDC vivem em `infra/github-oidc.tf`; a role de
deploy só é assumível da branch `main`. Configuração única no GitHub:
variables `AWS_REGION`, `AWS_CI_READ_ROLE_ARN` e `AWS_DEPLOY_ROLE_ARN`
(valores em `terraform output`).

O service ECS usa controller `CODE_DEPLOY` com dois target groups
(`infra/codedeploy.tf`): a versão nova sobe no green, o tráfego só vira após
o health check, e uma versão doente reverte sozinha. O Terraform mantém
apenas o template de bootstrap da task definition — as revisões seguintes
são registradas pelo pipeline (a imagem em produção é sempre `:<sha do
commit>`).

### Deploy manual (contingência e bootstrap)

Os passos abaixo são o bootstrap de um ciclo destroy/apply (inclui o apply
que cria o provider OIDC e as roles do pipeline — o ovo antes da galinha) e
o plano B se o pipeline estiver indisponível:

```bash
# 0. uma única vez: bucket do estado remoto (state local próprio)
terraform -chdir=infra/bootstrap apply

# 1. repositório da imagem
terraform -chdir=infra apply -target=aws_ecr_repository.backend \
  -target=aws_ecr_lifecycle_policy.backend

# 2. build + push da imagem (tag = sha do commit)
ECR=$(terraform -chdir=infra output -raw ecr_repository_url)
SHA=$(git rev-parse --short HEAD)
aws ecr get-login-password --region us-east-1 | \
  docker login --username AWS --password-stdin "$ECR"
docker build --platform linux/amd64 -t "$ECR:$SHA" backend/
docker push "$ECR:$SHA"

# 3. toda a infra apontando para a tag (rede, RDS, ECS, ALB, CloudFront, canal WS)
terraform -chdir=infra apply -var backend_image_tag="$SHA"

# 4. frontend (build com a URL do canal; API é same-origin via /api/*)
echo "VITE_WS_URL=$(terraform -chdir=infra output -raw client_websocket_url)" \
  > frontend/.env.production
npm --prefix frontend run build
aws s3 sync frontend/dist "s3://$(terraform -chdir=infra output -raw frontend_bucket)"
aws cloudfront create-invalidation \
  --distribution-id "$(terraform -chdir=infra output -raw cloudfront_distribution_id)" \
  --paths "/*"

# URL pública do sistema:
terraform -chdir=infra output -raw cloudfront_domain_name
```

### Custo e modo demo

Ligado 24/7: **~US$ 60–85/mês** (NAT Gateway ~US$ 33 e ALB ~US$ 18 dominam;
RDS `db.t4g.micro` no free tier por 12 meses; resto em centavos). Para uso em
demonstrações: `terraform -chdir=infra destroy` ao final de cada sessão —
os comandos acima recriam tudo em ~15 minutos. O bucket de state
(`infra/bootstrap`) fica de pé entre ciclos.

## Jogando uma partida

1. **Criar** — aba "Criar": informe os times e o formato. Anote o código da
   galera (para os espectadores) e o seu PIN.
2. **Controlar** — aba "Painel": entre com o id da partida e o PIN. Os botões
   pontuam, pedem tempo (2 por set) e desfazem o último lance.
3. **Assistir** — aba "Arquibancada": qualquer pessoa com o código acompanha o
   placar e o histórico de sets em tempo real (WebSocket com fallback
   automático para polling se o canal cair).

Regras oficiais (sets a 25, decisivo a 15, vantagem de 2) vivem isoladas em
`ScoringRules` e são **congeladas por partida** na criação — uma mudança de
regulamento não afeta partidas em andamento nem exige mexer no motor.

## Status e próximos passos

**Pronto:** ciclo de vida da partida (change 1), pontuação completa com
regras isoladas e congeladas por partida (change 2), broadcast em tempo real
(change 3), **infraestrutura de produção na AWS** (change 4) e **CI/CD com
OIDC e blue/green** (change 5) — pipeline no GitHub Actions sem chaves de
acesso, plan comentado em PR, apply condicionado a mudança de infra e deploy
do backend sem indisponibilidade via CodeDeploy. Ver seção "Produção (AWS)"
para arquitetura e deploy.
Specs vivas em `openspec/specs/` são o contrato atual do sistema; as decisões
de cada fase ficam no `design.md` da change arquivada em
`openspec/changes/archive/`.

**Próxima change:** Observabilidade — Spring Actuator + Micrometer OTLP →
ADOT collector sidecar → X-Ray (traces) + AMP (métricas) + CloudWatch (logs)
+ AMG (visualização), com métricas de negócio (matches_created_total,
broadcast_duration) como diferencial.

**Continuando em outra sessão:** todo o contexto vive no repo — `openspec/specs/`
(comportamento), `docs/design.md` (identidade visual), `openspec/config.yaml`
(stack pinada + convenções Java 25) e os `design.md` arquivados (decisões e
alternativas rejeitadas). Rode `openspec list` e
`openspec status --change <nome>` para o estado de qualquer change.

### Roadmap restante

1. ~~Ciclo de vida da partida~~ ✅
2. ~~Motor de pontuação~~ ✅
3. ~~Broadcast tempo real (API Gateway WebSocket + Lambda + DynamoDB)~~ ✅
4. ~~Infra Terraform (ECS, ALB, RDS, S3/CloudFront, estado remoto)~~ ✅
5. ~~CI/CD (GitHub Actions com OIDC)~~ ✅
6. Observabilidade (OTel → ADOT collector → X-Ray/AMP/AMG)

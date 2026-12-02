# Contexto do projeto — visão, origem e destino

Leia isto antes de qualquer outra coisa. Resume o que uma sessão anterior
construiu e para onde o projeto quer chegar.

## Por que este projeto existe

Portfólio com **duplo foco**: (1) arquitetura em AWS provisionada 100% em
Terraform com deploy automático (GitHub Actions + OIDC); (2) processo
spec-driven com OpenSpec — o histórico de commits conta a história (proposta
→ design → tasks → implementação), o que é sinal forte em entrevista.
Cada decisão deve responder "escolhido, ou default?".

## De onde veio

Houve um projeto anterior (`~/projects/spike-score-legacy`, fora deste repo,
intocado — serve de referência, não será copiado wholesale). Dele vieram:
- O domínio validado (regras de vôlei) — já portado para o novo motor
  (`ScoringEngine`), modernizado e com as regras isoladas (change 2)
- **A arquitetura de tempo real** — a parte mais valiosa para a change 3:
  API Gateway WebSocket (`$connect`/`$disconnect`) → lambdas Python →
  registram conexões no backend via endpoint interno com shared secret
  (`X-Internal-Secret`, filtro `InternalAuthFilter`) →
  `MatchBroadcastService` faz push via SDK `apigatewaymanagementapi`,
  apagando conexões com `GoneException`. Terraform do WS já existe lá
  (`infra/` do legado) como ponto de partida.

## Para onde vai (roadmap de onde quer chegar)

1. ✅ Ciclo de vida da partida · 2. ✅ Pontuação
3. ✅ **Tempo real** (`realtime-broadcast`): implementada. WebSocket via
   API Gateway + lambdas Python, mas com **duas decisões novas** em relação
   ao legado: registro de conexões direto no **DynamoDB** pelas lambdas
   (GSI por spectatorCode, TTL 6h — sem endpoint interno nem shared secret)
   e gatilho via `@TransactionalEventListener(AFTER_COMMIT)` (rollback
   nunca vira push). Fan-out com client síncrono + virtual threads.
   Arquibancada: reconnect com backoff + fallback de polling 5s.
   Terraform do canal em `infra/` (provider aws ~> 6.0, state local por ora);
   `apply` fica para a fase de CI/CD.
4. ✅ **Infra** (Terraform): ECS Fargate + ALB, S3+CloudFront, RDS Postgres
   18, estado remoto S3 com lockfile nativo. Arquitetura e deploy manual no
   README ("Produção (AWS)"); decisões e trade-offs no design da change
   arquivada `2026-12-01-aws-deploy-infra`.
5. **CI/CD**: GitHub Actions com OIDC (sem access keys), plan no PR,
   blue/green no ECS. Insumo pronto: o deploy manual do README é a spec do
   pipeline; o service ECS já tem circuit breaker + ALB (pronto p/ CodeDeploy).
6. **Observabilidade** (discussão prévia registrada): Spring Actuator +
   Micrometer OTLP → ADOT collector sidecar → X-Ray (traces) + AMP
   (métricas) + CloudWatch (logs) + AMG (visualização). Métricas de negócio
   (matches_created_total, broadcast_duration) são o diferencial.
   Stack local: collector + Jaeger + Prometheus no compose. Frontend fora
   do tracing (decidido).

## Convenções que valem sempre

- Stack latest stable pinada: `openspec/config.yaml` (verificado em 28/11/2026)
- Java 25 moderno ao portar: virtual threads p/ fan-out, record patterns,
  sem String Templates (removida do JDK), sem previews em produção
- UI: tema claro "caderno de jogo" — regras em `docs/design.md`
- Testes: Testcontainers (postgres:19), MockMvc (Boot 4.2: `RestTestClient`
  novo tem construtor quebrado; `TestRestTemplate` virou bean opcional —
  usar `new TestRestTemplate(new RestTemplate())` + porta, ou MockMvc)
- Erros: 403 PIN · 404 não encontrado · 409 conflito de estado/cota

## Estado ao fim da sessão 4 (handoff — leia este primeiro)

**Change 5 (`cicd-pipeline`) proposta E implementada em código.** Artefatos
completos em `openspec/changes/cicd-pipeline/` (proposal, specs delta de
`deployment-pipeline` + `production-environment`, design com 6 decisões,
20 tasks). Sessão fechou com as verificações que dependem de credencial
**pendentes** (AWS session e gh token expirados; repo ainda sem remote no
GitHub): `terraform plan/apply` das mudanças, PRs de validação do ci.yml,
primeiro deploy real do cd.yml, rollback forçado (task 4.5) e E2E final.

**O que existe pronto (fmt/validate/YAML verdes):**
- `infra/github-oidc.tf`: provider OIDC do GitHub + roles `spikescore-ci-read`
  (plan em PR; sub = pull_request + main) e `spikescore-deploy` (apply+deploys;
  sub = só main). Policies escopadas por prefixo/ARN; `Resource "*"` só onde
  create não é endereçável (VPC/ALB/CloudFront) — justificado em comentário.
- `infra/codedeploy.tf` + ajustes em `alb.tf`/`ecs.tf`: TG blue (moved block,
  sem recriar) + TG green, deployment group `ECSAllAtOnce` com bake de 5 min
  e auto-rollback, service com controller `CODE_DEPLOY` (circuit breaker sai
  — exclusivo do controller ECS), `ignore_changes = [task_definition]`.
- `.github/workflows/`: `qualidade.yml` (reusável via workflow_call — gates
  backend/lambdas/frontend), `ci.yml` (PR: gates + plan comentado via
  github-script, comentário único com marcador), `cd.yml` (main: gates →
  apply se infra/ mudou → deploy-backend blue/green + deploy-frontend).

**Decisões novas (porquê no design da change):**
- Dois workflows com `needs:` em vez de path filter nativo — o filtro nativo
  vale para o workflow inteiro e quebraria o gate "qualidade antes de deploy"
- CodeDeploy `ECSAllAtOnce` — ECS não tem canary/linear (só Lambda/EC2)
- Terraform mantém só o template de bootstrap da task definition; o CI
  registra as revisões (mata o drift do `backend_image_tag` a cada deploy)
- `github_repository` default `NatanCervinski/spike-score` em
  `infra/github-oidc.tf` — confirmar no primeiro apply

**Para retomar (ordem):** 1) `aws login` + `gh auth login`; 2) criar repo no
GitHub e dar push (o OIDC trust depende do nome exato); 3) `terraform -chdir=infra
plan/apply` local (bootstrap das roles — último apply manual); 4) configurar
variables no GitHub (`AWS_REGION`, `AWS_CI_READ_ROLE_ARN`, `AWS_DEPLOY_ROLE_ARN`
— valores em `terraform output`); 5) seguir tasks 2.4 em diante (PRs de
validação, merge, deploy real, rollback forçado, E2E).

## Estado ao fim da sessão 3

**Change 4 (`aws-deploy-infra`) implementada E arquivada** — spec viva
`production-environment` sincronizada (4 specs vivas no total). Sistema
completo na AWS, E2E de produção verificado item a item: site HTTPS 200,
HTTP→301, `/api/*` same-origin via CloudFront (zero CORS), criar/iniciar/
pontuar via domínio público, push wss recebido por cliente real (registro
no DynamoDB → task role → postToConnection), redeploy da task sem perder
partida (RDS), ALB inacessível direto (SG + header `X-Origin-Verify`:
403 sem, 200 com). 66 testes backend + 5 pytest verdes.

**Estado da AWS ao fechar a sessão:** infra DE PÉ em us-east-1, URL pública
`https://d247spt8l0ovkt.cloudfront.net` (URL e id do canal WS **mudam a cada
ciclo destroy/apply** — sempre ler de `terraform -chdir=infra output`, nunca
hardcodar). Se foi destruída: re-apply em ~15 min seguindo o deploy manual do
README (bootstrap já existe; bucket de state `spikescore-tfstate-184892497185`
fica de pé entre ciclos). Custos ligado 24/7: ~US$ 60–85/mês (NAT + ALB).

**Decisões novas (com porquê no design da change arquivada):**
- Lock do state: **lockfile nativo do S3** (`use_lockfile`) — substitui o
  "DynamoDB lock" que estava previsto aqui (GA desde TF 1.10, uma tabela a menos)
- **RDS em Postgres 18** (19 indisponível no RDS em 30/11/2026; subir =
  trocar `db_engine_version` em `infra/rds.tf` quando o RDS suportar)
- Secrets com `recovery_window_in_days = 0` — o destroy padrão agenda
  deleção por 7 dias e o re-apply FALHA ("already scheduled for deletion");
  foi o bug real do ciclo demo
- ALB fechado em duas camadas: prefix list da CloudFront no SG + header
  `X-Origin-Verify` (valor no secret `origin_verify_header`, sensitive)
- Imagem amd64 (build local é x86); Graviton fica para o CI (change 5)

**Pegadinhas conhecidas:** `frontend/.env` e `.env.production` são gerados
por ciclo (gitignored) — regerar do output após cada apply; sessão do
`aws login` expira em 12h no meio de trabalhos longos (a change 5 elimina
isso via OIDC); `terraform output` lê o state, então outputs novos só
aparecem depois de um apply.

**Próxima sessão → change 5 (CI/CD):** propor com `openspec-propose`.
Insumos: os comandos manuais do README ("Deploy manual") são a especificação
do pipeline — cada passo vira job. Decisões a tomar na proposta: OIDC
provider + role (sem access keys), `plan` comentado em PR, apply em merge na
main, deploy do backend (build/push/`update-service`) e do frontend
(build/sync/invalidação), e blue/green no ECS via CodeDeploy (o service já
nasceu pronto: circuit breaker + ALB). Ferramentas locais: Terraform 1.17.2
em `~/.local/bin`, AWS CLI 2.38 com `aws login`.

## Estado ao fim da sessão 2

66 testes backend verdes (56 + 10 novos do canal), 5 testes pytest das
lambdas, lint/build do frontend limpos, `terraform fmt/validate` limpos.
Change `realtime-broadcast` implementada (grupos: infra → backend →
frontend → E2E/docs), aguardando archive. E2E local dos 3 papéis verificado
via API (modo polling — WebSocket real só após `terraform apply`).
Terraform 1.17.2 instalado em `~/.local/bin` nesta sessão.

**Validado na AWS real (mesma sessão):** canal aplicado em us-east-1,
push ponta a ponta funcionando (ponto no Painel → Arquibancada vira sem
recarregar). Fix necessário: módulo `signin` do AWS SDK no `pom.xml` — sem
ele o SDK Java não resolve a `login_session` do `aws login` (só a CLI
entendia; erro "signin service module must be on the class path"). Em
produção (ECS) as credenciais virão da task role, sem essa dependência de
credencial local. Infra segue de pé na conta para demonstração; state local
em `infra/terraform.tfstate`; `terraform -chdir=infra destroy` desfaz tudo.

## Estado ao fim da sessão 1

56 testes verdes, changes 1 e 2 arquivadas com specs vivas sincronizadas,
árvore limpa. Duas revisões do usuário já incorporadas: painel autentica por
código+PIN (id nunca era exibido) e botão "Iniciar partida" no painel.

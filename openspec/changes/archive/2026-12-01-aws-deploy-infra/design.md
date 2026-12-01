# Design

## Context

O `infra/` atual tem um único módulo root (canal WS: API Gateway + lambdas +
DynamoDB) com state local já aplicado em us-east-1. O backend roda via
`mvnw spring-boot:run` (não existe Dockerfile) e usa `application.yml` com
datasource localhost; o frontend usa caminhos relativos `/api/...` (proxy do
Vite em dev) e recebe `VITE_WS_URL` em build. O canal WS já funciona em
produção com o backend local — esta change move backend, banco e frontend
para a AWS e profissionaliza o state. Ver proposal.md para motivação.

## Goals / Non-Goals

**Goals:**

- URL HTTPS pública servindo frontend + API na mesma origem.
- Backend em ECS Fargate com health check, segredos por referência e task
  role mínima; banco RDS privado; estado Terraform remoto com lock.
- Deploy manual reproduzível e documentado (imagem + frontend), pronto para
  ser automatizado pela change 5 sem reescrita.

**Non-Goals:**

- Blue/green, autoscaling, multi-AZ, domínio próprio, WAF, observabilidade
  (changes 5 e 6). HA é demo-grade por decisão: 1 task, 1 NAT, single-AZ.

## Decisions

### 1. Estado remoto: bootstrap + S3 com lockfile nativo

`infra/bootstrap/` (módulo separado, state local próprio, 1 recurso + bucket
policy): cria `spikescore-tfstate-<account_id>` com versionamento, encryption
e bloqueio total de acesso público. O módulo root ganha
`backend "s3" { use_lockfile = true }` e migra com
`terraform init -migrate-state`.

- **Por quê lockfile e não DynamoDB:** o backend S3 tem locking nativo desde
  o Terraform 1.10 (GA); é a recomendação atual da HashiCorp e elimina uma
  tabela. **Substitui a decisão anterior** ("S3+DynamoDB lock" do
  contexto.md, anterior ao GA) — registrado aqui e no contexto ao fim.
- **Alternativa rejeitada:** state em backend `local` commitado — vaza
  dados sensíveis e inviabiliza CI.

### 2. Rede: VPC 10.0.0.0/16, 2 AZs, 1 NAT Gateway

Subnets públicas 10.0.0.0/20+10.0.16.0/20 (ALB, NAT), privadas
10.0.32.0/20+10.0.48.0/20 (tasks, RDS). Cadeia de security groups:
`alb-sg` aceita 80 só do prefix list gerenciado
`com.amazonaws.global.cloudfront.origin-facing`; `tasks-sg` aceita 8080 só
do `alb-sg`; `rds-sg` aceita 5432 só do `tasks-sg`. Egress das tasks (ECR,
DynamoDB, API GW management, CloudWatch) sai pelo NAT.

- **Por quê NAT (escolha do usuário):** desenho de produção real; tasks sem
  IP público. **Custo aceito:** ~US$ 33/mês — o destroy pós-demo zera.
- **Alternativa rejeitada:** tasks em subnet pública com SG trancado —
  funciona e é grátis, mas enfraquece a história de segurança.
- **Alternativa futura:** VPC endpoints para ECR/DynamoDB/Secrets Manager
  (~US$ 7/endpoint/AZ) — hoje sai mais caro que 1 NAT; registrado.

### 3. Tráfego CloudFront → ALB: prefix list + header de origem verificado

O listener :80 do ALB tem regra default de **403** e só encaminha quando o
header `X-Origin-Verify` (valor aleatório gerado no Terraform, enviado pela
distribuição como custom origin header) confere.

- **Por quê os dois:** o prefix list restringe a "qualquer CloudFront"; o
  header restringe a "**nossa** distribuição" — sem ele, outra distribuição
  de terceiro poderia alcançar o ALB.
- **Trade-off registrado:** o trecho CF→ALB é HTTP (ACM exige domínio
  próprio). Mitigação: tráfego sai da AWS só depois do ALB, camada de rede
  interna da Amazon; a correção definitiva (domínio + ACM + HTTPS no origin)
  fica como evolução documentada. Browser→CF é HTTPS sempre.

### 4. CloudFront única: S3 (default) + `/api/*` (ALB)

Origem 1: bucket S3 privado via OAC. Origem 2: ALB (custom origin, header
`X-Origin-Verify`). Behavior default → S3 com cache; behavior `/api/*` →
ALB com cache desabilitado e origin request policy
`AllViewerExceptHostHeader`. Custom error response 403/404 → `/index.html`
(SPA). `redirect-to-https`, PriceClass_100.

- **Por quê:** HTTPS grátis no `*.cloudfront.net`, mesma origem para front e
  API ⇒ o backend **continua sem configuração de CORS** (`api.ts` já chama
  caminhos relativos), e o ALB some da internet.
- **Alternativa rejeitada:** ALB direto em HTTP + CORS — sem HTTPS e com
  mais config no backend.

### 5. RDS: `db.t4g.micro`, single-AZ, senha no Secrets Manager

Postgres em db subnet group privado, 20 GB gp3, backup 1 dia,
`manage_master_user_password` **desligado** em favor de senha gerada por
`random_password` e gravada num secret JSON `{username, password}` criado
pelo Terraform — assim o mesmo secret alimenta o RDS **e** é injetado na
task do ECS por chave JSON (`arn:...:secret:...::password::`).
`skip_final_snapshot = true` para o ciclo demo destruir sem órfãos
(documentado como não-produção).

- **Versão:** alvo 19 (pin do projeto); o apply verifica
  `aws rds describe-db-engine-versions` — se o RDS ainda não oferecer 19,
  cai para 18 com o skew registrado no contexto (local segue 19).
- **Alternativa rejeitada:** senha gerenciada pelo RDS
  (`manage_master_user_password`) — não dá para referenciar a chave JSON na
  task def com o mesmo controle; e Aurora — custo desproporcional.

### 6. Imagem: Dockerfile multi-stage, amd64, tag = sha do commit

Estágio 1 `maven:3.9-eclipse-temurin-25` builda o jar; estágio 2
`eclipse-temurin:25-jre` roda como usuário não-root (`.dockerignore` com
`target/`). `spring-boot-starter-actuator` entra com exposição **só** de
`health` (`management.endpoints.web.exposure.include=health`) — o ALB faz
health check em `/actuator/health`; a change 6 expande.

- **amd64 e não Graviton/arm64:** a máquina de build local é x86_64; build
  cruzado via QEMU deixaria o fluxo manual lento. Graviton (~20% mais
  barato) fica registrado como evolução — na change 5 o build vai para o CI,
  que builda multi-arch sem dor.
- ECR: 1 repositório, `scan_on_push`, lifecycle policy (manter últimas 10).

### 7. ECS Fargate: 0,5 vCPU/1 GB, rolling com circuit breaker

Service com 1 task, `deployment_circuit_breaker` com rollback automático.
Environment (não-sensível): `SPRING_DATASOURCE_URL` (host do RDS),
`AWS_REGION`, `SPIKESCORE_REALTIME_ENDPOINT` (output do canal WS — o
broadcast liga sozinho), `SPIKESCORE_CONNECTIONS_TABLE`. Secrets
(referência): `SPRING_DATASOURCE_USERNAME/PASSWORD` (chaves do secret do
RDS), `SPIKESCORE_PIN_PEPPER`. O relaxed binding do Spring mapeia as env
vars — **zero mudança de código**; o Flyway migra o banco no primeiro boot.

**Task role (mínima):** `execute-api:ManageConnections` no ARN
`.../<api-id>/prod/POST/@connections/*` + `dynamodb:Query`/`DeleteItem` na
tabela de conexões e seu GSI. Execution role: managed policy padrão +
`secretsmanager:GetSecretValue` nos 2 secrets.

### 8. Layout do módulo e deploy manual

Arquivos novos por assunto: `backend-state.tf` (backend s3), `network.tf`,
`rds.tf`, `ecr.tf`, `ecs.tf`, `alb.tf`, `cloudfront.tf`, `frontend-s3.tf`,
`secrets.tf`; `variables.tf`/`outputs.tf` estendidos. Comandos manuais
documentados no README: build+push da imagem (tag = `git rev-parse
--short HEAD`), `npm run build` com `VITE_WS_URL` + `aws s3 sync` +
invalidação. A change 5 transforma exatamente esses comandos em pipeline.

## Risks / Trade-offs

- [NAT Gateway ~US$ 33/mês ligado] → modo demo: `terraform destroy` após
  uso; VPC endpoints registrados como evolução quando houver mais egress.
- [CF→ALB em HTTP] → prefix list + header verificado; evolução documentada:
  domínio + ACM. Aceito para demo.
- [RDS sem Postgres 19 no lançamento da change] → fallback 18 verificado no
  apply, skew registrado; upgrade de versão é `apply` futuro.
- [1 task/1 NAT/single-AZ = sem HA] → decisão explícita de custo; circuit
  breaker cobre deploy ruim; multi-AZ documentado como evolução.
- [Primeiro boot do Fargate puxa imagem ~200 MB] → deploy leva ~2–3 min;
  aceitável sem autoscaling.

## Migration Plan

1. `terraform -chdir=infra/bootstrap apply` (state local do bootstrap).
2. Adicionar bloco `backend "s3"` no root → `terraform init
   -migrate-state` → `plan` deve mostrar **zero** mudanças nos recursos do
   canal WS (critério de aceite da migração).
3. Apply incremental por camada: rede → RDS/ECR → ECS/ALB → CloudFront.
4. Push da imagem, deploy do frontend, verificação E2E (spec).
5. Rollback: `terraform destroy` dos recursos novos; o state versionado no
   S3 permite recuperar versões anteriores; o canal WS permanece intacto.

## Open Questions

- Versão exata do Postgres disponível no RDS na data do apply (19 ou 18) —
  verificada no passo de apply, não muda o desenho.
- Custo real medido após 1 semana de demo (ajusta a recomendação do modo
  destroy no README).

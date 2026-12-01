# Tasks

## 1. Estado remoto do Terraform

- [x] 1.1 Criar `infra/bootstrap/` (main.tf + variables/outputs): bucket
  `spikescore-tfstate-<account_id>` com versionamento, SSE-S3 e bloqueio
  total de acesso público; state local próprio — verificar
  `terraform -chdir=infra/bootstrap init && apply` criando o bucket
- [x] 1.2 Adicionar `backend "s3"` com `use_lockfile = true` em
  `infra/backend-state.tf` e migrar com `terraform -chdir=infra init
  -migrate-state` — verificar `terraform -chdir=infra plan` com **zero**
  mudanças nos recursos do canal WS (critério de aceite da migração)

## 2. Backend containerizável

- [x] 2.1 Adicionar `spring-boot-starter-actuator` ao `pom.xml` expondo só
  `health` (`management.endpoints.web.exposure.include=health`,
  `show-details=never`) — verificar `./mvnw test` verde e
  `curl localhost:8080/actuator/health` respondendo `{"status":"UP"}` com o
  compose no ar, sem outros endpoints `/actuator/*` expostos (404)
- [x] 2.2 Criar `backend/Dockerfile` multi-stage (maven:3.9-eclipse-temurin-25
  → eclipse-temurin:25-jre, usuário não-root) e `backend/.dockerignore`
  (`target/`) — verificar `docker build` concluindo e
  `docker run --rm -p 8081:8080` com env vars do compose subindo healthy
  (`/actuator/health` responde)

## 3. Rede, banco e segredos

- [x] 3.1 Criar `infra/network.tf`: VPC 10.0.0.0/16, 2 subnets públicas + 2
  privadas (2 AZs), IGW, 1 NAT Gateway, route tables e os 3 security groups
  em cadeia (ALB ← prefix list CloudFront; tasks ← ALB; RDS ← tasks) —
  verificar `terraform -chdir=infra validate` e `plan` sem erros
- [x] 3.2 Criar `infra/secrets.tf` (random_password do pepper e do banco,
  secret JSON `{username,password}`, secret do pepper) e `infra/rds.tf`
  (db.t4g.micro, subnet group privado, 20 GB gp3, backup 1 dia,
  `skip_final_snapshot`) — verificar versão do Postgres disponível
  (`aws rds describe-db-engine-versions`, 19 ou fallback 18 registrado) e
  `apply` da camada criando o banco `available`

## 4. Compute: ECR, ECS e ALB

- [x] 4.1 Criar `infra/ecr.tf` (repositório com scan_on_push + lifecycle de
  10 imagens) e publicar a primeira imagem com tag = sha curto do commit —
  verificar `aws ecr describe-images` listando a tag
- [x] 4.2 Criar `infra/alb.tf` (ALB internet-facing, TG :8080 com health
  check `/actuator/health`, listener :80 com default 403 e regra
  `X-Origin-Verify`) e `infra/ecs.tf` (cluster, task def 0,5 vCPU/1 GB com
  env + secrets por referência, service com circuit breaker, execution role
  e task role mínima `execute-api:ManageConnections` +
  `dynamodb:Query/DeleteItem` no GSI) — verificar `apply` concluído e target
  do TG `healthy` após o service subir
- [x] 4.3 Verificar API através do ALB com o header de origem (simulando a
  CloudFront) e o 403 sem ele — verificar `curl -H "X-Origin-Verify: ..."`
  retornando a listagem de partidas do RDS (Flyway migrou no boot) e
  `curl` sem header retornando 403

## 5. Frontend: S3 + CloudFront

- [ ] 5.1 Criar `infra/frontend-s3.tf` (bucket privado, bloqueio público
  total) e `infra/cloudfront.tf` (OAC, origem S3 default + origem ALB com
  header `X-Origin-Verify`, behavior `/api/*` sem cache com
  `AllViewerExceptHostHeader`, redirect-to-https, fallback SPA 403/404 →
  index.html, PriceClass_100, bucket policy só para a distribuição) —
  verificar `apply` concluído e `distribution domain` nos outputs
- [ ] 5.2 Deploy manual do frontend: `npm run build` com `VITE_WS_URL` do
  output + `aws s3 sync` + invalidação `/*` — verificar documentado e
  executado; site carrega na URL da distribuição

## 6. Verificação de produção e documentação

- [ ] 6.1 E2E em produção cobrindo os cenários da spec: site por HTTPS,
  HTTP→HTTPS, `/api/matches` pelo domínio da distribuição, criar/iniciar/
  pontuar partida, espectador recebendo push via wss (cliente de teste ou
  browser), redeploy da task sem perder a partida (force-new-deployment),
  ALB direto negado — verificar checklist executado item a item
- [ ] 6.2 Atualizar README (arquitetura de produção com diagrama em texto,
  custos ~US$ 60–85/mês e modo demo com destroy, comandos de deploy manual)
  e `docs/contexto.md` (estado da sessão, decisão lockfile substituindo
  DynamoDB lock, versão do PG no RDS) — verificar comandos do README
  executando como escritos
- [ ] 6.3 Rodar `openspec validate aws-deploy-infra --strict` — verificar
  validação limpa antes do archive

## Workflow follow-up

- Arquivar a change (`openspec-archive-change`) após a revisão do usuário,
  sincronizando a spec viva `production-environment`.
- Automação do deploy (pipeline OIDC, blue/green) fica para a change 5;
  os comandos manuais do README são a referência dela.

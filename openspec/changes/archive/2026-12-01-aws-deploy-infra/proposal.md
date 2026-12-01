# Proposal

## Why

Hoje só o canal WebSocket está na AWS — backend e frontend rodam na máquina
do desenvolvedor, e o estado do Terraform mora num arquivo local (ponto único
de falha e impossível de usar em CI). Esta change coloca o sistema inteiro no
ar com arquitetura de produção de verdade e prepara o terreno para o pipeline
de CI/CD: sem ela, "deploy" é um processo manual inexistente e o portfólio não
tem URL pública para demonstrar.

## What Changes

- **Estado remoto do Terraform**: bucket S3 com versionamento + lock nativo
  (`use_lockfile`, Terraform 1.10+) — substitui a decisão anterior de
  DynamoDB lock registrada no contexto (um recurso a menos, recomendação
  atual da HashiCorp). Migração via `init -migrate-state` absorvendo os
  recursos do canal WS já aplicados. Módulo `infra/bootstrap/` cria o bucket
  (state local próprio, um recurso).
- **Rede**: VPC própria, subnets públicas (ALB) e privadas em 2 AZs (tasks,
  RDS), NAT Gateway para egress das tasks, security groups em cadeia
  (internet → CloudFront/ALB → tasks :8080 → RDS :5432).
- **Banco**: RDS PostgreSQL `db.t4g.micro` single-AZ em subnet privada, senha
  mestra gerenciada pelo RDS no Secrets Manager, acesso só do security group
  das tasks.
- **Backend containerizado**: Dockerfile multi-stage (Maven → JRE 25), Spring
  Actuator expondo apenas `/actuator/health`, repositório ECR, imagem
  publicada manualmente nesta fase.
- **Compute**: ECS Fargate (0,5 vCPU/1 GB) + ALB interno-para-CloudFront;
  segredos (senha do banco, pepper do PIN) injetados por referência do
  Secrets Manager; task role mínima: `execute-api:ManageConnections` na API
  WS + `dynamodb:Query/DeleteItem` na tabela de conexões.
- **Frontend**: bucket S3 privado + distribuição CloudFront única com OAC —
  serve o site e roteia `/api/*` para o ALB (HTTPS grátis no domínio
  `*.cloudfront.net`, mesmo domínio para front e API ⇒ zero CORS, ALB
  acessível apenas pelo CloudFront).

## Capabilities

### New Capabilities

- `production-environment`: o sistema acessível publicamente na AWS via
  HTTPS — frontend e API no mesmo domínio, estado persistido em RDS, canal
  em tempo real funcional, segredos fora do código e health check do
  backend monitorado pelo load balancer.

### Modified Capabilities

(nenhuma — comportamento funcional da partida e do tempo real não muda;
muda onde e como o sistema roda)

## Impact

- **Backend**: +`spring-boot-starter-actuator` (só health exposto),
  Dockerfile e `.dockerignore` novos; datasource/pepper/endpoint por
  variáveis de ambiente (relaxed binding do Spring — sem mudança de código).
- **Frontend**: nenhuma mudança de código — `api.ts` já usa caminhos
  relativos `/api/...`, que a CloudFront roteia; build de produção recebe
  `VITE_WS_URL` do output do Terraform.
- **Infra**: `infra/` ganha ~8 arquivos (network, rds, ecr, ecs, alb,
  cloudfront, s3, secrets) + `infra/bootstrap/`; state migra para S3.
- **Custos** (documentados no design): ~US$ 60–85/mês ligado 24/7 (NAT e ALB
  dominam); modo demo = `destroy` após uso.

## Non-goals

- CI/CD (GitHub Actions, OIDC, plan em PR) e blue/green com CodeDeploy —
  change 5; aqui o deploy de imagem e frontend é manual e documentado.
- Observabilidade (OTel/ADOT/X-Ray/AMP, dashboards) — change 6.
- Domínio próprio + ACM, WAF, autoscaling, RDS multi-AZ — over-engineering
  para o objetivo; registrados como evolução no design.
- Ambientes múltiplos (staging/prod) — um único ambiente nesta fase.

# Proposal

## Why

Hoje todo deploy é manual: os comandos do README ("Deploy manual") exigem
credencial local (`aws login`, que expira em 12h), execução passo a passo e
não têm gate de qualidade — um merge pode quebrar produção sem que nenhum
teste rode. Como projeto de portfólio, o CI/CD com OIDC e blue/green é
justamente o sinal mais forte que falta; como sistema, é o que torna o
deploy repetível, auditável e sem chaves de acesso de longa duração.

## What Changes

- **Autenticação OIDC**: provider OIDC do GitHub + role IAM dedicada no
  Terraform, assumida pelos workflows via `sts:AssumeRoleWithWebIdentity`.
  Nenhuma access key de longa duração em secrets do GitHub. A role separa
  permissões de leitura (plan em PR) das de escrita (apply/deploy na main).
- **Gate de qualidade**: workflow roda em todo PR e push na main — testes do
  backend (`./mvnw test`, Testcontainers), pytest das lambdas, lint + build
  do frontend. Nada faz deploy sem passar.
- **Plan em PR**: quando o PR toca `infra/`, o workflow roda
  `terraform plan` e comenta o resultado no PR (sem apply).
- **Apply condicional**: merge na main que altera `infra/` dispara
  `terraform apply` automático; merges que não tocam `infra/` não pagam o
  custo de um apply.
- **Deploy do backend**: build da imagem (tag = sha do commit), push no ECR
  e deploy **blue/green via CodeDeploy** — o Terraform ganha CodeDeploy
  application/deployment group, segundo target group no ALB e controller
  `CODE_DEPLOY` no service ECS (hoje rolling, com circuit breaker).
- **Deploy do frontend**: build com a URL do canal WS, `s3 sync` do `dist/`
  e invalidação da CloudFront.
- **README**: seção "Deploy manual" vira referência histórica; o fluxo
  oficial passa a ser o pipeline.

**Fora de escopo (non-goals):**
- Ambientes de staging/preview — uma única conta e ambiente de produção.
- Deploy do canal WebSocket (lambdas) pelo pipeline — já é Terraform puro,
  coberto pelo apply condicional.
- Imagem ARM/Graviton — build segue amd64; migrar runner é otimização futura.
- Observabilidade do pipeline (change 6 cuida de observabilidade do sistema).
- Destroy/apply de ciclo demo continua manual (decisão de custo, não de CI).

## Capabilities

### New Capabilities

- `deployment-pipeline`: comportamento do pipeline de CI/CD — autenticação
  OIDC sem chaves estáticas, gates de qualidade, plan comentado em PR, apply
  condicionado a mudança de infra, e deploys automatizados de backend
  (blue/green) e frontend a cada merge na main.

### Modified Capabilities

- `production-environment`: passa a exigir que atualizações do backend em
  produção ocorram sem indisponibilidade (deploy blue/green com validação de
  saúde antes do corte de tráfego), requisito que o rolling deploy atual não
  garante contratualmente.

## Impact

- **Infra (`infra/`)**: novos recursos — OIDC provider, roles IAM (plan/apply),
  CodeDeploy app + deployment group, segundo target group, ajuste do service
  ECS para controller `CODE_DEPLOY`.
- **CI (`.github/workflows/`)**: diretório novo — workflows de qualidade,
  plan, apply e deploy.
- **Backend/frontend**: nenhuma mudança de código; apenas empacotamento
  (task definition revisada pelo deploy, `.env.production` gerado no job).
- **Segurança**: elimina dependência de credencial local de 12h; permissões
  de CI com escopo mínimo por função (plan read-only vs. deploy).
- **Custo**: segundo target group é gratuito; tasks blue/green dobram
  temporariamente durante o deploy (centavos); CodeDeploy sem custo por si.

# Design

## Context

Hoje o deploy é 100% manual (README, "Deploy manual"): credencial local via
`aws login` (expira em 12h), `terraform apply -var backend_image_tag=<sha>`,
`docker build/push`, `s3 sync` + invalidação. O service ECS
(`infra/ecs.tf`) usa controller rolling (ECS) com circuit breaker e um único
target group (`infra/alb.tf`). Estado remoto em S3 com lockfile
(`infra/backend-state.tf`). Não existe `.github/`. Motivação: ver
`proposal.md`.

## Goals / Non-Goals

**Goals:**
- Autenticação OIDC com roles de menor privilégio, provisionadas no Terraform.
- Pipeline em dois workflows: PR (qualidade + plan) e main (qualidade →
  apply condicional → deploy backend blue/green + deploy frontend).
- Deploy blue/green do backend via CodeDeploy com rollback automático.
- Eliminar drift entre Terraform e as revisões de task definition criadas pelo CI.

**Non-Goals:**
- Staging/preview, deploy ARM/Graviton, observabilidade do pipeline,
  automação do ciclo destroy/apply de demo (segue manual).
- Migração do ALB para HTTPS próprio (evolução registrada em `alb.tf`).

## Decisions

### D1 — OIDC: um provider, duas roles com trust por contexto do GitHub

`aws_iam_openid_connect_provider` para `token.actions.githubusercontent.com`
+ duas roles assumíveis apenas pelo repositório do projeto (variável nova
`github_repository`, formato `org/repo`). **Ajuste descoberto na
implementação:** desde 2025 o GitHub emite o `sub` no formato imutável
`repo:<owner>@<ownerId>/<repo>@<repoId>:<contexto>` — a trust usa esse
formato (variáveis `github_owner_id`/`github_repository_id`), que é imune a
renomeação e recriação do repositório:

- **`spikescore-ci-read`** (plan em PR): trust com
  `sub = repo:<org>/<repo>:pull_request` e `:ref:refs/heads/main`. Política:
  leitura ampla (describe/list/get), acesso de leitura ao bucket de state.
- **`spikescore-deploy`** (apply + deploys, só na main): trust apenas com
  `sub = repo:<org>/<repo>:ref:refs/heads/main`. Política: o que o
  `terraform apply` e os deploys precisam (ECR push, ECS, CodeDeploy,
  S3/CloudFront, IAM para os recursos do projeto, state read/write + lock).

*Alternativa rejeitada:* uma role única para tudo — PR de fork/branch
ganharia poder de escrita; separar leitura/escrita é o padrão de menor
privilégio e o trust por `sub` é a fronteira real.

Os ARNs das roles e a região vão em **variables** do repositório (não são
segredos); nenhum secret novo no GitHub.

### D2 — Dois workflows, jobs encadeados com `needs:` (sem actions de filtro)

- **`.github/workflows/ci.yml`** (todo PR): jobs `backend` (`./mvnw test`),
  `lambdas` (pytest), `frontend` (lint + build) em paralelo; job `plan`
  roda só se `git diff origin/main...HEAD -- infra/` tiver mudanças
  (detecção com um step de diff, sem action de terceiros) e comenta o
  resultado via `actions/github-script` (comentário único, atualizado a
  cada push).
- **`.github/workflows/cd.yml`** (push na main): mesmos gates de qualidade;
  job `apply` condicionado ao diff de `infra/` (mesma técnica); jobs
  `deploy-backend` e `deploy-frontend` com `needs` nos gates (e no `apply`
  quando ele existir — o output do job de detecção decide).

*Alternativa rejeitada:* workflows separados por path filter nativo
(`on.push.paths`) — o filtro nativo vale para o workflow inteiro, não por
job, e quebraria o encadeamento "qualidade antes de deploy" exigido pela
spec. Dois workflows com `needs:` expressam o gate diretamente.

### D3 — Blue/green: CodeDeploy com all-at-once, bake de 5 min e auto-rollback

Terraform (`infra/codedeploy.tf` novo + ajustes):

- `aws_codedeploy_app` (compute platform ECS) + `aws_codedeploy_deployment_group`
  com `deployment_config_name = "CodeDeployDefault.ECSAllAtOnce"`,
  `termination_wait_time_in_minutes = 5` (janela de bake para rollback
  manual rápido) e `auto_rollback` em falha e em stop.
- Segundo target group `spikescore-backend-green` (o original vira o "blue",
  preservado via `moved`). O listener de produção (80) aponta para o blue; o
  CodeDeploy reescreve a regra na virada. Um **segundo listener na porta
  8080** (`aws_lb_listener.test`) aponta para o green e é referenciado como
  `test_traffic_route`: a API exige rota de teste distinta da de produção, e
  sem listener/regra o ALB deixa os targets green em `unused` (sem health
  check). O SG do ALB só abre a porta 80 — a 8080 é inacessível de fora.
- `deployment_ready_option { action_on_timeout = "CONTINUE_DEPLOYMENT" }`:
  o bloco é obrigatório na API. `STOP_DEPLOYMENT` com `waitTimeInMinutes` é o
  modo manual (espera `continue-deployment` no estado `Ready` e aborta no
  fim da janela — visto na prática); `CONTINUE_DEPLOYMENT` faz a virada
  assim que o green está pronto, e o listener de teste garante a saúde.
- **`ignore_changes = [load_balancer_info]` no deployment group** (e
  `[action]` na regra de produção do listener): o CodeDeploy inverte o par
  `(produção, replacement)` no próprio deployment group e reescreve a regra a
  cada virada. Sem isso, um `terraform apply` posterior resetaria tudo para
  `blue` com o service no `green` e o deploy seguinte abortaria com
  `ELASTIC_LOAD_BALANCING_INVALID` (visto na implementação).
- Service ECS: `deployment_controller { type = "CODE_DEPLOY" }`.
  **O circuit breaker sai** — é exclusivo do controller ECS (rolling) e
  o auto-rollback do CodeDeploy assume o papel. `lifecycle.ignore_changes`
  cobre `task_definition` **e `load_balancer`**: após a virada, o service
  passa a apontar para o TG green e o ECS rejeita UpdateService de LB em
  controller CODE_DEPLOY.
- Service role do CodeDeploy: policy gerenciada `AWSCodeDeployRoleForECS`
  (ARN na raiz `arn:aws:iam::aws:policy/...`, sem o path `service-role/`).

Pipeline (`deploy-backend`): `docker build` amd64 → push `:<sha>` → nova
revisão da task definition a partir da atual (`describe` + `register`) →
`aws deploy create-deployment` com AppSpec ECS inline **em YAML, com
`Resources` como lista** (`- TargetService:`) — mapa ou JSON são rejeitados
com "not well-formed yaml". O job aguarda `aws deploy wait
deployment-successful` — falha de saúde vira rollback automático e job
vermelho.

*Alternativa rejeitada:* canary/linear — o CodeDeploy não oferece tráfego
gradual para ECS (só Lambda/EC2); all-at-once com health check + bake é o
modelo disponível e atende a spec (virada só com saúde, reversão automática).

### D4 — Terraform deixa de gerenciar revisões da task definition

Com o CI registrando revisões novas a cada deploy, o Terraform brigaría com
o estado (`backend_image_tag` ficaria eternamente defasado). Decisão:

- `aws_ecs_service.backend` ganha `lifecycle { ignore_changes = [task_definition] }`.
- A `aws_ecs_task_definition.backend` existente vira o **template de
  bootstrap** (primeiro apply após destroy, tag `latest`/inicial); o CI
  sempre registra a próxima revisão a partir dela, trocando só a imagem.
- `backend_image_tag` deixa de ser usada no fluxo normal (mantida para o
  bootstrap); o README perde o `-var backend_image_tag=` do fluxo oficial.

*Alternativa rejeitada:* `terraform apply -var backend_image_tag=<sha>` a
cada deploy (fluxo manual atual) — acopla todo deploy a um apply completo
(lento) e é o que a decisão "apply só se infra/ mudou" descartou.

### D5 — Acesso ao state pelos jobs

Jobs que precisam de outputs (`deploy-frontend` lê bucket, distribution id
e URL do canal WS) rodam `terraform init` (backend S3 já configurado) +
`terraform output`, com a role adequada. O `plan` do PR roda com
`-lock=false` (leitura; não pode travar um apply em andamento) e sem salvar
o arquivo de plan (não será aplicado).

### D6 — Bootstrap: um último apply manual

O OIDC provider e as roles nascem do Terraform — o primeiro apply desta
change é manual (credencial local), como o bootstrap do state já foi. A
partir daí, nenhuma credencial local é necessária para o dia a dia. O
README registra esse passo único junto ao bootstrap existente.

## Risks / Trade-offs

- [Role `spikescore-deploy` é poderosa (apply cria IAM/rede)] → assumível
  somente da branch `main` do repo (claim `sub`); PRs nunca a tocam; revisão
  de mudanças de workflow passa por PR como qualquer código.
- [Plan em PR pode vazar valor sensível no comentário] → outputs sensíveis
  já marcados `sensitive`; comentário publica só o resumo do plan
  (add/change/destroy + recursos), não o log completo.
- [Mudança do controller para CODE_DEPLOY em service existente] → update
  in-place suportado; feito no mesmo apply que cria TGs/CodeDeploy; tráfego
  não é interrompido (service continua servindo pelo TG blue).
- [Custo dobra as tasks durante o deploy (blue + green)] → `desired_count=1`,
  minutos por deploy: centavos. Aceito.
- [Primeiro deploy pelo CI após o apply de transição] → validar em janela
  controlada: merge trivial (README) e observar o ciclo completo
  (health check → virada → bake → terminate blue).
- [`git diff` de detecção de mudança de infra em push com force/merge
  squash] → usar `github.event.before` com fallback para diff contra
  `HEAD~1` quando o before não existir no clone.

## Migration Plan

1. Apply manual local: OIDC provider, roles, CodeDeploy, TG green, service
   com controller CODE_DEPLOY (in-place, sem downtime).
2. Configurar variables do repositório (`AWS_REGION`, ARNs das roles) —
   values saem de `terraform output`.
3. Commit dos workflows em PR: verificar gates verdes + comentário de plan.
4. Merge: observar cd.yml completo — apply pulado (sem mudança em `infra/`
   no commit de docs) ou executado, deploy blue/green com bake, frontend
   publicado.
5. Atualizar README: fluxo oficial = pipeline; "Deploy manual" vira seção de
   contingência/bootstrap.

Rollback da própria mudança: reaplicar Terraform com controller ECS +
circuit breaker (in-place) e remover workflows.

## Open Questions

- Nome exato da conta/org do GitHub para `github_repository` — definido no
  primeiro apply (variável, sem impacto no desenho).

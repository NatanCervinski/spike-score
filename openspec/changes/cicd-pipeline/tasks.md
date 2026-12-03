# Tasks

## 1. Terraform — OIDC e roles do CI

- [x] 1.1 Criar `infra/github-oidc.tf`: `aws_iam_openid_connect_provider` para `token.actions.githubusercontent.com` (audience `sts.amazonaws.com`) e variável `github_repository` (formato `org/repo`); verificar com `terraform -chdir=infra fmt -check` e `validate`
- [x] 1.2 Criar role `spikescore-ci-read` com trust restrito ao repo (`sub` = `repo:<org>/<repo>:pull_request` e `:ref:refs/heads/main`) e política de leitura (describe/list/get + `s3:GetObject` no bucket de state); verificar policy renderizada em `terraform plan`
- [x] 1.3 Criar role `spikescore-deploy` com trust somente `ref:refs/heads/main` e políticas de escrita mínimas (ECR push, ECS, CodeDeploy, S3 frontend + CloudFront invalidation, IAM/recursos do projeto para o apply, state read/write com lock); verificar em `terraform plan` que nenhuma policy usa `*` em Resource quando há ARN específico possível
- [x] 1.4 Adicionar outputs dos ARNs das duas roles em `infra/outputs.tf`; verificar com `terraform output` após apply

## 2. Terraform — Blue/green (CodeDeploy)

- [x] 2.1 Criar `aws_lb_target_group.backend_green` em `infra/alb.tf` (mesma config do blue) e renomear referências para deixar explícito que o atual é o blue; verificar `terraform plan` sem recriação do TG atual
- [x] 2.2 Criar `infra/codedeploy.tf`: `aws_codedeploy_app` (platform ECS), service role com policy `AWSCodeDeployRoleForECS` e `aws_codedeploy_deployment_group` com `CodeDeployDefault.ECSAllAtOnce`, `termination_wait_time_in_minutes = 5` e auto-rollback em falha e stop; verificar `terraform validate`
- [x] 2.3 Alterar `aws_ecs_service.backend`: `deployment_controller { type = "CODE_DEPLOY" }`, remover `deployment_circuit_breaker`, adicionar `lifecycle { ignore_changes = [task_definition] }`; verificar `terraform plan` mostra update in-place (sem destroy do service)
- [x] 2.4 Aplicar manualmente (`terraform -chdir=infra apply`) e verificar: service atualizado sem downtime (`curl` na URL pública responde 200 durante e após o apply) e deployment group visível no console/CLI (`aws deploy get-deployment-group`)

## 3. Workflow CI (pull request)

- [x] 3.1 Criar `.github/workflows/ci.yml` com gatilho `pull_request` e jobs paralelos: `backend` (setup Java 25 Temurin + `./mvnw test` com cache Maven), `lambdas` (setup Python + pytest em `lambdas/`), `frontend` (setup Node 24 + `npm ci`, lint e build); verificar abrindo um PR de teste com os três jobs verdes
- [x] 3.2 Adicionar job `mudancas` (step de `git diff origin/main...HEAD -- infra/` gravando output booleano) e job `plan` condicionado a ele: assume role `spikescore-ci-read` via `aws-actions/configure-aws-credentials` + OIDC, `terraform init` + `plan -lock=false -input=false`; verificar que PR sem mudança em `infra/` pula o job
- [ ] 3.3 Publicar resumo do plan como comentário único e atualizado no PR via `actions/github-script` (sem log completo, sem valores sensíveis); verificar em PR que toca `infra/` que o comentário aparece e é atualizado em push seguinte
- [ ] 3.4 Verificar gate negativo: PR com teste quebrado de propósito (branch descartável) fica vermelho e não recebe plan; fechar o PR sem merge

## 4. Workflow CD (push na main)

- [ ] 4.1 Criar `.github/workflows/cd.yml` (push na main) repetindo os gates de qualidade do ci.yml (reuso via jobs idênticos ou `workflow_call` — decidir na implementação e registrar no commit); verificar que push na main executa os três gates
- [ ] 4.2 Adicionar job `mudancas`/`apply`: diff via `github.event.before` (fallback `HEAD~1`), assume `spikescore-deploy`, `terraform apply -auto-approve` somente se `infra/` mudou; verificar que push sem mudança de infra pula o apply
- [ ] 4.3 Job `deploy-backend` (needs: gates + apply): build amd64, push `:<sha-curto>` no ECR, render da nova revisão da task definition (imagem nova) e `aws deploy create-deployment` com AppSpec ECS inline (container `backend`, porta 8080), aguardando `aws deploy wait deployment-successful`; verificar deploy real na main com virada blue→green observada (`aws deploy get-deployment` = Succeeded)
- [ ] 4.4 Job `deploy-frontend` (needs: gates + apply): gerar `.env.production` com `VITE_WS_URL` de `terraform output`, `npm ci && npm run build`, `aws s3 sync` para o bucket do output e invalidação `/*` da distribuição; verificar que a URL pública serve o novo build após o job
- [ ] 4.5 Verificar rollback automático: merge de branch descartável com imagem que falha no health check (ex.: porta errada) — deployment group reverte sozinho, tráfego permanece na versão anterior e o job fica vermelho

## 5. Documentação e validação E2E

- [x] 5.1 Atualizar README: pipeline como fluxo oficial (diagrama dos dois workflows), "Deploy manual" rebaixado a contingência/bootstrap com o passo único do apply manual do OIDC; verificar que cada comando citado executa como escrito
- [x] 5.2 Atualizar `docs/contexto.md` (estado da sessão, decisões novas com porquê) e a seção "Próxima change" do README; verificar coerência com o roadmap
- [ ] 5.3 E2E de produção pós-pipeline: pela URL pública, criar partida, iniciar, pontuar e receber push wss em cliente espectador real; verificar também HTTP→301 e ALB direto 403 (regressão da spec production-environment)

## Workflow follow-up

- Arquivar a change após o E2E verde (`openspec archive`), sincronizando as specs `deployment-pipeline` (nova) e `production-environment` (delta).

# Spec Delta

## Purpose

Define o contrato do pipeline de CI/CD: todo código que chega à main é
verificado por gates de qualidade, autenticado na AWS sem chaves de longa
duração (OIDC), com mudanças de infraestrutura revisadas via plan em PR e
deploys de backend e frontend automatizados a cada merge.

## ADDED Requirements

### Requirement: Autenticação na AWS via OIDC sem chaves estáticas
Os workflows SHALL autenticar na AWS exclusivamente via OIDC
(`AssumeRoleWithWebIdentity`), com roles de escopo mínimo separadas por
função (leitura para plan, escrita para apply/deploy). Credenciais de longa
duração MUST NOT existir em secrets do repositório.

#### Scenario: Workflow assume role via OIDC
- **WHEN** um workflow do GitHub Actions precisa acessar a AWS
- **THEN** ele obtém credenciais temporárias via token OIDC do GitHub, sem
  nenhuma access key armazenada no repositório

#### Scenario: Role de leitura não consegue escrever
- **WHEN** o workflow de plan em PR assume a role de leitura
- **THEN** qualquer tentativa de operação de escrita na AWS é negada

### Requirement: Gate de qualidade obrigatório antes de qualquer deploy
Todo pull request e todo push na main SHALL executar os testes do backend,
os testes das lambdas e o lint + build do frontend. Deploy MUST NOT ocorrer
se qualquer gate falhar.

#### Scenario: PR com teste quebrado não faz deploy
- **WHEN** um commit na main falha em qualquer gate de qualidade
- **THEN** os jobs de deploy não executam e o commit é marcado como falho

#### Scenario: PR verde libera merge
- **WHEN** um pull request passa em todos os gates
- **THEN** o workflow termina com sucesso e o PR pode ser mergeado

### Requirement: Plan de infraestrutura comentado em PR
Quando um pull request altera arquivos de infraestrutura, o pipeline SHALL
executar `terraform plan` e publicar o resultado como comentário no PR,
sem aplicar nenhuma mudança.

#### Scenario: PR que toca infra recebe plan comentado
- **WHEN** um pull request modifica arquivos sob `infra/`
- **THEN** o PR recebe um comentário com o resultado do `terraform plan`

#### Scenario: PR que não toca infra não roda plan
- **WHEN** um pull request não modifica nenhum arquivo sob `infra/`
- **THEN** nenhum job de plan é executado

### Requirement: Apply de infraestrutura condicionado a mudança
Um merge na main SHALL disparar `terraform apply` automático somente quando
arquivos de infraestrutura foram alterados; merges sem mudança de infra
MUST NOT pagar o custo de um apply.

#### Scenario: Merge com mudança de infra aplica
- **WHEN** um commit na main altera arquivos sob `infra/`
- **THEN** o pipeline executa `terraform apply` antes dos deploys de aplicação

#### Scenario: Merge sem mudança de infra pula apply
- **WHEN** um commit na main não altera nada sob `infra/`
- **THEN** o job de apply é pulado e os deploys de aplicação rodam direto

### Requirement: Deploy automatizado do backend com tag rastreável
Um merge verde na main SHALL construir a imagem do backend com tag igual ao
sha curto do commit, publicá-la no ECR e iniciar o deploy no ECS. A imagem
em produção MUST ser rastreável ao commit que a gerou.

#### Scenario: Merge na main publica e deploya nova imagem
- **WHEN** um commit na main passa nos gates de qualidade
- **THEN** a imagem `:<sha-do-commit>` existe no ECR e o deploy no ECS é
  iniciado com essa tag

### Requirement: Deploy automatizado do frontend
Um merge verde na main SHALL construir o frontend com a URL do canal em
tempo real do ambiente, sincronizar o resultado com o bucket e invalidar o
cache da distribuição, de modo que a nova versão seja servida sem ação manual.

#### Scenario: Merge na main publica nova versão do site
- **WHEN** um commit na main passa nos gates de qualidade
- **THEN** o conteúdo do bucket reflete o novo build e a CloudFront é
  invalidada

### Requirement: Deploy do backend sem indisponibilidade com reversão automática
O deploy do backend SHALL seguir o modelo blue/green com validação de saúde:
o tráfego MUST só ser desviado para a versão nova após ela responder
saudável, e uma falha de saúde MUST reverter o deploy para a versão anterior
sem intervenção manual.

#### Scenario: Versão nova saudável recebe o tráfego
- **WHEN** um deploy blue/green sobe a versão nova e ela responde saudável
  na janela de validação
- **THEN** o tráfego passa a ser servido pela versão nova e a antiga é
  encerrada

#### Scenario: Versão nova doente reverte sozinha
- **WHEN** a versão nova não responde saudável na janela de validação
- **THEN** o deploy é revertido e o tráfego permanece na versão anterior

# production-environment Specification

## Purpose

Define o contrato do sistema rodando em produção na AWS: acesso público via
HTTPS em domínio único, persistência em banco gerenciado inacessível da
internet, backend saudável monitorado pelo load balancer, segredos fora do
código e canal em tempo real funcional — com o estado do Terraform guardado
remotamente e protegido contra applies concorrentes.

## Requirements

### Requirement: Acesso público via HTTPS
O sistema SHALL estar acessível publicamente por uma URL HTTPS única
(distribuição CloudFront), servindo o frontend; requisições HTTP MUST ser
redirecionadas para HTTPS.

#### Scenario: Site carrega por HTTPS
- **WHEN** alguém acessa a URL pública da distribuição por HTTPS
- **THEN** o frontend do Spike Score é carregado

#### Scenario: HTTP redireciona para HTTPS
- **WHEN** alguém acessa a URL pública por HTTP
- **THEN** a resposta redireciona para a mesma URL em HTTPS

### Requirement: API no mesmo domínio do frontend
A distribuição CloudFront SHALL encaminhar requisições cujo caminho começa
com `/api/` para o backend via load balancer, de modo que frontend e API
compartilhem a mesma origem (sem necessidade de CORS entre origens). O load
balancer MUST NOT aceitar tráfego que não venha da distribuição.

#### Scenario: API responde pelo domínio da distribuição
- **WHEN** uma requisição GET é feita para `/api/matches` na URL pública da
  distribuição
- **THEN** a API responde com a listagem de partidas ativas

#### Scenario: ALB inacessível diretamente
- **WHEN** uma requisição é feita diretamente ao DNS do load balancer fora
  do caminho da distribuição
- **THEN** o acesso é negado pelo security group ou a resposta é rejeitada
  por header de origem ausente

### Requirement: Persistência em banco gerenciado privado
O estado das partidas SHALL ser persistido em PostgreSQL gerenciado (RDS) em
subnet privada, inacessível da internet; o estado MUST sobreviver a
substituição das tasks do backend (redeploy).

#### Scenario: Estado sobrevive a redeploy
- **WHEN** uma partida é criada e a task do backend é substituída por um
  novo deploy
- **THEN** a partida criada continua consultável após o deploy

#### Scenario: Banco inacessível da internet
- **WHEN** uma conexão é tentada na porta do banco a partir da internet
- **THEN** ela é bloqueada pelo security group

### Requirement: Saúde do backend monitorada pelo load balancer
O backend SHALL expor um endpoint de saúde e o load balancer MUST rotear
tráfego apenas para tasks que respondem saudáveis nesse endpoint.

#### Scenario: Health check saudável
- **WHEN** o target group verifica uma task em execução
- **THEN** o endpoint de saúde responde indicando que a aplicação está no ar
  e a task recebe tráfego

#### Scenario: Task doente sai de rotação
- **WHEN** uma task falha o health check consecutivamente
- **THEN** o load balancer para de enviar requisições a ela

### Requirement: Segredos fora do código e da infraestrutura versionada
Credenciais (senha do banco, pepper do PIN) MUST NOT aparecer em texto claro
no repositório, no estado do Terraform nem na definição da task; elas SHALL
ser gerenciadas pelo Secrets Manager e injetadas por referência.

#### Scenario: Task definition sem segredos em texto
- **WHEN** a definição da task é inspecionada
- **THEN** os campos sensíveis contêm apenas referências (ARNs) ao Secrets
  Manager, nunca valores

#### Scenario: Repositório sem segredos
- **WHEN** o repositório e os arquivos Terraform são auditados
- **THEN** nenhuma credencial de produção aparece em texto claro

### Requirement: Tempo real funcional em produção
O canal em tempo real SHALL funcionar com o backend em produção: espectador
conecta via `wss://`, o registro aparece no DynamoDB e uma mutação de placar
é entregue pela conexão sem recarregar.

#### Scenario: Ponto entregue a espectador em produção
- **WHEN** um espectador conectado ao canal acompanha uma partida e o árbitro
  registra um ponto em produção
- **THEN** o espectador recebe o estado atualizado pela conexão WebSocket

### Requirement: Estado do Terraform remoto com lock
O estado do Terraform SHALL residir em bucket S3 com versionamento e
proteção contra acesso público, usando lock nativo (lockfile) para impedir
applies concorrentes; o state local anterior MUST ser migrado sem recriar os
recursos existentes.

#### Scenario: Migração preserva recursos
- **WHEN** o estado local é migrado para o backend remoto
- **THEN** um `terraform plan` seguinte não propõe recriar nenhum recurso já
  existente do canal em tempo real

#### Scenario: Apply concorrente bloqueado
- **WHEN** um segundo `terraform apply` é iniciado enquanto outro está em
  andamento
- **THEN** o segundo é bloqueado pelo lock até o primeiro terminar

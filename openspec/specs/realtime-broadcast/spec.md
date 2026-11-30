# realtime-broadcast Specification

## Purpose

Entrega o estado da partida aos espectadores em tempo real: conexão de
espectadores via código, ciclo de vida das conexões do canal, push do placar
após cada mutação e fallback da Arquibancada quando o canal está indisponível.

## Requirements

### Requirement: Conexão de espectador ao canal em tempo real
O sistema SHALL aceitar conexões de espectadores no canal em tempo real
identificadas por código de espectador, sem exigir autenticação, e associar
cada conexão à partida daquele código. Conexão cujo código não corresponde a
nenhuma partida MUST NOT receber atualizações.

#### Scenario: Conexão com código válido
- **WHEN** um espectador conecta ao canal informando um código de espectador
  válido
- **THEN** a conexão é registrada e passa a receber as atualizações da
  partida correspondente

#### Scenario: Conexão com código inexistente
- **WHEN** um espectador conecta ao canal informando um código que não
  corresponde a nenhuma partida
- **THEN** a conexão é aceita mas nenhuma atualização lhe é entregue

### Requirement: Ciclo de vida das conexões
O sistema SHALL remover o registro de uma conexão quando o espectador se
desconecta, MUST descartar registros de conexões que falham na entrega e MUST
expirar automaticamente registros antigos, de modo que conexões mortas não
recebam tentativas de entrega indefinidamente.

#### Scenario: Desconexão remove o registro
- **WHEN** um espectador fecha a conexão com o canal
- **THEN** o registro da conexão é removido e nenhuma entrega posterior é
  tentada para ela

#### Scenario: Conexão morta é descartada na entrega
- **WHEN** uma tentativa de entrega falha porque a conexão não existe mais no
  canal
- **THEN** o registro é removido e as próximas mutações não tentam entrega a
  essa conexão

#### Scenario: Registro antigo expira sozinho
- **WHEN** um registro de conexão ultrapassa seu tempo de vida sem renovação
- **THEN** o registro expira automaticamente mesmo sem desconexão explícita

### Requirement: Push do estado após mutação do placar
Quando uma mutação de placar (início, ponto, timeout ou desfazer) é confirmada,
o sistema SHALL enviar o estado completo atualizado da partida a todas as
conexões registradas daquela partida. Cada mensagem MUST carregar o estado
completo, e não um delta, para que qualquer espectador fique consistente a
partir de uma única mensagem.

#### Scenario: Ponto propagado sem recarregar
- **WHEN** o árbitro registra um ponto em partida `LIVE` com espectadores
  conectados ao canal
- **THEN** todos os espectadores conectados recebem o novo estado completo
  sem precisar recarregar

#### Scenario: Estado inicial continua vindo da consulta
- **WHEN** um espectador abre a Arquibancada com um código válido
- **THEN** o estado inicial é obtido pela consulta REST existente e as
  atualizações seguintes chegam pelo canal em tempo real

#### Scenario: Mutação sem espectadores conectados
- **WHEN** o árbitro registra uma mutação em partida sem conexões registradas
- **THEN** a operação conclui normalmente e nenhuma entrega é tentada

### Requirement: Broadcast desacoplado da operação de pontuação
O envio em tempo real SHALL acontecer somente após a confirmação da transação
da mutação, e qualquer falha no canal (indisponibilidade, limite de envio,
conexão morta) MUST NOT alterar a resposta, o estado persistido ou o tempo de
resposta da operação do árbitro.

#### Scenario: Falha no canal não afeta o árbitro
- **WHEN** o árbitro registra um ponto e o canal de entrega falha ou está
  indisponível
- **THEN** a operação responde normalmente com o novo estado e o placar fica
  persistido

#### Scenario: Sem envio antes da confirmação
- **WHEN** uma mutação de placar é revertida antes da confirmação da transação
- **THEN** nenhuma atualização é enviada aos espectadores

### Requirement: Canal desabilitado sem configuração
Quando o endereço do canal em tempo real não está configurado, o sistema MUST
operar normalmente sem tentar nenhum envio, mantendo intacto o comportamento
dos endpoints existentes (ambiente de desenvolvimento local).

#### Scenario: Desenvolvimento local sem canal
- **WHEN** o backend opera sem endereço de canal configurado
- **THEN** todas as operações de partida e pontuação funcionam sem nenhuma
  tentativa de entrega em tempo real

### Requirement: Atualização em tempo real na Arquibancada
A Arquibancada SHALL exibir as atualizações recebidas pelo canal sem
recarregar a página e MUST indicar visualmente o estado do canal (conectado
ao vivo ou reconectando), conforme a direção de design vigente.

#### Scenario: Placar atualiza ao vivo
- **WHEN** uma atualização chega pelo canal com a Arquibancada aberta
- **THEN** o placar, o sacador, os sets e o histórico são atualizados na tela
  sem recarregar

#### Scenario: Indicador de conexão
- **WHEN** o canal está conectado ou em reconexão
- **THEN** a Arquibancada exibe o estado correspondente do canal

### Requirement: Reconexão e fallback para polling
Quando o canal cai, a Arquibancada SHALL tentar reconectar com espera
crescente limitada e, enquanto o canal estiver indisponível ou não
configurado, MUST manter o placar atualizado por consultas REST periódicas,
voltando ao canal assim que a reconexão for bem-sucedida.

#### Scenario: Queda com reconexão
- **WHEN** o canal cai com a Arquibancada aberta
- **THEN** a tela entra em modo de reconexão, tenta restabelecer o canal com
  espera crescente e retoma as atualizações em tempo real ao reconectar

#### Scenario: Canal indisponível usa polling
- **WHEN** o canal está indisponível ou não configurado
- **THEN** a Arquibancada consulta o estado via REST em intervalo periódico
  até que o canal volte a funcionar

# match-scoring Specification

## Purpose

Pontuação da partida de voleibol: registrar pontos com transições de set e
de partida conforme regras parametrizadas congeladas por partida, aplicar
timeouts com limite por set e permitir desfazer a última ação.

## Requirements

### Requirement: Registro de ponto
O sistema SHALL incrementar o placar do time informado em uma partida
`LIVE`, definir esse time como sacador e rejeitar pontuação em partida que
não esteja `LIVE`.

#### Scenario: Ponto computado
- **WHEN** o administrador registra um ponto para um time em partida `LIVE`
  com PIN válido
- **THEN** o placar do time aumenta em 1, o time passa a ser o sacador e o
  novo estado é retornado

#### Scenario: Ponto em partida não iniciada
- **WHEN** o administrador tenta registrar ponto em partida `CREATED`
- **THEN** o sistema rejeita a operação com conflito e não altera o estado

### Requirement: Encerramento de set por vantagem mínima
O sistema SHALL encerrar um set apenas quando o time líder atingir o alvo de
pontos configurado para aquele set (25 nos sets normais, 15 no set decisivo)
E tiver vantagem mínima de 2 pontos, registrando o placar final do set.

#### Scenario: Set encerrado em 25 a 23
- **WHEN** um time atinge 25 pontos com 23 do adversário
- **THEN** o set é encerrado, o placar do set é registrado no histórico e a
  contagem de sets vencidos do time aumenta

#### Scenario: 25 a 24 não encerra
- **WHEN** o placar fica 25 a 24
- **THEN** o set continua em andamento até que um time abra vantagem de 2

#### Scenario: Set decidido em 26 a 24
- **WHEN** o placar, após 25 a 24, evolui para 26 a 24
- **THEN** o set é encerrado com o placar final registrado

### Requirement: Transição entre sets
Ao encerrar um set que não decide a partida, o sistema SHALL iniciar o set
seguinte com placar zerado, timeouts zerados e registrar a troca de lado.

#### Scenario: Início do set seguinte
- **WHEN** um set é encerrado sem decidir a partida
- **THEN** o set atual avança em 1, placar e timeouts zeram e a troca de
  lado é registrada

### Requirement: Encerramento da partida
O sistema SHALL encerrar a partida quando um time atingir os sets necessários
para o formato (2 no melhor de 3, 3 no melhor de 5), transitando para
`FINISHED`, e MUST rejeitar novas pontuações ou timeouts após o encerramento.

#### Scenario: Partida encerrada
- **WHEN** um time atinge os sets necessários no formato da partida
- **THEN** a partida transita para `FINISHED` com timestamp de encerramento

#### Scenario: Pontuação após encerramento
- **WHEN** o administrador tenta registrar ponto em partida `FINISHED`
- **THEN** o sistema rejeita a operação com conflito

### Requirement: Timeout com limite por set
O sistema SHALL permitir até 2 timeouts por time em cada set, reiniciar a
contagem a cada set e rejeitar timeout de time que esgotou a cota do set
atual.

#### Scenario: Timeout registrado
- **WHEN** o administrador chama timeout de um time com cota disponível no
  set atual
- **THEN** o contador de timeouts do time no set aumenta em 1

#### Scenario: Terceiro timeout no set
- **WHEN** o administrador chama o terceiro timeout de um time no mesmo set
- **THEN** o sistema rejeita a operação sem alterar o estado

#### Scenario: Contagem reiniciada por set
- **WHEN** um novo set se inicia
- **THEN** os contadores de timeouts dos dois times zeram para aquele set

### Requirement: Desfazer última ação
O sistema SHALL permitir que o administrador desfaça a última ação válida
(ponto ou timeout), marcando o evento como desfeito e derivando o estado
novamente dos eventos ativos.

#### Scenario: Desfaz ponto
- **WHEN** o administrador desfaz logo após um ponto registrado
- **THEN** o ponto é revertido no placar e o sacador volta ao estado anterior

#### Scenario: Desfazer sem ações
- **WHEN** o administrador tenta desfazer sem ações válidas na partida
- **THEN** o sistema rejeita a operação com conflito

### Requirement: Regras congeladas por partida
O sistema SHALL registrar as regras de pontuação vigentes no momento da
criação da partida e usar essa versão em toda pontuação e recomputação da
partida, mesmo que as regras vigentes mudem depois.

#### Scenario: Partida antiga usa regras antigas
- **WHEN** uma partida criada antes de uma mudança de regras recebe novos
  pontos
- **THEN** a pontuação é computada com os parâmetros registrados na criação
  daquela partida

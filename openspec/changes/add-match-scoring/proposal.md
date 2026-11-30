# Proposal

## Why

A change 1 entregou o ciclo de vida da partida, mas o produto só existe de
verdade quando pontos, sets e timeouts entram em cena. E há uma exigência
arquitetural central: **as regras de pontuação do voleibol mudam** (a FIVB
revisa o regulamento periodicamente), então elas precisam estar isoladas do
código de execução — uma mudança de regra não pode exigir mexer no sistema
inteiro, e partidas em andamento não podem mudar de regra no meio.

## What Changes

- **Motor de pontuação puro**: registrar ponto para um time, com transições
  de set (placar zera, timeouts zeram, contagem de sets vencidos), set
  decisivo com alvo menor, vitória por vantagem mínima de 2 pontos e
  encerramento da partida ao atingir os sets necessários (status `FINISHED`).
- **Timeouts**: 2 por time por set, com contagem reiniciada a cada set;
  rejeição quando o time esgotou os timeouts do set atual.
- **Regras como dados**: parâmetros oficiais (alvo de pontos por set, alvo do
  set decisivo, vantagem mínima, timeouts por set, ponto de troca de lado no
  set decisivo) vivem em uma estrutura imutável consumida pelo motor — o
  motor não contém nenhum número de regra.
- **Congelamento de regras por partida**: a partida registra as regras
  vigentes no momento da criação e toda a partida (inclusive recomputações)
  usa essa versão.
- **Event sourcing enxuto**: cada ação gera evento de domínio; o estado é
  derivado reaplicando os eventos **pelas mesmas regras** (uma única fonte de
  verdade para a lógica de transição).
- **Desfazer ação**: o administrador pode desfazer a última ação válida
  (ponto ou timeout), marcando o evento como desfeito e recomputando o estado.
- **Troca de lado**: registrada no estado (após cada set e aos 8 pontos do
  set decisivo), sem UI de quadra nesta change.
- **Sessão de controle por código + PIN** (acréscimo pós-revisão): o painel
  localiza a partida com código de espectador + PIN — os dois valores que o
  ticket já mostra — em vez de exigir o id interno, que nunca era exibido na
  UI ao administrador.

## Capabilities

### New Capabilities

- `match-scoring`: pontuação da partida de voleibol — pontos com transições
  de set e de partida, timeouts com limite por set, desfazer ação e
  regras parametrizadas e congeladas por partida.

### Modified Capabilities

- `match-lifecycle`: nova forma de o administrador localizar a partida para
  controle — código de espectador + PIN — sem depender do id interno.

## Impact

- **Backend**: motor puro `ScoringEngine` + `ScoringRules` imutável +
  provider de regras vigentes, endpoints `POST /{id}/score`, `/{id}/timeout`,
  `/{id}/undo`, `POST /control-session`, colunas de eventos e de regras no
  banco (Flyway V2).
- **Frontend**: painel de controle do admin (pontuar, timeout, desfazer) e
  placar atualizado na arquibancada — ambos estáticos (sem tempo real).
- **Banco de dados**: tabela de eventos de domínio, snapshot de regras por
  partida, histórico de placares por set.

## Non-goals

- Broadcast tempo real via WebSocket (change dedicada; estes endpoints serão
  os gatilhos do push depois).
- UI de quadra/troca de lado visual, desafios (challenge), cartões,
  escalação e estatísticas avançadas.
- Múltiplas versões de regra simultâneas escolhíveis pelo usuário (a seleção
  de versão de regra é interna: sempre as regras vigentes, congeladas na
  criação).

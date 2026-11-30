# Design

## Context

A capability de pontuação é o domínio do produto. Requisito arquitetural do
próprio usuário: **regras de voleibol mudam** (revisões periódicas da FIVB) e
devem estar isoladas ao máximo — trocar uma regra não pode exigir mexer no
sistema inteiro. O legado (`spike-score-legacy`) é o contraexemplo: números
de regra espalhados como literais nos métodos e a lógica de transição
duplicada entre `scorePoint` e `recomputeState`.

## Goals / Non-Goals

**Goals:**
- Motor de pontuação puro (sem Spring, sem JPA, sem números de regra).
- Regras como dados imutáveis, snapshot congelado por partida.
- Estado derivado de eventos por replay usando as regras da partida (uma
  fonte de verdade para a lógica de transição).
- API de pontuação/timeout/undo com testes cobrindo os cenários da spec.

**Non-Goals:**
- Tempo real, UI de quadra, challenge, cartões, estatísticas avançadas.

## Decisions

### D1 — Regras são dados: `ScoringRules` (record imutável)
Todos os parâmetros que a FIVB pode revisar viram campos:

```java
public record ScoringRules(
    int targetPointsRegularSet,   // 25
    int targetPointsDecidingSet,  // 15
    int minimumLead,              // 2
    int timeoutsPerSet,           // 2
    int decidingSetSwitchAt,      // 8 (troca de lado no set decisivo)
    int setsToWin                 // 2 (bo3) ou 3 (bo5)
) {}
```

A engine recebe `ScoringRules` como argumento e **não contém nenhum número
de regra**. Mudança pontual de regra = alterar dados (ou o provider), com a
engine intacta. Alternativa rejeitada: manter constantes na engine (é o que
o legado faz — o acoplamento que estamos eliminando).

### D2 — Snapshot de regras congelado por partida
`matches.rules_snapshot` (JSON, com campo `version` para legibilidade e
futura evolução de schema) gravado na criação via
`ScoringRulesProvider.currentRules(format)`. Toda pontuação e recomputação da
partida usa o snapshot dela — partidas antigas nunca são afetadas por mudança
de regra. Alternativa rejeitada: versionar regras em tabela e resolver por
lookup — indireção sem ganho real aqui; o snapshot é autossuficiente.
Partidas da change 1 sem snapshot leem as regras vigentes como default.

### D3 — Event sourcing enxuto: eventos são a fonte; replay é o derivador
Cada ação gera eventos de domínio (`POINT_A`, `SET_WON_A`, `TIMEOUT_B`,
`SIDE_SWITCH`, `MATCH_END`). O estado é derivado por um **projector** que
reaplica os eventos ativos (não desfeitos) usando o snapshot de regras da
partida. `undo` marca como desfeito o **lote da última ação** — o sufixo da
sequência desde o último evento `POINT_*`/`TIMEOUT_*` (inclusive) — e
re-deriva o estado por replay; reverter só o último evento isolado quebraria
a semântica ("desfazer o ponto" não pode desfazer primeiro a troca de lado).
Alternativa rejeitada: duas implementações da lógica de transição
(motor incremental + recomputo à parte), como no legado — é exatamente a
duplicação que faz mudança de regra virar regressão.

### D4 — Tipos de evento como hierarquia selada + pattern matching
Em vez de strings concatenadas (`"POINT_" + team`) e `substring`, eventos
tipados (`sealed interface MatchEventType` com records `PointScored(Team)`,
`SetWon(Team)`, `TimeoutCalled(Team)`, `SideSwitched`, `MatchEnded`) e o
projector resolve por `switch` com record patterns — legibilidade e
exaustividade checadas pelo compilador (convenção Java 25 do projeto).

### D5 — Persistência: Flyway V2
- `match_events`: id, match_id (FK), event_type (string persistida do tipo),
  payload (JSON do detalhe, ex.: time), set_number, created_at, undone.
- `matches.rules_snapshot` JSON; `match_states`: + `sides_swapped`,
  `set_scores` (JSON dos placares por set).
O `event_type` persiste como string canônica (ex.: `POINT_A`) para estabilidade
do log; a tipagem selada atua na borda (entrada/saída da engine).

### D6 — Códigos de erro de negócio
Pin inválido → 403; partida não `LIVE` → 409; cota de timeout esgotada → 409
(conflito com o estado atual do set); sem ação para desfazer → 409; formato
inválido continua 400. (Ajuste em relação ao legado, que usava 400 para
timeout esgotado — alinhado a 409 = conflito de estado.)

### D7 — Frontend: painel do admin + placar com histórico
- **Mesa de controle**: nova seção "Painel da partida" — admin informa id +
  PIN uma vez; botões grandes de ponto A/B, timeout e desfazer, com placar,
  set atual e status refletindo o estado retornado.
- **Arquibancada**: exibe o histórico de sets ("25×23 · 15×13") além do
  placar atual, seguindo a direção de design (`docs/design.md`).
- **Entrada do painel (revisão pós-review)**: autenticação por **código de
  espectador + PIN** (endpoint de sessão de controle), não por id interno —
  o ticket mostra código e PIN, mas nunca o id, que portanto não poderia ser
  usado pelo administrador.
- **Início da partida no painel (revisão pós-review)**: botão "Iniciar
  partida" visível quando o status é `CREATED` — o endpoint existia desde a
  change 1, mas nenhuma tela o expunha, travando o admin em "Aguardando
  início" com os botões de ponto desabilitados.
Sincronização em tempo real fica para a próxima change (polling propositalmente
fora de escopo).

### D8 — Porte modernizado do legado
A suíte de testes do `ScoringEngine` do legado serve como especificação de
comportamento (portar cenários 24-24, 25-24→26-24, decisivo 15/8, timeouts,
undo), mas a estrutura é nova (D1–D4). Nada de `String` eventos nem JSON
manual com `ObjectMapper` solto — o mapper do Spring (Jackson 3) é injetado.

## Risks / Trade-offs

- **[Snapshot de regras evolui (novos campos)]** → desserialização tolerante
  (campos novos recebem default; `version` orienta); teste de compatibilidade
  incluído.
- **[Replay a cada undo é O(n)]** → volume é trivial (< 1k eventos por
  partida); sem otimização prematura.
- **[Sequencialidade de eventos por partida]** → mutações de pontuação já
  usam lock pessimista do estado (padrão do `MatchService`); eventos são
  gravados na mesma transação.

## Migration Plan

Flyway V2 roda no boot; dados existentes (partidas `CREATED`/`LIVE` da
change 1) ganham snapshot default na leitura. Sem quebra de API — endpoints
novos, nenhum modificado. Rollback: `mvn flyway:undo`-equivalente manual
(excluir tabela e colunas) — aceitável em dev.

## Open Questions

Nenhuma que mude specs, abordagem ou tasks.

# Tasks

Convenção: um commit convencional por grupo de tarefas. Requisitos em
`specs/match-scoring/spec.md`, decisões em `design.md` (isolation de regras é
o eixo: D1–D4).

## 1. Persistência: Flyway V2 e entidades de evento

- [x] 1.1 Escrever migration V2 (tabela `match_events`, colunas `rules_snapshot` em `matches`, `sides_swapped` e `set_scores` em `match_states`) e verificar que o backend sobe com `ddl-auto: validate`
- [x] 1.2 Implementar entidade `MatchEvent` e estender `Match`/`MatchState` com os novos campos, e verificar com teste `@DataJpaTest` que gravar e listar eventos por partida funciona

## 2. Regras como dados

- [x] 2.1 Implementar o record `ScoringRules` e o `ScoringRulesProvider` (regras vigentes por formato), e verificar com testes unitários puros que os parâmetros oficiais são produzidos (25/15/2/2/8, sets para vencer por formato)
- [x] 2.2 Implementar (de)serialização do snapshot com tolerância a novos campos, e verificar com teste que snapshot antigo sem campo novo desserializa com default

## 3. Motor puro e eventos tipados

- [x] 3.1 Implementar hierarquia selada `MatchEventType` com serialização para string canônica, e verificar testes unitários de ida e volta de cada tipo
- [x] 3.2 Implementar `ScoringEngine` puro (sem Spring/JPA) recebendo `ScoringRules` e produzindo eventos, e verificar com testes unitários os cenários: ponto e sacador, 25×23 encerra, 25×24 não encerra, 26×24 encerra, set decisivo a 15, troca de lado aos 8 no decisivo, vitória da partida ao atingir sets necessários, cota de 2 timeouts por set
- [x] 3.3 Implementar o projector que deriva `MatchState` reaplicando eventos ativos pelas regras do snapshot, e verificar com testes unitários que replay após `POINT_A` + `POINT_B` reproduz o estado incremental

## 4. API de pontuação

- [x] 4.1 Implementar `POST /api/matches/{id}/score` com PIN e guarda de status `LIVE`, e verificar com testes MockMvc os casos 200, 403, 409 e a transição completa de set
- [x] 4.2 Implementar `POST /api/matches/{id}/timeout` com cota por set, e verificar com testes MockMvc os casos 200, 409 na cota esgotada e reinício da contagem no set seguinte
- [x] 4.3 Implementar `POST /api/matches/{id}/undo` (marca último evento ativo como desfeito e re-deriva o estado), e verificar com testes MockMvc os casos 200 e 409 sem ações
- [x] 4.4 Verificar com teste de integração que a partida usa o snapshot congelado: criar partida, alterar o provider para regras "futuras" diferentes, pontuar e confirmar que os parâmetros antigos valem

## 5. Frontend: painel do admin e histórico de sets

- [x] 5.1 Implementar o painel de controle (entrada de id + PIN uma vez; botões de ponto A/B, timeout e desfazer com estado refletido) e verificar o fluxo manual contra o backend local
- [x] 5.2 Implementar na arquibancada a exibição do histórico de sets ("25×23 · 15×13") além do placar atual, e verificar o fluxo manual contra o backend local
- [x] 5.3 Substituir a entrada por id no painel por autenticação de código de espectador + PIN (endpoint `POST /api/matches/control-session`), após revisão: o id nunca era exibido ao administrador; verificar com testes MockMvc os casos 200, 403 e 404 e o fluxo do painel
- [x] 5.4 Expor o início da partida no painel (botão "Iniciar partida" quando `CREATED`, chamando o endpoint existente de start) e verificar o fluxo manual: criar → painel → iniciar → pontuar

## 6. Verificação de integração

- [x] 6.1 Subir compose + backend e exercitar com `curl` um jogo completo de melhor de 3 (criar, iniciar, pontos até fechar dois sets 25×23 e 25×20, timeout em cada set, um undo, fim em `FINISHED`), verificando cada cenário de `specs/match-scoring/spec.md`
- [x] 6.2 Atualizar o README com o fluxo do painel do admin e verificar que as instruções funcionam como escritas

## Workflow follow-up

- Revisar a change e arquivá-la com `openspec archive` quando os requisitos
  de revisão do projeto estiverem satisfeitos.
- Verificar o resultado do archive (delta fundido na spec viva).

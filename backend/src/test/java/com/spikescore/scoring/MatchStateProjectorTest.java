package com.spikescore.scoring;

import com.spikescore.model.MatchEvent;
import com.spikescore.model.MatchState;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MatchStateProjectorTest {

    private final MatchStateProjector projector = new MatchStateProjector(new ObjectMapper());
    private final ScoringEngine engine = new ScoringEngine();
    private final ScoringRules rules = new ScoringRulesProvider().currentRules(3);

    private final Long matchId = 1L;
    private final List<MatchEvent> events = new ArrayList<>();

    /** Fluxo real do serviço: projetar estado -> engine decidir -> persistir eventos. */
    private List<MatchEventType.Generated> act(Team team) {
        MatchState current = projector.project(matchId, events, rules);
        List<MatchEventType.Generated> generated = engine.onPoint(current, team, rules);
        for (MatchEventType.Generated g : generated) {
            events.add(new MatchEvent(matchId, g.type().code(), null, g.setNumber()));
        }
        return generated;
    }

    private MatchState current() {
        return projector.project(matchId, events, rules);
    }

    @Test
    void replayDePontosReproduzEstadoIncremental() {
        act(Team.A);
        act(Team.B);
        act(Team.A);

        MatchState state = current();
        assertThat(state.getScoreA()).isEqualTo((short) 2);
        assertThat(state.getScoreB()).isEqualTo((short) 1);
        assertThat(state.getServingTeam()).isEqualTo("A");
        assertThat(state.getCurrentSet()).isEqualTo((short) 1);
    }

    @Test
    void setCompletoAvancaComResetHistoricoETrocaDeLado() {
        // 24x23 e o ponto A que fecha 25x23
        for (int i = 0; i < 24; i++) act(Team.A);
        for (int i = 0; i < 23; i++) act(Team.B);
        act(Team.A);

        MatchState state = current();
        assertThat(state.getSetsWonA()).isEqualTo((short) 1);
        assertThat(state.getCurrentSet()).isEqualTo((short) 2);
        assertThat(state.getScoreA()).isZero();
        assertThat(state.getScoreB()).isZero();
        assertThat(state.isSidesSwapped()).isTrue();
        assertThat(state.getSetScores()).contains("\"set\":1");
        assertThat(state.getSetScores()).contains("\"scoreA\":25");
        assertThat(state.getSetScores()).contains("\"scoreB\":23");
    }

    @Test
    void decimoQuartoPontoDoDecisivoTrocaLadoSomenteUmaVez() {
        // set 1: A vence 25x23
        for (int i = 0; i < 24; i++) act(Team.A);
        for (int i = 0; i < 23; i++) act(Team.B);
        act(Team.A);
        // set 2: B vence 23x25
        for (int i = 0; i < 23; i++) act(Team.A);
        for (int i = 0; i < 24; i++) act(Team.B);
        act(Team.B);
        // set 3 (decisivo), placar 4x3 -> ponto A => 5x3, soma 8, troca de lado
        for (int i = 0; i < 4; i++) act(Team.A);
        for (int i = 0; i < 3; i++) act(Team.B);

        boolean swappedBefore = current().isSidesSwapped();
        assertThat(current().getCurrentSet()).isEqualTo((short) 3);
        act(Team.A); // soma atinge 8 no decisivo

        MatchState state = current();
        assertThat(state.getCurrentSet()).isEqualTo((short) 3);
        assertThat(state.isSidesSwapped()).isEqualTo(!swappedBefore);
    }

    @Test
    void vitoriaGeraMatchEndEPlacarCompleto() {
        // dois sets 25x0: fecha a partida (bo3)
        for (int set = 0; set < 2; set++) {
            for (int i = 0; i < 25; i++) act(Team.A);
        }

        MatchState state = current();
        assertThat(state.getSetsWonA()).isEqualTo((short) 2);
        assertThat(events.get(events.size() - 1).getEventType()).isEqualTo("MATCH_END");
    }

    @Test
    void undoReverteLoteDaUltimaAcao() {
        for (int i = 0; i < 24; i++) act(Team.A);
        for (int i = 0; i < 23; i++) act(Team.B);
        act(Team.A); // fecha o set: gera POINT + SET_WON + SIDE_SWITCH

        // undo do lote: remove o sufixo desde o último POINT_
        int lastActionStart = lastActionStart(events);
        for (int i = lastActionStart; i < events.size(); i++) {
            events.get(i).setUndone(true);
        }
        List<MatchEvent> active = events.stream().filter(e -> !e.isUndone()).toList();

        MatchState state = projector.project(matchId, active, rules);
        assertThat(state.getScoreA()).isEqualTo((short) 24);
        assertThat(state.getScoreB()).isEqualTo((short) 23);
        assertThat(state.getSetsWonA()).isZero();
        assertThat(state.getCurrentSet()).isEqualTo((short) 1);
        assertThat(state.isSidesSwapped()).isFalse();
    }

    private int lastActionStart(List<MatchEvent> all) {
        for (int i = all.size() - 1; i >= 0; i--) {
            String type = all.get(i).getEventType();
            if (type.startsWith("POINT_") || type.startsWith("TIMEOUT_")) {
                return i;
            }
        }
        return -1;
    }
}

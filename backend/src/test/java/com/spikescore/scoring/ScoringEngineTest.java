package com.spikescore.scoring;

import com.spikescore.model.MatchState;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScoringEngineTest {

    private final ScoringEngine engine = new ScoringEngine();
    private final ScoringRules rulesBo3 = new ScoringRulesProvider().currentRules(3);

    private MatchState state(int set, int scoreA, int scoreB, int setsA, int setsB) {
        MatchState s = new MatchState(1L);
        s.setCurrentSet((short) set);
        s.setScoreA((short) scoreA);
        s.setScoreB((short) scoreB);
        s.setSetsWonA((short) setsA);
        s.setSetsWonB((short) setsB);
        return s;
    }

    @Test
    void pontoGeraEventoNoSetAtual() {
        List<MatchEventType.Generated> out = engine.onPoint(state(1, 0, 0, 0, 0), Team.A, rulesBo3);

        assertThat(out).hasSize(1);
        assertThat(out.get(0).type()).isEqualTo(new MatchEventType.PointScored(Team.A));
        assertThat(out.get(0).setNumber()).isEqualTo((short) 1);
    }

    @Test
    void vinteCincoAVinteTresEncerraSetSemEncerrarPartida() {
        List<MatchEventType.Generated> out = engine.onPoint(state(1, 24, 23, 0, 0), Team.A, rulesBo3);

        assertThat(out.stream().map(MatchEventType.Generated::type)).containsExactly(
                new MatchEventType.PointScored(Team.A),
                new MatchEventType.SetWon(Team.A),
                new MatchEventType.SideSwitched());
        assertThat(out.get(2).setNumber()).isEqualTo((short) 2); // troca registrada no novo set
    }

    @Test
    void vinteCincoAVinteQuatroNaoEncerra() {
        List<MatchEventType.Generated> out = engine.onPoint(state(1, 24, 24, 0, 0), Team.A, rulesBo3);

        assertThat(out.stream().map(MatchEventType.Generated::type))
                .containsExactly(new MatchEventType.PointScored(Team.A));
    }

    @Test
    void vinteSeisAVinteQuatroEncerra() {
        List<MatchEventType.Generated> out = engine.onPoint(state(1, 25, 24, 0, 0), Team.A, rulesBo3);

        assertThat(out.stream().map(MatchEventType.Generated::type)).contains(
                new MatchEventType.SetWon(Team.A));
    }

    @Test
    void setDecisivoUsaAlvoMenorEEncerraPartida() {
        MatchState deciding = state(3, 14, 13, 1, 1);

        List<MatchEventType.Generated> out = engine.onPoint(deciding, Team.A, rulesBo3);

        assertThat(out.stream().map(MatchEventType.Generated::type)).containsExactly(
                new MatchEventType.PointScored(Team.A),
                new MatchEventType.SetWon(Team.A),
                new MatchEventType.MatchEnded());
    }

    @Test
    void trocaDeLadoAosOitoNoSetDecisivo() {
        MatchState deciding = state(3, 4, 3, 1, 1);

        List<MatchEventType.Generated> out = engine.onPoint(deciding, Team.A, rulesBo3);

        assertThat(out.stream().map(MatchEventType.Generated::type)).containsExactly(
                new MatchEventType.PointScored(Team.A),
                new MatchEventType.SideSwitched());
    }

    @Test
    void somaOitoEmSetNormalNaoTrocaLado() {
        MatchState s = state(1, 4, 3, 0, 0); // ponto A -> 5x3, soma 8, mas set normal

        List<MatchEventType.Generated> out = engine.onPoint(s, Team.A, rulesBo3);

        assertThat(out.stream().map(MatchEventType.Generated::type))
                .containsExactly(new MatchEventType.PointScored(Team.A));
    }

    @Test
    void cotaDeTimeoutPorSet() {
        MatchState withOne = state(1, 0, 0, 0, 0);
        withOne.setTimeoutsA((short) 1);

        assertThat(engine.canCallTimeout(withOne, Team.A, rulesBo3)).isTrue();
        assertThat(engine.onTimeout(withOne, Team.A, rulesBo3).type())
                .isEqualTo(new MatchEventType.TimeoutCalled(Team.A));

        MatchState exhausted = state(1, 0, 0, 0, 0);
        exhausted.setTimeoutsA((short) 2);
        assertThat(engine.canCallTimeout(exhausted, Team.A, rulesBo3)).isFalse();
        assertThatThrownBy(() -> engine.onTimeout(exhausted, Team.A, rulesBo3))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void regrasAlteradasMudamDecisaoSemMudarEngine() {
        // mudança hipotética de regulamento: sets a 21, vantagem 1
        ScoringRules futuro = new ScoringRules(21, 15, 1, 2, 8, 2);

        assertThat(rulesBo3.setOver(21, 20, 1)).isFalse();
        assertThat(futuro.setOver(21, 20, 1)).isTrue();
        // mesma engine, decisões diferentes — prova do isolamento D1
    }
}

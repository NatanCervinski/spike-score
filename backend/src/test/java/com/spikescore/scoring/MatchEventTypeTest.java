package com.spikescore.scoring;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MatchEventTypeTest {

    @Test
    void idaEVoltaDeCadaTipo() {
        assertRoundTrip(new MatchEventType.PointScored(Team.A), "POINT_A");
        assertRoundTrip(new MatchEventType.PointScored(Team.B), "POINT_B");
        assertRoundTrip(new MatchEventType.SetWon(Team.A), "SET_WON_A");
        assertRoundTrip(new MatchEventType.SetWon(Team.B), "SET_WON_B");
        assertRoundTrip(new MatchEventType.TimeoutCalled(Team.A), "TIMEOUT_A");
        assertRoundTrip(new MatchEventType.TimeoutCalled(Team.B), "TIMEOUT_B");
        assertRoundTrip(new MatchEventType.SideSwitched(), "SIDE_SWITCH");
        assertRoundTrip(new MatchEventType.MatchEnded(), "MATCH_END");
        assertRoundTrip(new MatchEventType.InitialServe(Team.A), "INITIAL_SERVE_A");
    }

    @Test
    void codigoDesconhecidoRejeitado() {
        assertThatThrownBy(() -> MatchEventType.fromCode("PONTO_A"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private void assertRoundTrip(MatchEventType type, String code) {
        assertThat(type.code()).isEqualTo(code);
        MatchEventType back = MatchEventType.fromCode(code);
        assertThat(back).isEqualTo(type);
        assertThat(back.code()).isEqualTo(code);
    }
}

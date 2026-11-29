package com.spikescore.scoring;

import com.spikescore.model.MatchState;

import java.util.ArrayList;
import java.util.List;

/**
 * Motor de decisão de pontuação: puro (sem Spring/JPA) e livre de números
 * de regra — recebe {@link ScoringRules} e decide QUais eventos uma ação
 * gera. Como aplicar os eventos ao estado é responsabilidade única do
 * projector ({@code MatchStateProjector}), a lógica de transição existe
 * em um só lugar.
 */
public class ScoringEngine {

    public List<MatchEventType.Generated> onPoint(MatchState state, Team team, ScoringRules rules) {
        int newA = state.getScoreA() + (team == Team.A ? 1 : 0);
        int newB = state.getScoreB() + (team == Team.B ? 1 : 0);
        short set = state.getCurrentSet();

        List<MatchEventType.Generated> out = new ArrayList<>();
        out.add(new MatchEventType.Generated(new MatchEventType.PointScored(team), set));

        if (rules.setOver(newA, newB, set)) {
            Team winner = newA > newB ? Team.A : Team.B;
            out.add(new MatchEventType.Generated(new MatchEventType.SetWon(winner), set));

            int wonA = state.getSetsWonA() + (winner == Team.A ? 1 : 0);
            int wonB = state.getSetsWonB() + (winner == Team.B ? 1 : 0);
            if (rules.matchOver(wonA, wonB)) {
                out.add(new MatchEventType.Generated(new MatchEventType.MatchEnded(), set));
            } else {
                out.add(new MatchEventType.Generated(new MatchEventType.SideSwitched(), (short) (set + 1)));
            }
        } else if (rules.isDecidingSet(set) && (newA + newB) == rules.decidingSetSwitchAt()) {
            out.add(new MatchEventType.Generated(new MatchEventType.SideSwitched(), set));
        }
        return out;
    }

    public boolean canCallTimeout(MatchState state, Team team, ScoringRules rules) {
        int used = team == Team.A ? state.getTimeoutsA() : state.getTimeoutsB();
        return used < rules.timeoutsPerSet();
    }

    public MatchEventType.Generated onTimeout(MatchState state, Team team, ScoringRules rules) {
        if (!canCallTimeout(state, team, rules)) {
            throw new IllegalStateException("Cota de timeouts esgotada no set atual");
        }
        return new MatchEventType.Generated(new MatchEventType.TimeoutCalled(team), state.getCurrentSet());
    }
}

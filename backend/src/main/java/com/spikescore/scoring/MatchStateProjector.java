package com.spikescore.scoring;

import com.spikescore.model.MatchEvent;
import com.spikescore.model.MatchState;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

/**
 * Deriva o estado da partida reaplicando os eventos ativos (não desfeitos)
 * pelas regras congeladas da partida. Mecânica pura: a decisão de QUANDO
 * cada evento acontece é da engine; aqui cada evento tem UM efeito fixo.
 * O evento carrega o set em que ocorreu — um ponto com set maior que o
 * atual indica início de set seguinte (zera placar e timeouts).
 */
@Component
public class MatchStateProjector {

    private final ObjectMapper mapper;

    public MatchStateProjector(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public MatchState project(Long matchId, List<MatchEvent> activeEvents, ScoringRules rules) {
        MatchState state = new MatchState(matchId);
        state.setCurrentSet((short) 1);

        for (MatchEvent event : activeEvents) {
            MatchEventType type = MatchEventType.fromCode(event.getEventType());
            short set = event.getSetNumber();

            switch (type) {
                case MatchEventType.InitialServe initial ->
                        state.setServingTeam(initial.team().name());
                case MatchEventType.PointScored point -> {
                    advanceSetIfNeeded(state, set);
                    if (point.team() == Team.A) {
                        state.setScoreA((short) (state.getScoreA() + 1));
                    } else {
                        state.setScoreB((short) (state.getScoreB() + 1));
                    }
                    state.setServingTeam(point.team().name());
                }
                case MatchEventType.TimeoutCalled timeout -> {
                    advanceSetIfNeeded(state, set);
                    if (timeout.team() == Team.A) {
                        state.setTimeoutsA((short) (state.getTimeoutsA() + 1));
                    } else {
                        state.setTimeoutsB((short) (state.getTimeoutsB() + 1));
                    }
                }
                case MatchEventType.SetWon won -> {
                    appendSetScore(state, new SetScore(state.getCurrentSet(), state.getScoreA(), state.getScoreB()));
                    if (won.team() == Team.A) {
                        state.setSetsWonA((short) (state.getSetsWonA() + 1));
                    } else {
                        state.setSetsWonB((short) (state.getSetsWonB() + 1));
                    }
                }
                case MatchEventType.SideSwitched ignored -> {
                    // troca pós-set carrega o número do NOVO set: ela é o
                    // que materializa o início do set seguinte (0x0)
                    advanceSetIfNeeded(state, set);
                    state.setSidesSwapped(!state.isSidesSwapped());
                }
                case MatchEventType.MatchEnded ignored -> {
                    // sem efeito no MatchState; o status FINISHED pertence ao aggregate Match
                }
            }
        }
        return state;
    }

    private void advanceSetIfNeeded(MatchState state, short eventSet) {
        if (eventSet > state.getCurrentSet()) {
            state.setCurrentSet(eventSet);
            state.setScoreA((short) 0);
            state.setScoreB((short) 0);
            state.setTimeoutsA((short) 0);
            state.setTimeoutsB((short) 0);
        }
    }

    private void appendSetScore(MatchState state, SetScore score) {
        try {
            List<SetScore> history = readHistory(state);
            state.setSetScores(mapper.writeValueAsString(SetScore.append(history, score)));
        } catch (Exception e) {
            throw new IllegalStateException("Histórico de sets corrompido", e);
        }
    }

    private List<SetScore> readHistory(MatchState state) {
        try {
            return mapper.readValue(state.getSetScores(), new TypeReference<>() {});
        } catch (Exception e) {
            throw new IllegalStateException("Histórico de sets corrompido", e);
        }
    }
}

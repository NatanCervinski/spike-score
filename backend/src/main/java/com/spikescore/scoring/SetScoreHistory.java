package com.spikescore.scoring;

import com.spikescore.model.MatchState;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

/** Lê o histórico de sets (JSON do estado) como lista tipada. */
@Component
public class SetScoreHistory {

    private final ObjectMapper mapper;

    public SetScoreHistory(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public List<SetScore> read(MatchState state) {
        try {
            return mapper.readValue(state.getSetScores(), new TypeReference<>() {});
        } catch (Exception e) {
            throw new IllegalStateException("Histórico de sets corrompido", e);
        }
    }
}

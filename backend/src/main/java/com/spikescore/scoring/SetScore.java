package com.spikescore.scoring;

import java.util.List;

/**
 * Placar final de um set encerrado, persistido no histórico do estado.
 */
public record SetScore(int set, int scoreA, int scoreB) {

    public static List<SetScore> append(List<SetScore> history, SetScore score) {
        var out = new java.util.ArrayList<>(history);
        out.add(score);
        return List.copyOf(out);
    }
}

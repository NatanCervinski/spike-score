package com.spikescore.scoring;

/**
 * Parâmetros oficiais de pontuação, congelados por partida. A engine não
 * conhece nenhum número de regra: tudo passa por aqui. Mudança de
 * regulamento (FIVB ou liga) altera dados, não código de execução.
 */
public record ScoringRules(
        int targetPointsRegularSet,
        int targetPointsDecidingSet,
        int minimumLead,
        int timeoutsPerSet,
        int decidingSetSwitchAt,
        int setsToWin
) {
    public ScoringRules {
        if (targetPointsRegularSet <= 0 || targetPointsDecidingSet <= 0
                || minimumLead <= 0 || timeoutsPerSet < 0
                || decidingSetSwitchAt <= 0 || setsToWin <= 0) {
            throw new IllegalArgumentException("Parâmetros de regras inválidos");
        }
    }

    public boolean isDecidingSet(int currentSet) {
        return currentSet == totalSets();
    }

    public int totalSets() {
        return 2 * setsToWin - 1;
    }

    public int targetFor(int currentSet) {
        return isDecidingSet(currentSet) ? targetPointsDecidingSet : targetPointsRegularSet;
    }

    public boolean setOver(int scoreA, int scoreB, int currentSet) {
        int target = targetFor(currentSet);
        int max = Math.max(scoreA, scoreB);
        int min = Math.min(scoreA, scoreB);
        return max >= target && (max - min) >= minimumLead;
    }

    public boolean matchOver(int setsWonA, int setsWonB) {
        return setsWonA >= setsToWin || setsWonB >= setsToWin;
    }
}

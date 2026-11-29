package com.spikescore.scoring;

import org.springframework.stereotype.Component;

/**
 * Regras vigentes. É AQUI que uma mudança de regulamento se aplica: ajustar
 * os parâmetros oficiais (ou versionar por data de vigência) sem tocar na
 * engine. A partida congela o snapshot no momento da criação.
 */
@Component
public class ScoringRulesProvider {

    public static final String CURRENT_VERSION = "fivb-indoor-2025";

    public ScoringRules currentRules(int matchFormat) {
        return new ScoringRules(
                25,                  // alvo nos sets normais
                15,                  // alvo no set decisivo
                2,                   // vantagem mínima
                2,                   // timeouts por time por set
                8,                   // troca de lado no set decisivo
                setsToWin(matchFormat)
        );
    }

    private int setsToWin(int matchFormat) {
        return switch (matchFormat) {
            case 3 -> 2;
            case 5 -> 3;
            default -> throw new IllegalArgumentException("Formato inválido: " + matchFormat);
        };
    }
}

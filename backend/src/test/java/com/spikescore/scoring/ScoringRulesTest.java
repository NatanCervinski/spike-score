package com.spikescore.scoring;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScoringRulesTest {

    private final ScoringRulesProvider provider = new ScoringRulesProvider();

    @Test
    void parametrosOficiaisFivbIndoorBo3() {
        ScoringRules rules = provider.currentRules(3);

        assertThat(rules.targetPointsRegularSet()).isEqualTo(25);
        assertThat(rules.targetPointsDecidingSet()).isEqualTo(15);
        assertThat(rules.minimumLead()).isEqualTo(2);
        assertThat(rules.timeoutsPerSet()).isEqualTo(2);
        assertThat(rules.decidingSetSwitchAt()).isEqualTo(8);
        assertThat(rules.setsToWin()).isEqualTo(2);
        assertThat(rules.totalSets()).isEqualTo(3);
    }

    @Test
    void parametrosOficiaisFivbIndoorBo5() {
        ScoringRules rules = provider.currentRules(5);

        assertThat(rules.setsToWin()).isEqualTo(3);
        assertThat(rules.totalSets()).isEqualTo(5);
        assertThat(rules.isDecidingSet(5)).isTrue();
        assertThat(rules.isDecidingSet(4)).isFalse();
    }

    @Test
    void formatoInvalidoRejeitado() {
        assertThatThrownBy(() -> provider.currentRules(4))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void parametrosInvalidosRejeitados() {
        assertThatThrownBy(() -> new ScoringRules(0, 15, 2, 2, 8, 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void alvoPorTipoDeSet() {
        ScoringRules rules = provider.currentRules(3);

        assertThat(rules.targetFor(1)).isEqualTo(25);
        assertThat(rules.targetFor(2)).isEqualTo(25);
        assertThat(rules.targetFor(3)).isEqualTo(15); // decisivo
    }

    @Test
    void setOverExigeAlvoEVantagemMinima() {
        ScoringRules rules = provider.currentRules(3);

        assertThat(rules.setOver(25, 23, 1)).isTrue();
        assertThat(rules.setOver(25, 24, 1)).isFalse();
        assertThat(rules.setOver(26, 24, 1)).isTrue();
        assertThat(rules.setOver(24, 24, 1)).isFalse();
        assertThat(rules.setOver(15, 13, 3)).isTrue();  // decisivo a 15
        assertThat(rules.setOver(15, 14, 3)).isFalse();
    }

    @Test
    void matchOverAosSetsNecessarios() {
        ScoringRules rules = provider.currentRules(3);

        assertThat(rules.matchOver(2, 0)).isTrue();
        assertThat(rules.matchOver(1, 1)).isFalse();
        assertThat(rules.matchOver(1, 2)).isTrue();
    }
}

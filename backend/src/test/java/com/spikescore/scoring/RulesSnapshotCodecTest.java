package com.spikescore.scoring;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;

class RulesSnapshotCodecTest {

    private final RulesSnapshotCodec codec = new RulesSnapshotCodec(new ObjectMapper());
    private final ScoringRulesProvider provider = new ScoringRulesProvider();

    @Test
    void roundTripPreservaParametros() {
        ScoringRules rules = provider.currentRules(5);

        String json = codec.serialize(rules, "fivb-test");
        ScoringRules back = codec.deserialize(json);

        assertThat(back).isEqualTo(rules);
    }

    @Test
    void snapshotAntigoSemCampoNovoAssumeDefaultHistorico() {
        // snapshot gravado quando "decidingSetSwitchAt" ainda não existia
        String legado = """
                {"version":"fivb-2010","rules":{"targetPointsRegularSet":25,
                "targetPointsDecidingSet":15,"minimumLead":2,"timeoutsPerSet":2,
                "setsToWin":2}}
                """;

        ScoringRules rules = codec.deserialize(legado);

        assertThat(rules.decidingSetSwitchAt()).isEqualTo(8); // default oficial
        assertThat(rules.targetPointsRegularSet()).isEqualTo(25);
    }

    @Test
    void snapshotComCampoDesconhecidoEhIgnorado() {
        String futuro = """
                {"version":"fivb-futuro","rules":{"targetPointsRegularSet":25,
                "targetPointsDecidingSet":15,"minimumLead":2,"timeoutsPerSet":2,
                "decidingSetSwitchAt":8,"setsToWin":2,
                "challengeSystem":true,"novoParametroRevolucionario":42}}
                """;

        ScoringRules rules = codec.deserialize(futuro);

        assertThat(rules).isEqualTo(provider.currentRules(3));
    }

    @Test
    void camposAusentesAssumemDefaultsBo3() {
        ScoringRules rules = codec.deserialize("{\"rules\":{}}");

        assertThat(rules.setsToWin()).isEqualTo(2);
        assertThat(rules.minimumLead()).isEqualTo(2);
    }
}

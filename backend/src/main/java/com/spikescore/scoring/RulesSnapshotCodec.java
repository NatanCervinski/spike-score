package com.spikescore.scoring;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Serializa/desserializa o snapshot de regras congelado por partida.
 * A leitura é tolerante: campos ausentes (snapshot gravado antes da regra
 * existir) assumem o valor oficial histórico, e campos desconhecidos
 * (regras criadas depois do código) são ignorados.
 */
@Component
public class RulesSnapshotCodec {

    static final int DEFAULT_TARGET_REGULAR = 25;
    static final int DEFAULT_TARGET_DECIDING = 15;
    static final int DEFAULT_MINIMUM_LEAD = 2;
    static final int DEFAULT_TIMEOUTS_PER_SET = 2;
    static final int DEFAULT_DECIDING_SWITCH_AT = 8;
    static final int DEFAULT_SETS_TO_WIN_BO3 = 2;

    private final ObjectMapper mapper;

    public RulesSnapshotCodec(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public String serialize(ScoringRules rules, String version) {
        var node = mapper.createObjectNode();
        node.put("version", version);
        var r = node.putObject("rules");
        r.put("targetPointsRegularSet", rules.targetPointsRegularSet());
        r.put("targetPointsDecidingSet", rules.targetPointsDecidingSet());
        r.put("minimumLead", rules.minimumLead());
        r.put("timeoutsPerSet", rules.timeoutsPerSet());
        r.put("decidingSetSwitchAt", rules.decidingSetSwitchAt());
        r.put("setsToWin", rules.setsToWin());
        return node.toString();
    }

    public ScoringRules deserialize(String json) {
        try {
            JsonNode root = mapper.readTree(json);
            JsonNode r = root.path("rules");
            return new ScoringRules(
                    r.path("targetPointsRegularSet").asInt(DEFAULT_TARGET_REGULAR),
                    r.path("targetPointsDecidingSet").asInt(DEFAULT_TARGET_DECIDING),
                    r.path("minimumLead").asInt(DEFAULT_MINIMUM_LEAD),
                    r.path("timeoutsPerSet").asInt(DEFAULT_TIMEOUTS_PER_SET),
                    r.path("decidingSetSwitchAt").asInt(DEFAULT_DECIDING_SWITCH_AT),
                    r.path("setsToWin").asInt(DEFAULT_SETS_TO_WIN_BO3)
            );
        } catch (Exception e) {
            throw new IllegalStateException("Snapshot de regras corrompido", e);
        }
    }
}

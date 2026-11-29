package com.spikescore.scoring;

import java.util.List;

/**
 * Eventos de domínio tipados. O código canônico (persistido no log) é
 * derivado do tipo, e a hierarquia selada faz o projector exaustivo no
 * compilador — sem strings soltas como no legado.
 */
public sealed interface MatchEventType {

    String code();

    record PointScored(Team team) implements MatchEventType {
        @Override public String code() { return "POINT_" + team.name(); }
    }

    record SetWon(Team team) implements MatchEventType {
        @Override public String code() { return "SET_WON_" + team.name(); }
    }

    record TimeoutCalled(Team team) implements MatchEventType {
        @Override public String code() { return "TIMEOUT_" + team.name(); }
    }

    record SideSwitched() implements MatchEventType {
        @Override public String code() { return "SIDE_SWITCH"; }
    }

    record MatchEnded() implements MatchEventType {
        @Override public String code() { return "MATCH_END"; }
    }

    /** Saque inicial da partida (evento âncora — define o primeiro sacador no replay). */
    record InitialServe(Team team) implements MatchEventType {
        @Override public String code() { return "INITIAL_SERVE_" + team.name(); }
    }

    static MatchEventType fromCode(String code) {
        return switch (code) {
            case "SIDE_SWITCH" -> new SideSwitched();
            case "MATCH_END" -> new MatchEnded();
            default -> {
                if (code.startsWith("POINT_")) yield new PointScored(Team.fromCode(code.substring("POINT_".length())));
                if (code.startsWith("SET_WON_")) yield new SetWon(Team.fromCode(code.substring("SET_WON_".length())));
                if (code.startsWith("TIMEOUT_")) yield new TimeoutCalled(Team.fromCode(code.substring("TIMEOUT_".length())));
                if (code.startsWith("INITIAL_SERVE_")) yield new InitialServe(Team.fromCode(code.substring("INITIAL_SERVE_".length())));
                throw new IllegalArgumentException("Tipo de evento desconhecido: " + code);
            }
        };
    }

    /** Evento a persistir, com o set em que ocorreu. */
    record Generated(MatchEventType type, short setNumber) {}
}

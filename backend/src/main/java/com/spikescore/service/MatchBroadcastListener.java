package com.spikescore.service;

import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Só dispara depois do commit: rollback da pontuação nunca vira push, e o
 * broadcast fica fora do caminho transacional do árbitro.
 */
public class MatchBroadcastListener {

    private final MatchBroadcastService broadcastService;

    public MatchBroadcastListener(MatchBroadcastService broadcastService) {
        this.broadcastService = broadcastService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMatchStateChanged(MatchStateChanged event) {
        broadcastService.broadcast(event.spectatorCode(), event.state());
    }
}

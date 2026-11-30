package com.spikescore.service;

import com.spikescore.dto.MatchStateResponse;

/**
 * Fato de domínio: o estado da partida mudou e a transação confirmou.
 * Carrega o código de espectador porque é a chave do registro de conexões
 * no DynamoDB — o DTO público não o expõe.
 */
public record MatchStateChanged(String spectatorCode, MatchStateResponse state) {}

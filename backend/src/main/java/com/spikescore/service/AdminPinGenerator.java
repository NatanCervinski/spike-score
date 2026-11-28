package com.spikescore.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Gera o PIN de administrador: 6 dígitos numéricos (com zeros à esquerda),
 * curto o suficiente para ser usado e ditado na beira da quadra.
 */
@Component
public class AdminPinGenerator {

    static final int PIN_LENGTH = 6;
    private static final int BOUND = 1_000_000; // 000000 a 999999

    private final SecureRandom random = new SecureRandom();

    public String generate() {
        return String.format("%0" + PIN_LENGTH + "d", random.nextInt(BOUND));
    }
}

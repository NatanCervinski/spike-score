package com.spikescore.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.function.Predicate;

/**
 * Gera códigos de espectador: 8 caracteres alfanuméricos maiúsculos sem
 * ambiguidade (sem O/0 e I/1), fáceis de ditar de viva voz.
 */
@Component
public class SpectatorCodeGenerator {

    static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    static final int CODE_LENGTH = 8;
    static final int MAX_ATTEMPTS = 20;

    private final SecureRandom random = new SecureRandom();

    public String generate() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }

    /**
     * Gera um código garantidamente único segundo o teste {@code exists}.
     * Em caso de colisão repetida (exists sempre verdadeiro), falha após
     * {@value #MAX_ATTEMPTS} tentativas em vez de loopar para sempre.
     */
    public String generateUnique(Predicate<String> exists) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String candidate = generate();
            if (!exists.test(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException(
                "Não foi possível gerar código de espectador único após "
                        + MAX_ATTEMPTS + " tentativas");
    }
}

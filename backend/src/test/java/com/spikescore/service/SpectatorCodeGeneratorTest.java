package com.spikescore.service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SpectatorCodeGeneratorTest {

    private final SpectatorCodeGenerator generator = new SpectatorCodeGenerator();

    @Test
    void geraCodigoComFormatoEAlfabetoCorretos() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String code = generator.generate();
            assertThat(code).hasSize(SpectatorCodeGenerator.CODE_LENGTH);
            assertThat(code).containsOnlyOnce("");
            for (char c : code.toCharArray()) {
                assertThat(SpectatorCodeGenerator.ALPHABET).contains(String.valueOf(c));
            }
            codes.add(code);
        }
        // 1000 códigos de um alfabeto de 32^8 combinações: colisões são desprezíveis
        assertThat(codes).hasSizeGreaterThan(950);
    }

    @Test
    void geraNovoCodigoQuandoExisteColisao() {
        AtomicInteger calls = new AtomicInteger();
        Predicate<String> exists = code -> calls.incrementAndGet() <= 3;

        String code = generator.generateUnique(exists);

        assertThat(calls.get()).isEqualTo(4);
        assertThat(code).hasSize(SpectatorCodeGenerator.CODE_LENGTH);
    }

    @Test
    void falhaQuandoColisaoPersisteAlemDoLimite() {
        Predicate<String> exists = code -> true;

        assertThatThrownBy(() -> generator.generateUnique(exists))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("código de espectador único");
    }
}

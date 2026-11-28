package com.spikescore.service;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AdminPinGeneratorTest {

    private final AdminPinGenerator generator = new AdminPinGenerator();

    @Test
    void geraPinDeSeisDigitosNumericos() {
        Set<String> pins = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String pin = generator.generate();
            assertThat(pin).hasSize(AdminPinGenerator.PIN_LENGTH);
            assertThat(pin).matches("\\d{6}");
            pins.add(pin);
        }
        assertThat(pins).hasSizeGreaterThan(950);
    }

    @Test
    void preservaZerosAEsquerda() {
        Set<String> pins = new HashSet<>();
        for (int i = 0; i < 100_000 && pins.stream().noneMatch(p -> p.startsWith("0")); i++) {
            pins.add(generator.generate());
        }
        // com 100k gerações, pins começando com 0 são esperados e válidos
        assertThat(pins.stream().anyMatch(p -> p.startsWith("0")))
                .as("algum PIN deve começar com 0 em 100k gerações")
                .isTrue();
    }
}

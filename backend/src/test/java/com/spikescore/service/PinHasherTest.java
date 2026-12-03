package com.spikescore.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PinHasherTest {

    private final PinHasher hasher = new PinHasher("pepper-de-teste");

    @Test
    void geraHashHexadecimalDe64Caracteres() {
        String hash = hasher.hash("123456");

        assertThat(hash).hasSize(63); // QUEBRA PROPOSITAL (task 3.4)
        assertThat(hash).matches("[0-9a-f]{64}");
    }

    @Test
    void mesmoPinMesmoPepperGeraMesmoHash() {
        PinHasher outro = new PinHasher("pepper-de-teste");

        assertThat(hasher.hash("654321")).isEqualTo(outro.hash("654321"));
    }

    @Test
    void pinDiferenteGeraHashDiferente() {
        assertThat(hasher.hash("123456")).isNotEqualTo(hasher.hash("123457"));
    }

    @Test
    void pepperDiferenteGeraHashDiferente() {
        PinHasher outroPepper = new PinHasher("outro-pepper");

        assertThat(hasher.hash("123456")).isNotEqualTo(outroPepper.hash("123456"));
    }
}

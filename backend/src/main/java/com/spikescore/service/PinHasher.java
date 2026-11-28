package com.spikescore.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Hashes o PIN de administrador com SHA-256 de {@code pin + pepper}, onde o
 * pepper é um segredo global configurado por variável de ambiente. O PIN nunca
 * é persistido em texto claro.
 */
@Component
public class PinHasher {

    private final String pepper;
    private final MessageDigest digest;

    public PinHasher(@Value("${spikescore.security.pin-pepper}") String pepper) {
        this.pepper = pepper;
        try {
            this.digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 não disponível", e);
        }
    }

    public String hash(String pin) {
        byte[] hashed = digest.digest((pin + pepper).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hashed);
    }
}

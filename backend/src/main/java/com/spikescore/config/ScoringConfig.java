package com.spikescore.config;

import com.spikescore.scoring.ScoringEngine;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ScoringConfig {

    /** A engine é propositalmente livre de Spring; aqui ela apenas vira bean. */
    @Bean
    public ScoringEngine scoringEngine() {
        return new ScoringEngine();
    }
}

package com.spikescore.config;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Verdadeiro somente quando {@code spikescore.realtime.endpoint} tem valor
 * não-branco. {@code @ConditionalOnProperty} não serve aqui: sem
 * havingValue ele trata valor presente-mas-branco como "casa" — que é
 * exatamente o default de dev local que precisa significar desligado.
 */
public class RealtimeEnabledCondition implements Condition {

    @Override
    public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
        String endpoint = context.getEnvironment().getProperty("spikescore.realtime.endpoint");
        return endpoint != null && !endpoint.isBlank();
    }
}

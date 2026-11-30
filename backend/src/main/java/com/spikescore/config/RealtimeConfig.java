package com.spikescore.config;

import com.spikescore.service.MatchBroadcastListener;
import com.spikescore.service.MatchBroadcastService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.apigatewaymanagementapi.ApiGatewayManagementApiClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;

/**
 * Canal em tempo real: só existe com {@code spikescore.realtime.endpoint}
 * configurado (output {@code management_api_endpoint} do Terraform, https://).
 * Sem ele nenhum bean é criado e a publicação do evento vira no-op natural.
 */
@Configuration
@Conditional(RealtimeEnabledCondition.class)
public class RealtimeConfig {

    @Bean
    public ApiGatewayManagementApiClient apiGatewayManagementApiClient(
            @Value("${spikescore.realtime.endpoint}") String endpoint,
            @Value("${spikescore.realtime.region}") String region) {
        return ApiGatewayManagementApiClient.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.of(region))
                .build();
    }

    @Bean
    public DynamoDbClient dynamoDbClient(@Value("${spikescore.realtime.region}") String region) {
        return DynamoDbClient.builder()
                .region(Region.of(region))
                .build();
    }

    @Bean
    public MatchBroadcastService matchBroadcastService(
            ApiGatewayManagementApiClient wsClient,
            DynamoDbClient dynamoDbClient,
            ObjectMapper objectMapper,
            @Value("${spikescore.realtime.connections-table}") String tableName,
            @Value("${spikescore.realtime.connections-index}") String indexName) {
        return new MatchBroadcastService(wsClient, dynamoDbClient, objectMapper, tableName, indexName);
    }

    @Bean
    public MatchBroadcastListener matchBroadcastListener(MatchBroadcastService broadcastService) {
        return new MatchBroadcastListener(broadcastService);
    }
}

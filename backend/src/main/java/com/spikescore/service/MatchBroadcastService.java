package com.spikescore.service;

import com.spikescore.dto.MatchStateResponse;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.apigatewaymanagementapi.ApiGatewayManagementApiClient;
import software.amazon.awssdk.services.apigatewaymanagementapi.model.GoneException;
import software.amazon.awssdk.services.apigatewaymanagementapi.model.PostToConnectionRequest;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Empurra o estado completo da partida para os espectadores conectados via
 * management API do API Gateway WebSocket. O fan-out roda em virtual threads
 * (fire-and-forget): nunca bloqueia nem falha o fluxo de pontuação.
 */
public class MatchBroadcastService {

    private static final Logger log = LoggerFactory.getLogger(MatchBroadcastService.class);

    private final ApiGatewayManagementApiClient wsClient;
    private final DynamoDbClient dynamoDbClient;
    private final ObjectMapper objectMapper;
    private final String tableName;
    private final String indexName;
    private final ExecutorService fanOut = Executors.newVirtualThreadPerTaskExecutor();

    public MatchBroadcastService(ApiGatewayManagementApiClient wsClient,
                                 DynamoDbClient dynamoDbClient,
                                 ObjectMapper objectMapper,
                                 String tableName,
                                 String indexName) {
        this.wsClient = wsClient;
        this.dynamoDbClient = dynamoDbClient;
        this.objectMapper = objectMapper;
        this.tableName = tableName;
        this.indexName = indexName;
    }

    /** Dispara a entrega e retorna imediatamente; falhas por conexão são isoladas. */
    public void broadcast(String spectatorCode, MatchStateResponse state) {
        List<String> connectionIds;
        try {
            connectionIds = findConnectionIds(spectatorCode);
        } catch (Exception e) {
            log.warn("Falha ao consultar conexões da partida; broadcast descartado", e);
            return;
        }
        if (connectionIds.isEmpty()) {
            return;
        }

        byte[] payload = serialize(state);
        for (String connectionId : connectionIds) {
            fanOut.submit(() -> post(connectionId, payload));
        }
    }

    private List<String> findConnectionIds(String spectatorCode) {
        QueryRequest request = QueryRequest.builder()
                .tableName(tableName)
                .indexName(indexName)
                .keyConditionExpression("spectatorCode = :code")
                .expressionAttributeValues(Map.of(":code", AttributeValue.fromS(spectatorCode)))
                .projectionExpression("connectionId")
                .build();
        return dynamoDbClient.query(request).items().stream()
                .map(item -> item.get("connectionId").s())
                .toList();
    }

    private void post(String connectionId, byte[] payload) {
        try {
            wsClient.postToConnection(PostToConnectionRequest.builder()
                    .connectionId(connectionId)
                    .data(SdkBytes.fromByteArray(payload))
                    .build());
        } catch (GoneException e) {
            // cliente sumiu sem $disconnect limpo — para de rastrear
            removeRegistration(connectionId);
        } catch (Exception e) {
            // throttling/falha transitória: uma conexão ruim não bloqueia as
            // demais nem afeta quem pontuou
            log.warn("Falha ao entregar atualização para a conexão {}", connectionId, e);
        }
    }

    private void removeRegistration(String connectionId) {
        try {
            dynamoDbClient.deleteItem(DeleteItemRequest.builder()
                    .tableName(tableName)
                    .key(Map.of("connectionId", AttributeValue.fromS(connectionId)))
                    .build());
        } catch (Exception e) {
            log.warn("Falha ao remover conexão morta {}", connectionId, e);
        }
    }

    private byte[] serialize(MatchStateResponse state) {
        try {
            return objectMapper.writeValueAsBytes(state);
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao serializar estado para broadcast", e);
        }
    }

    @PreDestroy
    void shutdown() {
        fanOut.shutdown();
    }
}

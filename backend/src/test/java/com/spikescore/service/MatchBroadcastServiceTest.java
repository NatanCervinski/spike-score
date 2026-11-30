package com.spikescore.service;

import com.spikescore.dto.MatchStateResponse;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.apigatewaymanagementapi.ApiGatewayManagementApiClient;
import software.amazon.awssdk.services.apigatewaymanagementapi.model.ApiGatewayManagementApiException;
import software.amazon.awssdk.services.apigatewaymanagementapi.model.GoneException;
import software.amazon.awssdk.services.apigatewaymanagementapi.model.PostToConnectionRequest;
import software.amazon.awssdk.services.apigatewaymanagementapi.model.PostToConnectionResponse;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryRequest;
import software.amazon.awssdk.services.dynamodb.model.QueryResponse;
import tools.jackson.databind.ObjectMapper;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class MatchBroadcastServiceTest {

    private final ApiGatewayManagementApiClient wsClient = mock(ApiGatewayManagementApiClient.class);
    private final DynamoDbClient dynamoDbClient = mock(DynamoDbClient.class);
    private final MatchBroadcastService service = new MatchBroadcastService(
            wsClient, dynamoDbClient, new ObjectMapper(), "connections", "spectatorCode-index");

    private static QueryResponse connections(String... ids) {
        return QueryResponse.builder()
                .items(Arrays.stream(ids)
                        .map(id -> Map.of("connectionId", AttributeValue.fromS(id)))
                        .toList())
                .build();
    }

    private static MatchStateResponse state() {
        return new MatchStateResponse(1L, "Time A", "Time B", 3, "LIVE",
                1, 10, 8, 0, 0, 0, 0, "A", List.of(), null);
    }

    @Test
    void entregaParaTodasAsConexoesDaPartida() {
        when(dynamoDbClient.query(any(QueryRequest.class))).thenReturn(connections("c1", "c2", "c3"));
        when(wsClient.postToConnection(any(PostToConnectionRequest.class)))
                .thenReturn(PostToConnectionResponse.builder().build());

        service.broadcast("SPEC1234", state());

        // fan-out é assíncrono (virtual threads): timeout() espera as entregas
        verify(wsClient, timeout(2000).times(3)).postToConnection(any(PostToConnectionRequest.class));
    }

    @Test
    void conexaoMortaEhRemovidaDoRegistro() {
        when(dynamoDbClient.query(any(QueryRequest.class))).thenReturn(connections("morta"));
        when(wsClient.postToConnection(any(PostToConnectionRequest.class)))
                .thenThrow(GoneException.builder().message("gone").build());

        service.broadcast("SPEC1234", state());

        verify(dynamoDbClient, timeout(2000)).deleteItem(any(DeleteItemRequest.class));
    }

    @Test
    void falhaGenericaNaoPropagaNemRemoveRegistro() {
        when(dynamoDbClient.query(any(QueryRequest.class))).thenReturn(connections("c1", "c2"));
        when(wsClient.postToConnection(any(PostToConnectionRequest.class)))
                .thenThrow(ApiGatewayManagementApiException.builder().message("throttled").build());

        service.broadcast("SPEC1234", state()); // não lança

        verify(wsClient, timeout(2000).times(2)).postToConnection(any(PostToConnectionRequest.class));
        verify(dynamoDbClient, never()).deleteItem(any(DeleteItemRequest.class));
    }

    @Test
    void semConexoesNenhumaEntregaEhTentada() {
        when(dynamoDbClient.query(any(QueryRequest.class))).thenReturn(connections());

        service.broadcast("SPEC1234", state());

        verifyNoInteractions(wsClient);
    }

    @Test
    void consultaUsaGsiPeloCodigoDeEspectador() {
        when(dynamoDbClient.query(any(QueryRequest.class))).thenReturn(connections());
        ArgumentCaptor<QueryRequest> captor = ArgumentCaptor.forClass(QueryRequest.class);

        service.broadcast("SPEC1234", state());

        verify(dynamoDbClient).query(captor.capture());
        QueryRequest query = captor.getValue();
        assertThat(query.indexName()).isEqualTo("spectatorCode-index");
        assertThat(query.expressionAttributeValues().get(":code").s()).isEqualTo("SPEC1234");
    }
}

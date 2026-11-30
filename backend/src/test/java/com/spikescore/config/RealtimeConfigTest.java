package com.spikescore.config;

import com.spikescore.service.MatchBroadcastService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import software.amazon.awssdk.services.apigatewaymanagementapi.ApiGatewayManagementApiClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;

class RealtimeConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(ObjectMapper.class, ObjectMapper::new)
            .withUserConfiguration(RealtimeConfig.class);

    @Test
    void semEndpointNenhumBeanDoCanalExiste() {
        runner.run(context -> {
            assertThat(context).doesNotHaveBean(ApiGatewayManagementApiClient.class);
            assertThat(context).doesNotHaveBean(DynamoDbClient.class);
            assertThat(context).doesNotHaveBean(MatchBroadcastService.class);
        });
    }

    @Test
    void endpointEmBrancoSignificaDesligado() {
        runner.withPropertyValues("spikescore.realtime.endpoint=")
                .run(context -> assertThat(context).doesNotHaveBean(MatchBroadcastService.class));
    }

    @Test
    void comEndpointOsBeansDoCanalSaoCriados() {
        runner.withPropertyValues(
                        "spikescore.realtime.endpoint=https://abc123.execute-api.us-east-1.amazonaws.com/prod",
                        "spikescore.realtime.region=us-east-1",
                        "spikescore.realtime.connections-table=spikescore-ws-connections",
                        "spikescore.realtime.connections-index=spectatorCode-index")
                .run(context -> {
                    assertThat(context).hasSingleBean(ApiGatewayManagementApiClient.class);
                    assertThat(context).hasSingleBean(DynamoDbClient.class);
                    assertThat(context).hasSingleBean(MatchBroadcastService.class);
                });
    }
}

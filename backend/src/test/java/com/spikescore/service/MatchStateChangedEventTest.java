package com.spikescore.service;

import com.spikescore.TestcontainersConfiguration;
import com.spikescore.dto.CreateMatchRequest;
import com.spikescore.dto.CreateMatchResponse;
import com.spikescore.scoring.Team;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import({TestcontainersConfiguration.class, MatchStateChangedEventTest.CaptureConfig.class})
class MatchStateChangedEventTest {

    @Autowired
    private MatchService matchService;

    @Autowired
    private MatchScoringService scoringService;

    @Autowired
    private EventCapture capture;

    @Autowired
    private RollbackProbe rollbackProbe;

    @BeforeEach
    void limparCaptura() {
        capture.events.clear();
    }

    @Test
    void inicioEPontoPublicamEventoAposCommit() {
        CreateMatchResponse created = matchService.createMatch(
                new CreateMatchRequest("Time A", "Time B", 3));
        matchService.startMatch(created.id(), created.adminPin());
        scoringService.scorePoint(created.id(), created.adminPin(), Team.A);

        assertThat(capture.events).hasSize(2);
        MatchStateChanged last = capture.events.getLast();
        assertThat(last.spectatorCode()).isEqualTo(created.spectatorCode());
        assertThat(last.state().status()).isEqualTo("LIVE");
        assertThat(last.state().scoreA()).isEqualTo(1);
    }

    @Test
    void rollbackDescartaEvento() {
        assertThatThrownBy(rollbackProbe::publishThenFail)
                .isInstanceOf(IllegalStateException.class);

        assertThat(capture.events).isEmpty();
    }

    @TestConfiguration
    static class CaptureConfig {

        @Bean
        EventCapture eventCapture() {
            return new EventCapture();
        }

        @Bean
        RollbackProbe rollbackProbe(ApplicationEventPublisher publisher) {
            return new RollbackProbe(publisher);
        }
    }

    static class EventCapture {

        final List<MatchStateChanged> events = new CopyOnWriteArrayList<>();

        @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
        void on(MatchStateChanged event) {
            events.add(event);
        }
    }

    static class RollbackProbe {

        private final ApplicationEventPublisher publisher;

        RollbackProbe(ApplicationEventPublisher publisher) {
            this.publisher = publisher;
        }

        @Transactional
        public void publishThenFail() {
            publisher.publishEvent(new MatchStateChanged("ROLLBACK", null));
            throw new IllegalStateException("rollback forçado");
        }
    }
}

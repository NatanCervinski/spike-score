package com.spikescore.repository;

import com.spikescore.TestcontainersConfiguration;
import com.spikescore.model.Match;
import com.spikescore.model.MatchEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class MatchEventPersistenceTest {

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private MatchEventRepository eventRepository;

    @Test
    void gravaEListaEventosPorPartidaEmOrdem() {
        Match match = matchRepository.save(
                new Match("Time A", "Time B", (short) 3, "hash", "EVNTTEST"));

        eventRepository.save(new MatchEvent(match.getId(), "POINT_A", null, (short) 1));
        eventRepository.save(new MatchEvent(match.getId(), "POINT_B", null, (short) 1));
        MatchEvent timeout = eventRepository.save(
                new MatchEvent(match.getId(), "TIMEOUT_A", null, (short) 1));
        timeout.setUndone(true);
        eventRepository.save(timeout);

        List<MatchEvent> all = eventRepository.findByMatchIdOrderByCreatedAtAscIdAsc(match.getId());
        assertThat(all).hasSize(3);
        assertThat(all).extracting(MatchEvent::getEventType)
                .containsExactly("POINT_A", "POINT_B", "TIMEOUT_A");

        List<MatchEvent> active = eventRepository
                .findByMatchIdAndUndoneOrderByCreatedAtDescIdDesc(match.getId(), false);
        assertThat(active).hasSize(2);
        assertThat(active).extracting(MatchEvent::getEventType)
                .containsExactly("POINT_B", "POINT_A");
    }
}

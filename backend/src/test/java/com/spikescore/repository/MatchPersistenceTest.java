package com.spikescore.repository;

import com.spikescore.TestcontainersConfiguration;
import com.spikescore.model.Match;
import com.spikescore.model.MatchState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
class MatchPersistenceTest {

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private MatchStateRepository stateRepository;

    @Test
    void salvaEBuscaPartidaComEstadoInicial() {
        Match match = new Match("Rexona Ades", "Sesc Flamengo", (short) 3,
                "hash-do-pin", "ABC12345");
        Match saved = matchRepository.save(match);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getStatus()).isEqualTo("CREATED");
        assertThat(saved.getCreatedAt()).isNotNull();

        MatchState state = new MatchState(saved.getId());
        stateRepository.save(state);

        Optional<MatchState> found = stateRepository.findById(saved.getId());
        assertThat(found).isPresent();
        assertThat(found.get().getCurrentSet()).isEqualTo((short) 1);
        assertThat(found.get().getScoreA()).isZero();
        assertThat(found.get().getScoreB()).isZero();
        assertThat(found.get().getServingTeam()).isNull();
    }

    @Test
    void buscaPartidaPorCodigoDeEspectador() {
        matchRepository.save(new Match("Time A", "Time B", (short) 5,
                "outro-hash", "XYZ98765"));

        Optional<Match> found = matchRepository.findBySpectatorCode("XYZ98765");

        assertThat(found).isPresent();
        assertThat(found.get().getTeamAName()).isEqualTo("Time A");
        assertThat(found.get().getMatchFormat()).isEqualTo((short) 5);
    }
}

package com.spikescore.controller;

import com.spikescore.TestcontainersConfiguration;
import com.spikescore.model.Match;
import com.spikescore.repository.MatchRepository;
import com.spikescore.scoring.RulesSnapshotCodec;
import com.spikescore.scoring.ScoringRules;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class MatchScoringApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private MatchRepository matchRepository;

    @Autowired
    private RulesSnapshotCodec rulesCodec;

    private final ObjectMapper mapper = new ObjectMapper();

    private record CreatedMatch(long id, String pin, String code) {}

    @Test
    void pontoComputadoComSacador() throws Exception {
        CreatedMatch m = createAndStart();

        score(m, "A").andExpect(status().isOk())
                .andExpect(jsonPath("$.scoreA").value(1))
                .andExpect(jsonPath("$.servingTeam").value("A"));

        score(m, "B").andExpect(status().isOk())
                .andExpect(jsonPath("$.scoreB").value(1))
                .andExpect(jsonPath("$.servingTeam").value("B"));
    }

    @Test
    void pontoEmPartidaNaoLiveDa409() throws Exception {
        JsonNode criada = criar();
        long id = criada.get("id").asLong();
        String pin = criada.get("adminPin").asText();

        score(id, pin, "A").andExpect(status().isConflict());
    }

    @Test
    void transicaoDeSetRegistraHistoricoEZeraTemporarios() throws Exception {
        CreatedMatch m = createAndStart();
        reach(m, "A", 24);
        reach(m, "B", 23);

        score(m, "A")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.setsWonA").value(1))
                .andExpect(jsonPath("$.currentSet").value(2))
                .andExpect(jsonPath("$.scoreA").value(0))
                .andExpect(jsonPath("$.scoreB").value(0))
                .andExpect(jsonPath("$.sets[0].set").value(1))
                .andExpect(jsonPath("$.sets[0].scoreA").value(25))
                .andExpect(jsonPath("$.sets[0].scoreB").value(23));
    }

    @Test
    void cotaDeTimeoutsPorSetReiniciaNoSetSeguinte() throws Exception {
        CreatedMatch m = createAndStart();

        timeout(m, "A").andExpect(status().isOk())
                .andExpect(jsonPath("$.timeoutsA").value(1));
        timeout(m, "A").andExpect(status().isOk())
                .andExpect(jsonPath("$.timeoutsA").value(2));
        timeout(m, "A").andExpect(status().isConflict());

        // fecha o set 1 (25x23) -> set 2 zera a cota
        reach(m, "A", 24);
        reach(m, "B", 23);
        score(m, "A").andExpect(status().isOk());

        timeout(m, "A").andExpect(status().isOk())
                .andExpect(jsonPath("$.timeoutsA").value(1));
    }

    @Test
    void undoRevertePontoEConflictaSemAcoes() throws Exception {
        CreatedMatch m = createAndStart();

        score(m, "A").andExpect(status().isOk());
        undo(m).andExpect(status().isOk())
                .andExpect(jsonPath("$.scoreA").value(0))
                .andExpect(jsonPath("$.servingTeam").value("A"));

        undo(m).andExpect(status().isConflict());
    }

    @Test
    void undoDoPontoQueFechaSetReverteOLoteInteiro() throws Exception {
        CreatedMatch m = createAndStart();
        reach(m, "A", 24);
        reach(m, "B", 23);
        score(m, "A"); // POINT + SET_WON + SIDE_SWITCH

        undo(m).andExpect(status().isOk())
                .andExpect(jsonPath("$.scoreA").value(24))
                .andExpect(jsonPath("$.scoreB").value(23))
                .andExpect(jsonPath("$.setsWonA").value(0))
                .andExpect(jsonPath("$.currentSet").value(1));
    }

    @Test
    void vitoriaEncerraPartidaEUndoReabre() throws Exception {
        CreatedMatch m = createAndStart();
        reach(m, "A", 25); // set 1: 25x0
        reach(m, "A", 25); // set 2: 25x0 -> partida encerrada

        String json = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/matches/{id}", m.id()).header("X-Match-Pin", m.pin()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(json).contains("\"status\":\"FINISHED\"");
        JsonNode finalState = mapper.readTree(json);
        assertThat(finalState.get("finishedAt").isNull()).isFalse();

        score(m, "A").andExpect(status().isConflict());

        undo(m).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LIVE"))
                .andExpect(jsonPath("$.setsWonA").value(1));
    }

    @Test
    void partidaUsaSnapshotCongeladoMesmoSeRegrasVigentesMudarem() throws Exception {
        CreatedMatch m = createAndStart();

        // "mudança de regulamento" aplicada DEPOIS da criação da partida:
        // grava um snapshot futurista direto no banco (alvo 21, vantagem 1)
        Match match = matchRepository.findById(m.id()).orElseThrow();
        ScoringRules futuristas = new ScoringRules(21, 15, 1, 2, 8, 2);
        match.setRulesSnapshot(rulesCodec.serialize(futuristas, "liga-futura"));
        matchRepository.save(match);

        reach(m, "A", 21);
        reach(m, "B", 20);

        // 21x20 NÃO fecha set sob as regras atuais (25/alvo, vantagem 2)
        // mas FECHA sob o snapshot congelado da partida (21/vantagem 1)
        score(m, "A")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentSet").value(2))
                .andExpect(jsonPath("$.setsWonA").value(1));
    }

    // ---------- helpers ----------

    private CreatedMatch createAndStart() throws Exception {
        JsonNode criada = criar();
        long id = criada.get("id").asLong();
        String pin = criada.get("adminPin").asText();
        String code = criada.get("spectatorCode").asText();
        mvc.perform(post("/api/matches/{id}/start", id).header("X-Match-Pin", pin))
                .andExpect(status().isOk());
        return new CreatedMatch(id, pin, code);
    }

    private JsonNode criar() throws Exception {
        JsonNode body = mapper.readTree(mvc.perform(post("/api/matches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"teamAName":"Time A","teamBName":"Time B","matchFormat":3}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString());
        lastCreatedPinCache = body.get("adminPin").asText();
        return body;
    }

    /** O PIN vem na resposta de criação; recupera o mais recente via resposta. */
    private String lastCreatedPinCache;

    private String lastCreatedPin() {
        return lastCreatedPinCache;
    }

    private ResultActions score(CreatedMatch m, String team) throws Exception {
        return score(m.id(), m.pin(), team);
    }

    private ResultActions score(long id, String pin, String team) throws Exception {
        return mvc.perform(post("/api/matches/{id}/score", id)
                .header("X-Match-Pin", pin)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"team\":\"" + team + "\"}"));
    }

    private ResultActions timeout(CreatedMatch m, String team) throws Exception {
        return mvc.perform(post("/api/matches/{id}/timeout", m.id())
                .header("X-Match-Pin", m.pin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"team\":\"" + team + "\"}"));
    }

    private ResultActions undo(CreatedMatch m) throws Exception {
        return mvc.perform(post("/api/matches/{id}/undo", m.id())
                .header("X-Match-Pin", m.pin()));
    }

    private void reach(CreatedMatch m, String team, int points) throws Exception {
        for (int i = 0; i < points; i++) {
            score(m, team).andExpect(status().isOk());
        }
    }
}

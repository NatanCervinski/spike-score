package com.spikescore.controller;

import com.spikescore.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class MatchApiTest {

    private static final Pattern CODE_PATTERN = Pattern.compile("[A-HJ-NP-Z2-9]{8}");
    private static final Pattern PIN_PATTERN = Pattern.compile("\\d{6}");

    @Autowired
    private MockMvc mvc;

    private final ObjectMapper mapper = new ObjectMapper();

    // --- 4.1 criação ---

    @Test
    void criaPartidaValidaRetorna201ComPinECodigo() throws Exception {
        postMatch("Rexona Ades", "Sesc Flamengo", 3)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.spectatorCode").value(matchesPattern(CODE_PATTERN)))
                .andExpect(jsonPath("$.adminPin").value(matchesPattern(PIN_PATTERN)));
    }

    @Test
    void rejeitaNomeDeTimeAusente() throws Exception {
        postMatch(null, "Time B", 3).andExpect(status().isBadRequest());
    }

    @Test
    void rejeitaFormatoForaDe3ou5() throws Exception {
        postMatch("A", "B", 4).andExpect(status().isBadRequest());
        postMatch("A", "B", null).andExpect(status().isBadRequest());
    }

    // --- 4.2 listagem ---

    @Test
    void listaApenasPartidasAtivasSemPinEOrdenadas() throws Exception {
        JsonNode primeira = corpo(postMatch("Time 1", "Time 2", 3));
        JsonNode segunda = corpo(postMatch("Time 3", "Time 4", 5));

        String json = mvc.perform(get("/api/matches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(segunda.get("id").asLong()))
                .andExpect(jsonPath("$[1].id").value(primeira.get("id").asLong()))
                .andReturn().getResponse().getContentAsString();

        assertThat(json).doesNotContain("pinHash", "adminPin");
    }

    // --- 4.3 consulta pelo admin ---

    @Test
    void consultaEstadoComPinValidoEInvalido() throws Exception {
        JsonNode criada = corpo(postMatch("Time A", "Time B", 3));
        long id = criada.get("id").asLong();
        String pin = criada.get("adminPin").asText();

        String json = comPin("/api/matches/" + id, pin, HttpMethod.GET)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CREATED"))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain("pinHash");

        comPin("/api/matches/" + id, "000000", HttpMethod.GET)
                .andExpect(status().isForbidden());
        comPin("/api/matches/" + id, null, HttpMethod.GET)
                .andExpect(status().isForbidden());
        comPin("/api/matches/999999", pin, HttpMethod.GET)
                .andExpect(status().isNotFound());
    }

    // --- 4.4 consulta pelo espectador ---

    @Test
    void consultaPorCodigoDeEspectador() throws Exception {
        JsonNode criada = corpo(postMatch("Time A", "Time B", 3));
        String code = criada.get("spectatorCode").asText();

        mvc.perform(get("/api/matches/watch/" + code))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(criada.get("id").asLong()));

        mvc.perform(get("/api/matches/watch/ZZZZ9999"))
                .andExpect(status().isNotFound());
    }

    // --- sessão de controle por código + PIN ---

    @Test
    void sessaoDeControlePorCodigoEPin() throws Exception {
        JsonNode criada = corpo(postMatch("Time A", "Time B", 3));
        String code = criada.get("spectatorCode").asText();
        String pin = criada.get("adminPin").asText();

        mvc.perform(post("/api/matches/control-session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"spectatorCode\":\"" + code + "\",\"adminPin\":\"" + pin + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(criada.get("id").asLong()));

        mvc.perform(post("/api/matches/control-session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"spectatorCode\":\"" + code + "\",\"adminPin\":\"000000\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/matches/control-session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"spectatorCode\":\"ZZZZ9999\",\"adminPin\":\"" + pin + "\"}"))
                .andExpect(status().isNotFound());
    }

    // --- 4.5 início ---

    @Test
    void iniciaPartidaTransicionandoParaLive() throws Exception {
        JsonNode criada = corpo(postMatch("Time A", "Time B", 3));
        long id = criada.get("id").asLong();
        String pin = criada.get("adminPin").asText();

        comPin("/api/matches/" + id + "/start", pin, HttpMethod.POST)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LIVE"))
                .andExpect(jsonPath("$.servingTeam").value("A"));

        // segunda tentativa: conflito
        comPin("/api/matches/" + id + "/start", pin, HttpMethod.POST)
                .andExpect(status().isConflict());

        // PIN errado: proibido
        JsonNode outra = corpo(postMatch("Time C", "Time D", 3));
        comPin("/api/matches/" + outra.get("id").asLong() + "/start", "999999", HttpMethod.POST)
                .andExpect(status().isForbidden());
    }

    // --- helpers ---

    private ResultActions postMatch(String teamA, String teamB, Integer format) throws Exception {
        return mvc.perform(post("/api/matches")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"teamAName": %s, "teamBName": %s, "matchFormat": %s}
                        """.formatted(
                        teamA == null ? "null" : "\"%s\"".formatted(teamA),
                        teamB == null ? "null" : "\"%s\"".formatted(teamB),
                        format == null ? "null" : format)));
    }

    private ResultActions comPin(String path, String pin, HttpMethod method) throws Exception {
        var request = method == HttpMethod.POST
                ? post(path)
                : get(path);
        if (pin != null) {
            request = request.header("X-Match-Pin", pin);
        }
        return mvc.perform(request);
    }

    private JsonNode corpo(ResultActions actions) throws Exception {
        return mapper.readTree(actions.andReturn().getResponse().getContentAsString());
    }
}

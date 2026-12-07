package br.com.vitalis.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class IndicadoresApiTest {
    @Autowired
    private MockMvc api;

    @Autowired
    private MongoTemplate mongo;

    @AfterEach
    void limpaDadosCriadosPelosTestesDeIndicadores() {
        for (String colecao : mongo.getCollectionNames()) {
            if (!colecao.equals("migracoes") && !colecao.startsWith("system.")) {
                mongo.getCollection(colecao).deleteMany(new Document());
            }
        }
    }

    @Test
    void calculaTotaisDosQuatroIndicadores() throws Exception {
        long pacienteId = cadastrarPaciente("Paciente indicador", "930.000.000-01");
        long pacienteInternadoId = cadastrarPaciente("Paciente internado", "931.000.000-02");
        long profissionalId = cadastrarClinico();
        long cirurgiaoId = cadastrarCirurgiao();
        long quartoId = cadastrarQuarto();
        long salaId = cadastrarSala();
        LocalDate amanha = LocalDate.now().plusDays(1);

        String consultaConcluida = api.perform(post("/consultas").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"ROTINA","pacienteId":%d,"profissionalId":%d,
                                 "data":"%s","horario":"10:00","motivo":"Indicadores"}
                                """.formatted(pacienteId, profissionalId, amanha)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        api.perform(patch(consultaConcluida + "/realizar")).andExpect(status().isOk());
        api.perform(patch(consultaConcluida + "/concluir").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacoes\":\"Concluída\"}"))
                .andExpect(status().isOk());

        api.perform(post("/consultas").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"ROTINA","pacienteId":%d,"profissionalId":%d,
                                 "data":"%s","horario":"11:00","motivo":"Consulta futura"}
                                """.formatted(pacienteId, profissionalId, amanha.plusDays(2))))
                .andExpect(status().isCreated());

        api.perform(post("/emergencias").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pacienteId":%d,"profissionalId":%d,"prioridade":"ALTA"}
                                """.formatted(pacienteId, profissionalId)))
                .andExpect(status().isCreated());

        api.perform(post("/cirurgias").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pacienteId":%d,"cirurgiaoId":%d,"salaId":%d,
                                 "descricao":"Procedimento indicador","tipo":"Eletiva",
                                 "dataHoraPrevista":"%s","duracaoMinutos":90,
                                 "observacoesPreOperatorias":"Jejum"}
                                """.formatted(pacienteId, cirurgiaoId, salaId,
                                LocalDate.now().plusDays(5).atTime(9, 0))))
                .andExpect(status().isCreated());

        api.perform(post("/internacoes").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pacienteId":%d,"profissionalId":%d,"quartoId":%d,
                                 "dataPrevistaAlta":"%s","observacoes":"Em observação"}
                                """.formatted(pacienteInternadoId, profissionalId, quartoId,
                                LocalDate.now().plusDays(2))))
                .andExpect(status().isCreated());

        api.perform(get("/indicadores").param("inicio", amanha.toString()).param("fim", amanha.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consultasRealizadasNoPeriodo").value(1))
                .andExpect(jsonPath("$.atendimentosPorModalidade.CONSULTA").value(2))
                .andExpect(jsonPath("$.atendimentosPorModalidade.EMERGENCIA").value(1))
                .andExpect(jsonPath("$.atendimentosPorModalidade.CIRURGIA").value(1))
                .andExpect(jsonPath("$.atendimentosPorModalidade.INTERNACAO").value(1))
                .andExpect(jsonPath("$.quartosDisponiveis").value(1))
                .andExpect(jsonPath("$.quartosOcupados").value(1))
                .andExpect(jsonPath("$.atendimentosPorProfissional[0].profissionalId").value(profissionalId))
                .andExpect(jsonPath("$.atendimentosPorProfissional[0].total").value(4))
                .andExpect(jsonPath("$.atendimentosPorProfissional[1].profissionalId").value(cirurgiaoId))
                .andExpect(jsonPath("$.atendimentosPorProfissional[1].total").value(1));
    }

    @Test
    void retornaZeroQuandoOPeriodoNaoTemConsultasConcluidas() throws Exception {
        LocalDate periodoSemResultados = LocalDate.of(2000, 1, 1);
        api.perform(get("/indicadores").param("inicio", periodoSemResultados.toString())
                        .param("fim", periodoSemResultados.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consultasRealizadasNoPeriodo").value(0));
    }

    @Test
    void rejeitaPeriodoComFimAnteriorAoInicio() throws Exception {
        api.perform(get("/indicadores").param("inicio", "2026-12-10").param("fim", "2026-12-09"))
                .andExpect(status().isBadRequest());
    }

    private long cadastrarPaciente(String nome, String cpf) throws Exception {
        String location = api.perform(post("/pacientes").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"%s","cpf":"%s"}
                                """.formatted(nome, cpf)))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }

    private long cadastrarClinico() throws Exception {
        String location = api.perform(post("/profissionais").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoria":"CLINICO_GERAL","nome":"Dra Indicadores",
                                 "registro":"CRM-IND-%d","telefone":"555-0100","email":"indicadores@example.com"}
                                """.formatted(System.nanoTime())))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }

    private long cadastrarCirurgiao() throws Exception {
        String location = api.perform(post("/profissionais").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoria":"CIRURGIAO","nome":"Cirurgião indicador",
                                 "registro":"CRM-CIR-%d","telefone":"555-0101",
                                 "email":"cirurgiao@example.com","areaCirurgica":"Cirurgia geral"}
                                """.formatted(System.nanoTime())))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }

    private long cadastrarQuarto() throws Exception {
        String location = api.perform(post("/quartos").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numero":"IND-%d","andar":"1","tipo":"ENFERMARIA","capacidade":2}
                                """.formatted(System.nanoTime())))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }

    private long cadastrarSala() throws Exception {
        String location = api.perform(post("/salas").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numero":"SALA-IND-%d","andar":"2"}
                                """.formatted(System.nanoTime())))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }
}

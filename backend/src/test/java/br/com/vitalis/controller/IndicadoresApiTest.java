package br.com.vitalis.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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

    @Test
    void calculaTotaisDosQuatroIndicadores() throws Exception {
        long pacienteId = cadastrarPaciente("930.000.000-01");
        long profissionalId = cadastrarClinico();
        cadastrarQuarto();
        LocalDate amanha = LocalDate.now().plusDays(1);

        String caminho = api.perform(post("/consultas").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tipo":"ROTINA","pacienteId":%d,"profissionalId":%d,
                                 "data":"%s","horario":"10:00","motivo":"Indicadores"}
                                """.formatted(pacienteId, profissionalId, amanha)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        api.perform(patch(caminho + "/realizar")).andExpect(status().isOk());
        api.perform(patch(caminho + "/concluir").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"observacoes\":\"Concluída\"}"))
                .andExpect(status().isOk());

        api.perform(get("/indicadores").param("inicio", amanha.toString()).param("fim", amanha.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consultasRealizadasNoPeriodo").value(1))
                .andExpect(jsonPath("$.atendimentosPorModalidade.CONSULTA").value(1))
                .andExpect(jsonPath("$.atendimentosPorModalidade.EMERGENCIA").value(0))
                .andExpect(jsonPath("$.atendimentosPorModalidade.CIRURGIA").value(0))
                .andExpect(jsonPath("$.atendimentosPorModalidade.INTERNACAO").value(0))
                .andExpect(jsonPath("$.quartosDisponiveis").value(1))
                .andExpect(jsonPath("$.quartosOcupados").value(0))
                .andExpect(jsonPath("$.atendimentosPorProfissional[0].profissionalId").value(profissionalId))
                .andExpect(jsonPath("$.atendimentosPorProfissional[0].total").value(1));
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

    private long cadastrarPaciente(String cpf) throws Exception {
        String location = api.perform(post("/pacientes").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome":"Paciente indicador","cpf":"%s"}
                                """.formatted(cpf)))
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

    private void cadastrarQuarto() throws Exception {
        api.perform(post("/quartos").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numero":"IND-%d","andar":"1","tipo":"ENFERMARIA","capacidade":3}
                                """.formatted(System.nanoTime())))
                .andExpect(status().isCreated());
    }
}

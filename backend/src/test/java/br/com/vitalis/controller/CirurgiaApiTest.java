package br.com.vitalis.controller;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import br.com.vitalis.exceptions.AtendimentoIndisponivelException;
import br.com.vitalis.exceptions.ProfissionalIncompativelException;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class CirurgiaApiTest {
    private final LocalDateTime amanha = LocalDateTime.now().plusDays(1).truncatedTo(ChronoUnit.HOURS).withHour(8);

    @Autowired
    private MockMvc api;

    @Test
    void agendaCirurgiaReservandoASalaEConcluiProcedimento() throws Exception {
        long paciente = paciente("Ana Cirurgia", "911.000.000-01");
        long cirurgiao = cirurgiao("CRM CIR-1");
        long sala = sala("SC-101");

        String caminho = agendar(paciente, cirurgiao, sala, amanha, 120,
                ", \"observacoesPreOperatorias\": \"Jejum de 8 horas\"")
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.status").value("AGENDADO"))
                .andExpect(jsonPath("$.paciente.id").value(paciente))
                .andExpect(jsonPath("$.profissional.registro").value("CRM CIR-1"))
                .andExpect(jsonPath("$.observacoesPreOperatorias").value("Jejum de 8 horas"))
                .andExpect(jsonPath("$.reservaSala.sala.numero").value("SC-101"))
                .andExpect(jsonPath("$.reservaSala.status").value("ATIVA"))
                .andReturn().getResponse().getHeader("Location");

        api.perform(get("/salas/" + sala + "/reservas").param("ativas", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        api.perform(patch(caminho + "/concluir"))
                .andExpect(status().isConflict());
        api.perform(patch(caminho + "/iniciar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$.dataHoraEfetiva").isNotEmpty());
        api.perform(put(caminho + "/observacoes-pos-operatorias").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\": \"Sem intercorrências\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.observacoesPosOperatorias").value("Sem intercorrências"));
        api.perform(patch(caminho + "/concluir"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDO"));
        api.perform(patch(caminho + "/cancelar"))
                .andExpect(status().isConflict());

        api.perform(get(caminho))
                .andExpect(jsonPath("$.status").value("CONCLUIDO"))
                .andExpect(jsonPath("$.reservaSala.status").value("ATIVA"));
        api.perform(get("/cirurgias").param("pacienteId", String.valueOf(paciente)))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void impedeReservasSobrepostasECancelamentoLiberaASala() throws Exception {
        long cirurgiao = cirurgiao("CRM CIR-2");
        long outroCirurgiao = cirurgiao("CRM CIR-3");
        long sala = sala("SC-102");
        long outraSala = sala("SC-103");
        long primeiroPaciente = paciente("Primeiro Sala", "912.000.000-01");
        long segundoPaciente = paciente("Segundo Sala", "912.000.000-02");

        String primeira = agendar(primeiroPaciente, cirurgiao, sala, amanha, 120, "")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");

        agendar(segundoPaciente, outroCirurgiao, sala, amanha.plusMinutes(60), 60, "")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("A sala SC-102 já está reservada nesse horário."))
                .andExpect(resultado -> assertInstanceOf(
                        AtendimentoIndisponivelException.class, resultado.getResolvedException()));
        agendar(segundoPaciente, cirurgiao, outraSala, amanha.plusMinutes(30), 60, "")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("O profissional já possui um atendimento neste horário."))
                .andExpect(resultado -> assertInstanceOf(
                        AtendimentoIndisponivelException.class, resultado.getResolvedException()));
        agendar(segundoPaciente, outroCirurgiao, sala, amanha.plusMinutes(120), 60, "")
                .andExpect(status().isCreated());
        api.perform(get("/cirurgias").param("pacienteId", String.valueOf(segundoPaciente)))
                .andExpect(jsonPath("$.length()").value(1));

        api.perform(get("/salas/disponiveis").param("inicio", amanha.toString())
                        .param("fim", amanha.plusMinutes(60).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.numero == 'SC-102')]").isEmpty())
                .andExpect(jsonPath("$[?(@.numero == 'SC-103')].numero").value("SC-103"));

        api.perform(patch(primeira + "/cancelar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"))
                .andExpect(jsonPath("$.reservaSala.status").value("CANCELADA"));
        api.perform(get("/salas/disponiveis").param("inicio", amanha.toString())
                        .param("fim", amanha.plusMinutes(60).toString()))
                .andExpect(jsonPath("$[?(@.numero == 'SC-102')].numero").value("SC-102"));
        agendar(primeiroPaciente, outroCirurgiao, sala, amanha, 60, "")
                .andExpect(status().isCreated());
    }

    @Test
    void exigeCirurgiaoSalaEDataFutura() throws Exception {
        long paciente = paciente("Regras Cirurgia", "913.000.000-01");
        long cirurgiao = cirurgiao("CRM CIR-4");
        long clinico = criar("/profissionais", """
                {"categoria": "CLINICO_GERAL", "nome": "Paula Mendes", "registro": "CRM CIR-5",
                 "telefone": "555-0100", "email": "paula@example.com"}
                """);
        long sala = sala("SC-104");

        agendar(paciente, clinico, sala, amanha, 60, "")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("O procedimento cirúrgico exige um cirurgião responsável."))
                .andExpect(resultado -> assertInstanceOf(
                        ProfissionalIncompativelException.class, resultado.getResolvedException()));
        agendar(paciente, cirurgiao, 9999, amanha, 60, "")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Sala 9999 não encontrada."));
        agendar(paciente, cirurgiao, sala, LocalDateTime.now().minusDays(1).withNano(0), 60, "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("A cirurgia precisa ser agendada para uma data futura."));
        agendar(paciente, cirurgiao, sala, amanha, 0, "")
                .andExpect(status().isBadRequest());
        api.perform(get("/salas/" + sala + "/reservas"))
                .andExpect(jsonPath("$").isEmpty());
        api.perform(get("/cirurgias/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Cirurgia 9999 não encontrada."));
    }

    @Test
    void validaCadastroDeSala() throws Exception {
        sala("SC-105");
        api.perform(post("/salas").contentType(MediaType.APPLICATION_JSON).content("{\"numero\": \" sc-105 \"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Já existe uma sala com o número sc-105."));
        api.perform(post("/salas").contentType(MediaType.APPLICATION_JSON).content("{\"andar\": \"2\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Preencha o campo Número da sala."));
        api.perform(get("/salas/disponiveis").param("inicio", amanha.toString()).param("fim", amanha.toString()))
                .andExpect(status().isBadRequest());
    }

    private ResultActions agendar(long paciente, long cirurgiao, long sala, LocalDateTime inicio, int duracao,
                                  String outrosCampos) throws Exception {
        String corpo = """
                {"pacienteId": %d, "cirurgiaoId": %d, "salaId": %d, "descricao": "Apendicectomia",
                 "tipo": "Eletiva", "dataHoraPrevista": "%s", "duracaoMinutos": %d%s}
                """.formatted(paciente, cirurgiao, sala, inicio, duracao, outrosCampos);
        return api.perform(post("/cirurgias").contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private long paciente(String nome, String cpf) throws Exception {
        return criar("/pacientes", "{\"nome\": \"%s\", \"cpf\": \"%s\"}".formatted(nome, cpf));
    }

    private long cirurgiao(String registro) throws Exception {
        return criar("/profissionais", """
                {"categoria": "CIRURGIAO", "nome": "Ana Costa", "registro": "%s", "telefone": "555-0101",
                 "email": "ana@example.com", "areaCirurgica": "Cirurgia geral"}
                """.formatted(registro));
    }

    private long sala(String numero) throws Exception {
        return criar("/salas", "{\"numero\": \"%s\", \"andar\": \"2\"}".formatted(numero));
    }

    private long criar(String caminho, String corpo) throws Exception {
        String location = api.perform(post(caminho).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }
}

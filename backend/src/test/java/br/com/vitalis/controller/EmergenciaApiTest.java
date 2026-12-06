package br.com.vitalis.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class EmergenciaApiTest {
    @Autowired
    private MockMvc api;

    @Test
    void registraIniciaEConcluiEmergenciaNoHistoricoDoPaciente() throws Exception {
        long paciente = paciente("Lucas Emergencia", "901.000.000-01");
        long profissional = profissional("CRM EMG-1", true);

        String caminho = registrar(paciente, profissional, "CRITICA", ", \"observacoes\": \"Dor torácica\"")
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.prioridade").value("CRITICA"))
                .andExpect(jsonPath("$.status").value("AGUARDANDO_AVALIACAO"))
                .andExpect(jsonPath("$.paciente.id").value(paciente))
                .andExpect(jsonPath("$.profissional.registro").value("CRM EMG-1"))
                .andExpect(jsonPath("$.observacoes[0]").value("Dor torácica"))
                .andReturn().getResponse().getHeader("Location");

        api.perform(patch(caminho + "/concluir"))
                .andExpect(status().isConflict());
        api.perform(patch(caminho + "/iniciar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EM_ANDAMENTO"))
                .andExpect(jsonPath("$.dataHoraInicio").isNotEmpty());
        api.perform(post(caminho + "/observacoes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\": \"ECG realizado\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.observacoes[1]").value("ECG realizado"));
        api.perform(patch(caminho + "/concluir"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDO"));
        api.perform(post(caminho + "/observacoes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\": \"Retorno\"}"))
                .andExpect(status().isConflict());

        api.perform(get(caminho))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDO"))
                .andExpect(jsonPath("$.observacoes.length()").value(2));
        api.perform(get("/emergencias").param("pacienteId", String.valueOf(paciente)))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void listaAFilaPorPrioridade() throws Exception {
        long profissional = profissional("CRM EMG-2", true);
        registrar(paciente("Fila Baixa", "902.000.000-01"), profissional, "BAIXA", "")
                .andExpect(status().isCreated());
        registrar(paciente("Fila Critica", "902.000.000-02"), profissional, "CRITICA", "")
                .andExpect(status().isCreated());
        registrar(paciente("Fila Alta", "902.000.000-03"), profissional, "ALTA", "")
                .andExpect(status().isCreated());

        api.perform(get("/emergencias").param("status", "AGUARDANDO_AVALIACAO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].prioridade").value("CRITICA"))
                .andExpect(jsonPath("$[?(@.paciente.nome == 'Fila Baixa')].prioridade").value("BAIXA"));
    }

    @Test
    void exigeReferenciasEEstadosValidos() throws Exception {
        long paciente = paciente("Emergencia Regras", "903.000.000-01");
        long disponivel = profissional("CRM EMG-3", true);
        long indisponivel = profissional("CRM EMG-4", false);

        registrar(paciente, disponivel, null, "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Preencha o campo Prioridade."));
        registrar(9999, disponivel, "ALTA", "")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Paciente 9999 não encontrado."));
        registrar(paciente, indisponivel, "ALTA", "")
                .andExpect(status().isConflict());
        api.perform(patch("/pacientes/" + paciente + "/situacao").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativo\": false}"))
                .andExpect(status().isOk());
        registrar(paciente, disponivel, "ALTA", "")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Paciente inativo não pode ser atendido na emergência."));
        api.perform(get("/emergencias/9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Emergência 9999 não encontrada."));
    }

    private ResultActions registrar(long paciente, long profissional, String prioridade, String outrosCampos)
            throws Exception {
        String valorPrioridade = prioridade == null ? "null" : "\"" + prioridade + "\"";
        String corpo = """
                {"pacienteId": %d, "profissionalId": %d, "prioridade": %s%s}
                """.formatted(paciente, profissional, valorPrioridade, outrosCampos);
        return api.perform(post("/emergencias").contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private long paciente(String nome, String cpf) throws Exception {
        return criar("/pacientes", "{\"nome\": \"%s\", \"cpf\": \"%s\"}".formatted(nome, cpf));
    }

    private long profissional(String registro, boolean disponivel) throws Exception {
        return criar("/profissionais", """
                {"categoria": "CLINICO_GERAL", "nome": "Paula Mendes", "registro": "%s",
                 "telefone": "555-0100", "email": "paula@example.com", "disponivel": %b}
                """.formatted(registro, disponivel));
    }

    private long criar(String caminho, String corpo) throws Exception {
        String location = api.perform(post(caminho).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }
}

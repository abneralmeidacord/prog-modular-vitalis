package br.com.vitalis.controller;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import br.com.vitalis.exceptions.AtendimentoIndisponivelException;
import br.com.vitalis.exceptions.ProfissionalIncompativelException;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ConsultaApiTest {
    @Autowired
    private MockMvc api;

    @Test
    void criaConsultaDeRotinaEConcluiAtendimento() throws Exception {
        long profissionalId = cadastrarClinico();

        String caminho = api.perform(post("/consultas")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "tipo": "ROTINA",
                          "pacienteId": %d,
                          "profissionalId": %d,
                          "data": "2026-11-10",
                          "horario": "10:30",
                          "motivo": "Acompanhamento"
                        }
                        """.formatted(cadastrarPaciente("12345678907"), profissionalId)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.consulta.status").value("AGENDADA"))
                .andExpect(jsonPath("$.consulta.pacienteId").isNumber())
                .andReturn()
                .getResponse()
                .getHeader("Location");

        api.perform(patch(caminho + "/confirmar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consulta.status").value("CONFIRMADA"));

        api.perform(patch(caminho + "/realizar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consulta.status").value("EM_ATENDIMENTO"));

        api.perform(patch(caminho + "/concluir")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"observacoes": "Paciente orientado"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consulta.status").value("CONCLUIDA"))
                .andExpect(jsonPath("$.consulta.observacoes")
                        .value("Paciente orientado"));

        api.perform(get(caminho))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.consulta.status").value("CONCLUIDA"));
    }

    @Test
    void aceitaConsultaEspecializadaComAreaCompativel() throws Exception {
        long profissionalId = cadastrarEspecialista();

        api.perform(post("/consultas")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "tipo": "ESPECIALIZADA",
                          "pacienteId": %d,
                          "profissionalId": %d,
                          "data": "2026-11-11",
                          "horario": "11:00",
                          "motivo": "Avaliação cardíaca",
                          "especialidade": "Cardiologia"
                        }
                        """.formatted(cadastrarPaciente("12345678908"), profissionalId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.consulta.especialidade")
                        .value("Cardiologia"));
    }

    @Test
    void rejeitaModalidadeOuEspecialidadeIncompativel() throws Exception {
        long clinicoId = cadastrarClinico();

        api.perform(post("/consultas")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "tipo": "ESPECIALIZADA",
                          "pacienteId": %d,
                          "profissionalId": %d,
                          "data": "2026-11-11",
                          "horario": "11:00",
                          "motivo": "Avaliação",
                          "especialidade": "Cardiologia"
                        }
                        """.formatted(cadastrarPaciente("12345678909"), clinicoId)))
                .andExpect(status().isConflict())
                .andExpect(resultado -> assertInstanceOf(
                        ProfissionalIncompativelException.class, resultado.getResolvedException()));

        long especialistaId = cadastrarEspecialista();

        api.perform(post("/consultas")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "tipo": "ESPECIALIZADA",
                          "pacienteId": %d,
                          "profissionalId": %d,
                          "data": "2026-11-11",
                          "horario": "11:30",
                          "motivo": "Avaliação",
                          "especialidade": "Neurologia"
                        }
                        """.formatted(cadastrarPaciente("12345678910"), especialistaId)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("A especialidade da consulta não corresponde à área do profissional."))
                .andExpect(resultado -> assertInstanceOf(
                        ProfissionalIncompativelException.class, resultado.getResolvedException()));
    }

    @Test
    void rejeitaDadosInvalidosEIdsInexistentes() throws Exception {
        long clinicoId = cadastrarClinico();

        api.perform(post("/consultas")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "tipo": "ROTINA",
                          "pacienteId": 0,
                          "profissionalId": %d,
                          "data": "2026-11-10",
                          "horario": "10:30",
                          "motivo": "Acompanhamento"
                        }
                        """.formatted(clinicoId)))
                .andExpect(status().isBadRequest());

        api.perform(post("/consultas")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "tipo": "ROTINA",
                          "pacienteId": 7,
                          "profissionalId": 999999,
                          "data": "2026-11-10",
                          "horario": "10:30",
                          "motivo": "Acompanhamento"
                        }
                        """))
                .andExpect(status().isNotFound());

        api.perform(post("/consultas")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"tipo":"ROTINA","pacienteId":999999,"profissionalId":%d,
                         "data":"2026-11-10","horario":"10:30","motivo":"Retorno"}
                        """.formatted(clinicoId)))
                .andExpect(status().isNotFound());

        api.perform(get("/consultas/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void naoPermiteConcluirConsultaCanceladaPelaApi() throws Exception {
        long clinicoId = cadastrarClinico();

        String caminho = api.perform(post("/consultas")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "tipo": "ROTINA",
                          "pacienteId": %d,
                          "profissionalId": %d,
                          "data": "2026-11-12",
                          "horario": "09:00",
                          "motivo": "Retorno"
                        }
                        """.formatted(cadastrarPaciente("12345678911"), clinicoId)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getHeader("Location");

        api.perform(patch(caminho + "/cancelar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consulta.status").value("CANCELADA"));

        api.perform(patch(caminho + "/concluir")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"observacoes": "Não deve concluir"}
                        """))
                .andExpect(status().isConflict());
    }

    @Test
    void impedeDoisAgendamentosParaOMesmoProfissionalEHorario() throws Exception {
        long clinicoId = cadastrarClinico();
        long pacienteId = cadastrarPaciente("12345678912");
        long outroPacienteId = cadastrarPaciente("12345678913");

        criarConsulta(pacienteId, clinicoId, "09:00");
        agendarConsulta(outroPacienteId, clinicoId, "09:00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("O profissional já possui um atendimento neste horário."))
                .andExpect(resultado -> assertInstanceOf(
                        AtendimentoIndisponivelException.class, resultado.getResolvedException()));
        api.perform(get("/consultas").param("pacienteId", String.valueOf(outroPacienteId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void impedeDoisAgendamentosParaOMesmoPacienteComProfissionaisDiferentes() throws Exception {
        long pacienteId = cadastrarPaciente("12345678914");
        long outroClinicoId = cadastrarClinico();
        criarConsulta(pacienteId, cadastrarClinico(), "09:00");

        agendarConsulta(pacienteId, outroClinicoId, "09:00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("O paciente já possui um atendimento neste horário."))
                .andExpect(resultado -> assertInstanceOf(
                        AtendimentoIndisponivelException.class, resultado.getResolvedException()));
        criarConsulta(pacienteId, outroClinicoId, "09:30");
    }

    @Test
    void rejeitaProfissionalIndisponivel() throws Exception {
        long pacienteId = cadastrarPaciente("12345678915");
        long profissionalId = cadastrarProfissional("CLINICO_GERAL", ", \"disponivel\": false");

        agendarConsulta(pacienteId, profissionalId, "09:00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("O profissional selecionado não está disponível."))
                .andExpect(resultado -> assertInstanceOf(
                        AtendimentoIndisponivelException.class, resultado.getResolvedException()));
    }

    @Test
    void reagendaSemConflitarConsigoEMantemHorarioAposTentativaRejeitada() throws Exception {
        long pacienteId = cadastrarPaciente("12345678916");
        long outroPacienteId = cadastrarPaciente("12345678917");
        long clinicoId = cadastrarClinico();
        String caminho = criarConsulta(pacienteId, clinicoId, "09:00");
        criarConsulta(outroPacienteId, clinicoId, "10:00");
        criarConsulta(pacienteId, cadastrarClinico(), "11:00");

        reagendar(caminho, "09:00").andExpect(status().isOk());
        reagendar(caminho, "10:00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("O profissional já possui um atendimento neste horário."));
        reagendar(caminho, "11:00")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("O paciente já possui um atendimento neste horário."));
        api.perform(get(caminho))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consulta.horario").value("09:00:00"));

        reagendar(caminho, "12:00")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consulta.horario").value("12:00:00"));
        criarConsulta(outroPacienteId, clinicoId, "09:00");
        agendarConsulta(outroPacienteId, clinicoId, "12:00").andExpect(status().isConflict());
    }

    @Test
    void liberaHorarioAposCancelamentoOuNaoComparecimento() throws Exception {
        long pacienteId = cadastrarPaciente("12345678918");
        long clinicoId = cadastrarClinico();
        String cancelada = criarConsulta(pacienteId, clinicoId, "09:00");
        api.perform(patch(cancelada + "/cancelar")).andExpect(status().isOk());
        String ausente = criarConsulta(pacienteId, clinicoId, "09:00");
        api.perform(patch(ausente + "/nao-compareceu")).andExpect(status().isOk());
        criarConsulta(pacienteId, clinicoId, "09:00");
    }

    private String criarConsulta(long pacienteId, long profissionalId, String horario) throws Exception {
        return agendarConsulta(pacienteId, profissionalId, horario)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
    }

    private ResultActions agendarConsulta(long pacienteId, long profissionalId, String horario) throws Exception {
        return api.perform(post("/consultas").contentType(MediaType.APPLICATION_JSON).content("""
                {"tipo":"ROTINA","pacienteId":%d,"profissionalId":%d,
                 "data":"2026-11-13","horario":"%s","motivo":"Retorno"}
                """.formatted(pacienteId, profissionalId, horario)));
    }

    private ResultActions reagendar(String caminho, String horario) throws Exception {
        return api.perform(patch(caminho + "/reagendar").contentType(MediaType.APPLICATION_JSON).content("""
                {"data":"2026-11-13","horario":"%s"}
                """.formatted(horario)));
    }

    private long cadastrarPaciente(String cpf) throws Exception {
        String localizacao = api.perform(post("/pacientes")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"nome":"Paciente de teste","cpf":"%s"}
                        """.formatted(cpf)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        return Long.parseLong(localizacao.substring(localizacao.lastIndexOf('/') + 1));
    }

    private long cadastrarClinico() throws Exception {
        return cadastrarProfissional(
                "CLINICO_GERAL",
                "");
    }

    private long cadastrarEspecialista() throws Exception {
        return cadastrarProfissional(
                "ESPECIALISTA",
                ", \"especialidade\": \"Cardiologia\"");
    }

    private long cadastrarProfissional(
            String categoria,
            String camposDaCategoria) throws Exception {

        String registro = "CRM " + System.nanoTime();

        String localizacao = api.perform(post("/profissionais")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "categoria": "%s",
                          "nome": "Paula Mendes",
                          "registro": "%s",
                          "telefone": "555-0100",
                          "email": "paula@example.com"%s
                        }
                        """.formatted(
                        categoria,
                        registro,
                        camposDaCategoria)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getHeader("Location");

        return Long.parseLong(
                localizacao.substring(localizacao.lastIndexOf('/') + 1));
    }
        @Autowired
        private MockMvc api;

        @Test
        void criaConsultaDeRotinaEConcluiAtendimento() throws Exception {
                long profissionalId = cadastrarClinico();

                String caminho = api.perform(post("/consultas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "tipo": "ROTINA",
                                                  "pacienteId": %d,
                                                  "profissionalId": %d,
                                                  "data": "2026-11-10",
                                                  "horario": "10:30",
                                                  "motivo": "Acompanhamento"
                                                }
                                                """.formatted(cadastrarPaciente("12345678907"), profissionalId)))
                                .andExpect(status().isCreated())
                                .andExpect(header().exists("Location"))
                                .andExpect(jsonPath("$.consulta.status").value("AGENDADA"))
                                .andExpect(jsonPath("$.consulta.pacienteId").isNumber())
                                .andReturn()
                                .getResponse()
                                .getHeader("Location");

                api.perform(patch(caminho + "/confirmar"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.consulta.status").value("CONFIRMADA"));

                api.perform(patch(caminho + "/realizar"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.consulta.status").value("EM_ATENDIMENTO"));

                api.perform(patch(caminho + "/concluir")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"observacoes": "Paciente orientado"}
                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.consulta.status").value("CONCLUIDA"))
                                .andExpect(jsonPath("$.consulta.observacoes")
                                                .value("Paciente orientado"));

                api.perform(get(caminho))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").isNotEmpty())
                                .andExpect(jsonPath("$.consulta.status").value("CONCLUIDA"));
        }

        @Test
        void combinaFiltrosDePacienteSituacaoEProfissional() throws Exception {
                long pacienteId = cadastrarPaciente("12345678913");
                long outroPacienteId = cadastrarPaciente("12345678914");
                long clinicoId = cadastrarClinico();
                long outroClinicoId = cadastrarClinico();

                api.perform(post("/consultas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "tipo": "ROTINA",
                                                  "pacienteId": %d,
                                                  "profissionalId": %d,
                                                  "data": "2026-11-14",
                                                  "horario": "09:00",
                                                  "motivo": "Consulta correspondente"
                                                }
                                                """.formatted(pacienteId, clinicoId)))
                                .andExpect(status().isCreated());

                api.perform(post("/consultas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "tipo": "ROTINA",
                                                  "pacienteId": %d,
                                                  "profissionalId": %d,
                                                  "data": "2026-11-14",
                                                  "horario": "10:00",
                                                  "motivo": "Profissional diferente"
                                                }
                                                """.formatted(pacienteId, outroClinicoId)))
                                .andExpect(status().isCreated());

                api.perform(post("/consultas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "tipo": "ROTINA",
                                                  "pacienteId": %d,
                                                  "profissionalId": %d,
                                                  "data": "2026-11-14",
                                                  "horario": "11:00",
                                                  "motivo": "Paciente diferente"
                                                }
                                                """.formatted(outroPacienteId, clinicoId)))
                                .andExpect(status().isCreated());

                api.perform(get("/consultas")
                                .param("pacienteId", String.valueOf(pacienteId))
                                .param("situacao", "AGENDADO")
                                .param("profissionalId", String.valueOf(clinicoId)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.length()").value(1))
                                .andExpect(jsonPath("$[0].consulta.motivo")
                                                .value("Consulta correspondente"));
        }

        @Test
        void aceitaConsultaEspecializadaComAreaCompativel() throws Exception {
                long profissionalId = cadastrarEspecialista();

                api.perform(post("/consultas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "tipo": "ESPECIALIZADA",
                                                  "pacienteId": %d,
                                                  "profissionalId": %d,
                                                  "data": "2026-11-11",
                                                  "horario": "11:00",
                                                  "motivo": "Avaliação cardíaca",
                                                  "especialidade": "Cardiologia"
                                                }
                                                """.formatted(cadastrarPaciente("12345678908"), profissionalId)))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.consulta.especialidade")
                                                .value("Cardiologia"));
        }

        @Test
        void rejeitaModalidadeOuEspecialidadeIncompativel() throws Exception {
                long clinicoId = cadastrarClinico();

                api.perform(post("/consultas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "tipo": "ESPECIALIZADA",
                                                  "pacienteId": %d,
                                                  "profissionalId": %d,
                                                  "data": "2026-11-11",
                                                  "horario": "11:00",
                                                  "motivo": "Avaliação",
                                                  "especialidade": "Cardiologia"
                                                }
                                                """.formatted(cadastrarPaciente("12345678909"), clinicoId)))
                                .andExpect(status().isConflict());

                long especialistaId = cadastrarEspecialista();

                api.perform(post("/consultas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "tipo": "ESPECIALIZADA",
                                                  "pacienteId": %d,
                                                  "profissionalId": %d,
                                                  "data": "2026-11-11",
                                                  "horario": "11:30",
                                                  "motivo": "Avaliação",
                                                  "especialidade": "Neurologia"
                                                }
                                                """.formatted(cadastrarPaciente("12345678910"), especialistaId)))
                                .andExpect(status().isConflict());
        }

        @Test
        void rejeitaDadosInvalidosEIdsInexistentes() throws Exception {
                long clinicoId = cadastrarClinico();

                api.perform(post("/consultas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "tipo": "ROTINA",
                                                  "pacienteId": 0,
                                                  "profissionalId": %d,
                                                  "data": "2026-11-10",
                                                  "horario": "10:30",
                                                  "motivo": "Acompanhamento"
                                                }
                                                """.formatted(clinicoId)))
                                .andExpect(status().isBadRequest());

                api.perform(post("/consultas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "tipo": "ROTINA",
                                                  "pacienteId": 7,
                                                  "profissionalId": 999999,
                                                  "data": "2026-11-10",
                                                  "horario": "10:30",
                                                  "motivo": "Acompanhamento"
                                                }
                                                """))
                                .andExpect(status().isNotFound());

                api.perform(post("/consultas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"tipo":"ROTINA","pacienteId":999999,"profissionalId":%d,
                                                 "data":"2026-11-10","horario":"10:30","motivo":"Retorno"}
                                                """.formatted(clinicoId)))
                                .andExpect(status().isNotFound());

                api.perform(get("/consultas/999999"))
                                .andExpect(status().isNotFound());
        }

        @Test
        void naoPermiteConcluirConsultaCanceladaPelaApi() throws Exception {
                long clinicoId = cadastrarClinico();

                String caminho = api.perform(post("/consultas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "tipo": "ROTINA",
                                                  "pacienteId": %d,
                                                  "profissionalId": %d,
                                                  "data": "2026-11-12",
                                                  "horario": "09:00",
                                                  "motivo": "Retorno"
                                                }
                                                """.formatted(cadastrarPaciente("12345678911"), clinicoId)))
                                .andExpect(status().isCreated())
                                .andReturn()
                                .getResponse()
                                .getHeader("Location");

                api.perform(patch(caminho + "/cancelar"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.consulta.status").value("CANCELADA"));

                api.perform(patch(caminho + "/concluir")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"observacoes": "Não deve concluir"}
                                                """))
                                .andExpect(status().isConflict());
        }

        @Test
        void impedeDoisAgendamentosParaOMesmoProfissionalEHorario() throws Exception {
                long clinicoId = cadastrarClinico();
                long pacienteId = cadastrarPaciente("12345678912");
                String dados = """
                                {"tipo":"ROTINA","pacienteId":%d,"profissionalId":%d,
                                 "data":"2026-11-13","horario":"09:00","motivo":"Retorno"}
                                """.formatted(pacienteId, clinicoId);

                api.perform(post("/consultas").contentType(MediaType.APPLICATION_JSON).content(dados))
                                .andExpect(status().isCreated());
                api.perform(post("/consultas").contentType(MediaType.APPLICATION_JSON).content(dados))
                                .andExpect(status().isConflict());
                api.perform(get("/consultas").param("pacienteId", String.valueOf(pacienteId)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.length()").value(1));
        }

        private long cadastrarPaciente(String cpf) throws Exception {
                String localizacao = api.perform(post("/pacientes")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {"nome":"Paciente de teste","cpf":"%s"}
                                                """.formatted(cpf)))
                                .andExpect(status().isCreated())
                                .andReturn().getResponse().getHeader("Location");
                return Long.parseLong(localizacao.substring(localizacao.lastIndexOf('/') + 1));
        }

        private long cadastrarClinico() throws Exception {
                return cadastrarProfissional(
                                "CLINICO_GERAL",
                                "");
        }

        private long cadastrarEspecialista() throws Exception {
                return cadastrarProfissional(
                                "ESPECIALISTA",
                                ", \"especialidade\": \"Cardiologia\"");
        }

        private long cadastrarProfissional(
                        String categoria,
                        String camposDaCategoria) throws Exception {

                String registro = "CRM " + System.nanoTime();

                String localizacao = api.perform(post("/profissionais")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "categoria": "%s",
                                                  "nome": "Paula Mendes",
                                                  "registro": "%s",
                                                  "telefone": "555-0100",
                                                  "email": "paula@example.com"%s
                                                }
                                                """.formatted(
                                                categoria,
                                                registro,
                                                camposDaCategoria)))
                                .andExpect(status().isCreated())
                                .andReturn()
                                .getResponse()
                                .getHeader("Location");

                return Long.parseLong(
                                localizacao.substring(localizacao.lastIndexOf('/') + 1));
        }
}

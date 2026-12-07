package br.com.vitalis.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;

import br.com.vitalis.document.AtendimentoEmergencialDocument;
import br.com.vitalis.document.InternacaoDocument;
import br.com.vitalis.document.PacienteDocument;
import br.com.vitalis.document.ProcedimentoCirurgicoDocument;
import br.com.vitalis.entity.Atendimento;
import br.com.vitalis.entity.AtendimentoEmergencial;
import br.com.vitalis.entity.Cirurgiao;
import br.com.vitalis.entity.Internacao;
import br.com.vitalis.entity.Paciente;
import br.com.vitalis.entity.ProcedimentoCirurgico;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.entity.Quarto;
import br.com.vitalis.exceptions.ConflitoException;
import br.com.vitalis.migration.ExecutorMigracoes;
import br.com.vitalis.model.CadastroInternacao;
import br.com.vitalis.model.CadastroPaciente;
import br.com.vitalis.model.CadastroProfissional;
import br.com.vitalis.model.CadastroQuarto;
import br.com.vitalis.model.ConcluirConsultaRequest;
import br.com.vitalis.model.ConsultaRegistrada;
import br.com.vitalis.model.CriarConsultaRequest;
import br.com.vitalis.model.ObservacaoInternacao;
import br.com.vitalis.model.PrioridadeEmergencia;
import br.com.vitalis.model.StatusAtendimento;
import br.com.vitalis.model.TipoConsulta;
import br.com.vitalis.model.TipoQuarto;
import br.com.vitalis.service.ConsultaService;
import br.com.vitalis.service.InternacaoService;
import br.com.vitalis.service.PacienteService;
import br.com.vitalis.service.ProfissionalService;
import br.com.vitalis.service.QuartoService;

/**
 * Grava registros relacionados no MongoDB configurado e os lê de volta. Os services não guardam estado
 * entre chamadas, então cada leitura vem do banco, como depois de reiniciar o backend.
 */
@SpringBootTest
@ActiveProfiles("test")
class PersistenciaMongoTest {
    @Autowired
    private PacienteService pacienteService;
    @Autowired
    private ProfissionalService profissionalService;
    @Autowired
    private QuartoService quartoService;
    @Autowired
    private InternacaoService internacaoService;
    @Autowired
    private ConsultaService consultaService;
    @Autowired
    private InternacaoRepository internacoes;
    @Autowired
    private PacienteRepository pacientes;
    @Autowired
    private AtendimentoEmergencialRepository emergencias;
    @Autowired
    private ProcedimentoCirurgicoRepository cirurgias;
    @Autowired
    private SequenciaRepository sequencias;
    @Autowired
    private MongoTemplate mongo;

    @Test
    void aplicaAsMigracoesVersionadas() {
        Document v1 = mongo.getCollection(ExecutorMigracoes.COLECAO).find(new Document("_id", 1)).first();

        assertTrue(v1 != null, "A migração V1 deveria estar registrada.");
        assertTrue(mongo.collectionExists(PacienteDocument.COLECAO));
        assertTrue(mongo.collectionExists(InternacaoDocument.COLECAO));
    }

    @Test
    void gravaELeInternacaoComPacienteProfissionalEQuarto() {
        long paciente = paciente("Rafael Persistido", "801.000.000-01");
        long profissional = clinico("CRM BD-1");
        Quarto quarto = quarto("BD-501", TipoQuarto.ENFERMARIA, 2);

        Internacao criada = internacaoService.internar(new CadastroInternacao(paciente, profissional,
                quarto.getId(), LocalDate.now().plusDays(3), "Em observação"));
        internacaoService.registrarObservacao(criada.getId(), new ObservacaoInternacao("Sem intercorrências"));

        InternacaoDocument gravada = internacoes.findById(criada.getId()).orElseThrow();
        assertEquals(paciente, gravada.getPacienteId());
        assertEquals(profissional, gravada.getProfissionalId());
        assertEquals((long) quarto.getId(), gravada.getQuartoId());
        assertTrue(gravada.isAtiva());

        Internacao lida = internacaoService.buscar(criada.getId());
        assertNotSame(criada, lida);
        assertEquals("Rafael Persistido", lida.getPaciente().getNome());
        assertTrue(lida.getPaciente().isInternado());
        assertSame(lida, lida.getPaciente().getHistoricoMedico().getInternacaoAtiva().orElseThrow());
        assertEquals("CRM BD-1", lida.getProfissional().getRegistro());
        assertEquals(1, lida.getQuarto().getOcupados());
        assertEquals(LocalDate.now().plusDays(3), lida.getDataPrevistaAlta());
        assertEquals(List.of("Em observação", "Sem intercorrências"), lida.getObservacoes());

        internacaoService.registrarAlta(criada.getId(), null);

        Paciente depoisDaAlta = pacienteService.buscar(paciente);
        assertFalse(depoisDaAlta.isInternado());
        assertEquals(1, depoisDaAlta.getHistoricoMedico().getInternacoesRealizadas().size());
        assertEquals(0, quartoService.buscar(quarto.getId()).getOcupados());
    }

    @Test
    void gravaELeConsultaComProfissionalEPaciente() {
        long paciente = paciente("Mariana Persistida", "802.000.000-01");
        long profissional = clinico("CRM BD-2");
        LocalDate data = LocalDate.now().plusDays(5);

        ConsultaRegistrada criada = consultaService.cadastrar(new CriarConsultaRequest(TipoConsulta.ROTINA,
                paciente, profissional, data, LocalTime.of(9, 30), "Retorno", null));
        consultaService.confirmar(criada.id());

        ConsultaRegistrada lida = consultaService.listar(paciente, null, null).get(0);
        assertEquals(criada.id(), lida.id());
        assertEquals(paciente, lida.consulta().getPacienteId());
        assertEquals(profissional, lida.consulta().getProfissional().getId());
        assertEquals(data, lida.consulta().getData());
        assertEquals(LocalTime.of(9, 30), lida.consulta().getHorario());
        assertEquals(StatusAtendimento.CONFIRMADO, lida.consulta().getStatus());
    }

    @Test
    void remontaConsultasRealizadasNoHistoricoDoPaciente() {
        long paciente = paciente("Beatriz Persistida", "987.654.321-00");
        long profissional = clinico("CRM BD-7");
        ConsultaRegistrada criada = consultaService.cadastrar(new CriarConsultaRequest(TipoConsulta.ROTINA,
                paciente, profissional, LocalDate.now().plusDays(2), LocalTime.of(10, 0), "Retorno", null));

        consultaService.realizar(criada.id());
        consultaService.concluir(criada.id(), new ConcluirConsultaRequest("Exames solicitados"));

        Paciente lido = pacienteService.buscar(paciente);
        assertEquals(1, lido.getHistoricoMedico().getConsultasRealizadas().size());
        assertEquals(StatusAtendimento.CONCLUIDO,
                lido.getHistoricoMedico().getConsultasRealizadas().get(0).getStatus());
        assertEquals(List.of("Exames solicitados"), lido.getHistoricoMedico().getInformacoesRelevantes());
    }

    @Test
    void internacaoRejeitadaNaoDeixaAlteracaoParcial() {
        long profissional = clinico("CRM BD-3");
        Quarto quarto = quarto("BD-503", TipoQuarto.ISOLAMENTO, 1);
        long ocupante = paciente("Ocupante", "803.000.000-01");
        long recusado = paciente("Recusado", "803.000.000-02");
        internacaoService.internar(new CadastroInternacao(ocupante, profissional, quarto.getId(), null, null));

        assertThrows(ConflitoException.class, () -> internacaoService.internar(
                new CadastroInternacao(recusado, profissional, quarto.getId(), null, null)));

        assertEquals(1, quartoService.buscar(quarto.getId()).getOcupados());
        assertTrue(internacoes.findByPacienteIdOrderByIdAsc(recusado).isEmpty());
        assertFalse(pacienteService.buscar(recusado).isInternado());
    }

    @Test
    void indicesDoBancoBarramDuplicidades() {
        long paciente = paciente("Duplicado", "804.000.000-01");
        long profissional = clinico("CRM BD-4");
        long quarto = quarto("BD-504", TipoQuarto.ENFERMARIA, 2).getId();
        Internacao ativa = internacaoService.internar(new CadastroInternacao(paciente, profissional, quarto, null,
                null));

        Paciente copia = new Paciente(sequencias.proximoId(PacienteDocument.COLECAO), "Outro nome",
                "804.000.000-01", null, null, null, null, null);
        assertThrows(DuplicateKeyException.class, () -> pacientes.insert(PacienteDocument.de(copia)));

        Internacao segunda = Internacao.restaurar(sequencias.proximoId(InternacaoDocument.COLECAO),
                pacienteService.buscar(paciente), ativa.getProfissional(), ativa.getQuarto(),
                LocalDateTime.now().withNano(0), null, null, List.of());
        assertThrows(DuplicateKeyException.class, () -> internacoes.insert(InternacaoDocument.de(segunda)));
    }

    @Test
    void gravaELeEmergenciaECirurgiaNoHistoricoDoPaciente() {
        long pacienteId = paciente("Lucas Persistido", "805.000.000-01");
        Paciente paciente = pacienteService.buscar(pacienteId);
        Profissional clinico = profissionalService.buscar(clinico("CRM BD-5"));
        Cirurgiao cirurgiao = (Cirurgiao) profissionalService.cadastrar(new CadastroProfissional(
                Profissional.Categoria.CIRURGIAO, "Ana Costa", "CRM BD-6", "555-0101", "ana@example.com",
                true, null, "Cirurgia geral"));

        AtendimentoEmergencial emergencia = new AtendimentoEmergencial(
                sequencias.proximoId(AtendimentoEmergencialDocument.COLECAO), paciente, clinico,
                PrioridadeEmergencia.ALTA);
        emergencia.iniciar(LocalDateTime.now().withNano(0));
        emergencias.save(AtendimentoEmergencialDocument.de(emergencia));

        ProcedimentoCirurgico cirurgia = new ProcedimentoCirurgico(
                sequencias.proximoId(ProcedimentoCirurgicoDocument.COLECAO), paciente, cirurgiao,
                "Apendicectomia", "Eletiva", LocalDateTime.now().plusDays(1).withNano(0));
        cirurgia.registrarObservacoesPreOperatorias("Jejum de 8 horas");
        cirurgias.save(ProcedimentoCirurgicoDocument.de(cirurgia));

        List<Atendimento> historico = pacienteService.buscar(pacienteId).getHistoricoMedico().getAtendimentos();
        assertEquals(2, historico.size());
        AtendimentoEmergencial emergenciaLida = assertInstanceOf(AtendimentoEmergencial.class, historico.get(0));
        assertEquals(PrioridadeEmergencia.ALTA, emergenciaLida.getPrioridade());
        assertEquals(StatusAtendimento.EM_ANDAMENTO, emergenciaLida.getStatus());
        ProcedimentoCirurgico cirurgiaLida = assertInstanceOf(ProcedimentoCirurgico.class, historico.get(1));
        assertEquals("CRM BD-6", cirurgiaLida.getProfissional().getRegistro());
        assertEquals("Jejum de 8 horas", cirurgiaLida.getObservacoesPreOperatorias());
        assertEquals(StatusAtendimento.AGENDADO, cirurgiaLida.getStatus());
    }

    private long paciente(String nome, String cpf) {
        return pacienteService.cadastrar(new CadastroPaciente(nome, cpf, null, null, null, null, null)).getId();
    }

    private long clinico(String registro) {
        return profissionalService.cadastrar(new CadastroProfissional(Profissional.Categoria.CLINICO_GERAL,
                "Paula Mendes", registro, "555-0100", "paula@example.com", true, null, null)).getId();
    }

    private Quarto quarto(String numero, TipoQuarto tipo, int capacidade) {
        return quartoService.cadastrar(new CadastroQuarto(numero, "5", tipo, capacidade));
    }
}

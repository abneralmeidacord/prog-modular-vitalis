package br.com.vitalis.service;

import static br.com.vitalis.service.AgendaService.Modalidade.CONSULTA;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.vitalis.document.ConsultaDocument;
import br.com.vitalis.entity.ClinicoGeral;
import br.com.vitalis.entity.Consulta;
import br.com.vitalis.entity.ConsultaEspecializada;
import br.com.vitalis.entity.ConsultaRotina;
import br.com.vitalis.entity.Especialista;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.exceptions.ConsultaNaoEncontradaException;
import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.exceptions.ProfissionalIncompativelException;
import br.com.vitalis.mapper.MapeadorDominio;
import br.com.vitalis.model.ConcluirConsultaRequest;
import br.com.vitalis.model.ConsultaRegistrada;
import br.com.vitalis.model.CriarConsultaRequest;
import br.com.vitalis.model.PeriodoAgenda;
import br.com.vitalis.model.ReagendarConsultaRequest;
import br.com.vitalis.model.Validacao;
import br.com.vitalis.service.AgendaService.Referencia;
import br.com.vitalis.repository.ConsultaRepository;
import br.com.vitalis.repository.SequenciaRepository;

@Service
@Transactional
public class ConsultaService {
    private final ProfissionalService profissionalService;
    private final PacienteService pacienteService;
    private final AgendaService agenda;
    private final Map<Long, Consulta> consultas = new LinkedHashMap<>();
    private long proximoId = 1;

    public ConsultaService(ProfissionalService profissionalService, PacienteService pacienteService,
                           AgendaService agenda) {
        this.profissionalService = profissionalService;
        this.pacienteService = pacienteService;
        this.agenda = agenda;
    private final ConsultaRepository consultas;
    private final SequenciaRepository sequencias;
    private final MapeadorDominio mapeador;

    public ConsultaService(ProfissionalService profissionalService, PacienteService pacienteService,
                           ConsultaRepository consultas, SequenciaRepository sequencias,
                           MapeadorDominio mapeador) {
        this.profissionalService = profissionalService;
        this.pacienteService = pacienteService;
        this.consultas = consultas;
        this.sequencias = sequencias;
        this.mapeador = mapeador;
    }

    public ConsultaRegistrada cadastrar(CriarConsultaRequest request) {
        if (request == null || request.tipo() == null) {
            throw new DadosInvalidosException("Tipo de consulta é obrigatório.");
        }

        Profissional profissional = profissionalService.buscar(request.profissionalId());
        Validacao.pacienteObrigatorio(request.pacienteId());
        pacienteService.buscar(request.pacienteId());

        Consulta consulta = switch (request.tipo()) {
            case ROTINA -> criarConsultaRotina(request, profissional);
            case ESPECIALIZADA -> criarConsultaEspecializada(request, profissional);
        };

        long id = proximoId;
        PeriodoAgenda periodo = PeriodoAgenda.pontual(consulta.getDataHoraInicio());
        return agenda.reservar(new Referencia(CONSULTA, id), consulta.getPacienteId(), profissional, periodo, () -> {
            consultas.put(id, consulta);
            proximoId++;
            return registrar(id, consulta);
        });
        validarHorario(profissional.getId(), consulta.getDataHoraInicio(), null);
        long id = sequencias.proximoId(ConsultaDocument.COLECAO);

        return salvar(id, consulta);
    }

    @Transactional(readOnly = true)
    public List<ConsultaRegistrada> listar(Long pacienteId, StatusAtendimento situacao, Long profissionalId) {
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        Predicate<Consulta> criterio = consulta -> pacienteId == null || consulta.getPacienteId() == pacienteId;
        if (situacao != null) {
            criterio = criterio.and(consulta -> consulta.getStatus() == situacao);
        }
        if (profissionalId != null) {
            criterio = criterio.and(consulta -> consulta.getProfissional().getId() == profissionalId);
        }
        Predicate<Consulta> filtro = criterio;
        List<ConsultaDocument> documentos = consultas.findAllByOrderByIdAsc();
        return documentos.stream()
                .map(documento -> Map.entry(documento, leitura.consulta(documento)))
                .filter(entrada -> filtro.test(entrada.getValue()))
                .map(entrada -> registrar(entrada.getKey().getId(), entrada.getValue()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ConsultaRegistrada buscar(long id) {
        return registrar(id, exigirConsulta(id));
    }

    public ConsultaRegistrada confirmar(long id) {
        Consulta consulta = exigirConsulta(id);
        consulta.confirmar();
        return salvar(id, consulta);
    }

    public ConsultaRegistrada reagendar(
            long id,
            ReagendarConsultaRequest request) {

        if (request == null) {
            throw new DadosInvalidosException(
                    "Nova data e novo horário são obrigatórios.");
        }

        Consulta consulta = exigirConsulta(id);
        LocalDateTime novoInicio = consulta.validarReagendamento(request.data(), request.horario());
        return agenda.reservar(new Referencia(CONSULTA, id), consulta.getPacienteId(),
                consulta.getProfissional(), PeriodoAgenda.pontual(novoInicio), () -> {
                    consulta.reagendar(request.data(), request.horario());
                    return registrar(id, consulta);
                });
        if (request.data() != null && request.horario() != null) {
            validarHorario(consulta.getProfissional().getId(), LocalDateTime.of(request.data(), request.horario()), id);
        }
        consulta.reagendar(request.data(), request.horario());
        return salvar(id, consulta);
    }

    public ConsultaRegistrada realizar(long id) {
        Consulta consulta = exigirConsulta(id);
        consulta.realizar();
        return salvar(id, consulta);
    }

    public ConsultaRegistrada concluir(
            long id,
            ConcluirConsultaRequest request) {

        if (request == null) {
            throw new DadosInvalidosException(
                    "As observações da consulta são obrigatórias.");
        }

        Consulta consulta = exigirConsulta(id);
        consulta.concluir(request.observacoes());
        return salvar(id, consulta);
    }

    public ConsultaRegistrada cancelar(long id) {
        Consulta consulta = exigirConsulta(id);
        return agenda.liberar(new Referencia(CONSULTA, id), () -> {
            consulta.cancelar();
            return registrar(id, consulta);
        });
        consulta.cancelar();
        return salvar(id, consulta);
    }

    public ConsultaRegistrada registrarNaoComparecimento(long id) {
        Consulta consulta = exigirConsulta(id);
        return agenda.liberar(new Referencia(CONSULTA, id), () -> {
            consulta.registrarNaoComparecimento();
            return registrar(id, consulta);
        });
        consulta.registrarNaoComparecimento();
        return salvar(id, consulta);
    }

    private void validarHorario(long profissionalId, LocalDateTime horario, Long consultaReagendada) {
        boolean ocupado = consultas.existsByProfissionalIdAndDataHoraInicioAndOcupaAgendaTrueAndIdNot(
                profissionalId, horario, consultaReagendada == null ? 0L : consultaReagendada);
        if (ocupado) {
            throw new ConsultaConflitoException("O profissional já possui uma consulta neste horário.");
        }
    }

    private Consulta criarConsultaRotina(
            CriarConsultaRequest request,
            Profissional profissional) {

        if (!(profissional instanceof ClinicoGeral clinico)) {
            throw new ProfissionalIncompativelException(
                    "Consulta de rotina exige um clínico geral.");
        }

        return new ConsultaRotina(
                request.pacienteId(),
                clinico,
                request.data(),
                request.horario(),
                request.motivo());
    }

    private Consulta criarConsultaEspecializada(
            CriarConsultaRequest request,
            Profissional profissional) {

        if (!(profissional instanceof Especialista especialista)) {
            throw new ProfissionalIncompativelException(
                    "Consulta especializada exige um especialista.");
        }

        return new ConsultaEspecializada(
                request.pacienteId(),
                especialista,
                request.data(),
                request.horario(),
                request.motivo(),
                request.especialidade());
    }

    private Consulta exigirConsulta(long id) {
        ConsultaDocument documento = consultas.findById(id)
                .orElseThrow(() -> new ConsultaNaoEncontradaException(id));
        return mapeador.leitura().consulta(documento);
    }

    private ConsultaRegistrada salvar(long id, Consulta consulta) {
        consultas.save(ConsultaDocument.de(id, consulta));
        return registrar(id, consulta);
    }

    private ConsultaRegistrada registrar(long id, Consulta consulta) {
        return new ConsultaRegistrada(id, consulta);
    }
}

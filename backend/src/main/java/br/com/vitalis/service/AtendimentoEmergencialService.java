package br.com.vitalis.service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;

import br.com.vitalis.entity.AtendimentoEmergencial;
import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.exceptions.RecursoNaoEncontradoException;
import br.com.vitalis.model.CadastroEmergencia;
import br.com.vitalis.model.PrioridadeEmergencia;
import br.com.vitalis.model.StatusAtendimento;

@Service
public class AtendimentoEmergencialService {
    public static final Comparator<AtendimentoEmergencial> ORDEM_PRIORIDADE =
            Comparator.comparingInt((AtendimentoEmergencial atendimento) ->
                    atendimento.getPrioridade().ordinal()).reversed()
                    .thenComparingLong(AtendimentoEmergencial::getId);

    private final Map<Long, AtendimentoEmergencial> atendimentos = new ConcurrentHashMap<>();
    private final AtomicLong proximoId = new AtomicLong(1);
    private final PacienteService pacienteService;
    private final ProfissionalService profissionalService;

    public AtendimentoEmergencialService(PacienteService pacienteService, ProfissionalService profissionalService) {
        this.pacienteService = pacienteService;
        this.profissionalService = profissionalService;
    }

    public AtendimentoEmergencial cadastrar(CadastroEmergencia cadastro) {
        if (cadastro == null || cadastro.pacienteId() == null || cadastro.profissionalId() == null
                || cadastro.prioridade() == null) {
            throw new DadosInvalidosException("Paciente, profissional e prioridade são obrigatórios.");
        }
        var paciente = pacienteService.buscar(cadastro.pacienteId());
        var profissional = profissionalService.buscar(cadastro.profissionalId());
        if (!paciente.isAtivo()) {
            throw new DadosInvalidosException("Não é possível registrar emergência para paciente inativo.");
        }
        if (!profissional.isDisponivel()) {
            throw new DadosInvalidosException("O profissional selecionado não está disponível.");
        }

        long id = proximoId.getAndIncrement();
        var atendimento = new AtendimentoEmergencial(id, paciente, profissional, cadastro.prioridade());
        atendimentos.put(id, atendimento);
        return atendimento;
    }

    public List<AtendimentoEmergencial> listar(PrioridadeEmergencia prioridade, StatusAtendimento status,
                                                Long pacienteId, Long profissionalId) {
        Stream<AtendimentoEmergencial> resultado = atendimentos.values().stream();
        if (prioridade != null) resultado = resultado.filter(a -> a.getPrioridade() == prioridade);
        if (status != null) resultado = resultado.filter(a -> a.getStatus() == status);
        if (pacienteId != null) resultado = resultado.filter(a -> a.getPaciente().getId() == pacienteId);
        if (profissionalId != null) resultado = resultado.filter(a -> a.getProfissional().getId() == profissionalId);
        return resultado.sorted(ORDEM_PRIORIDADE).toList();
    }

    public AtendimentoEmergencial buscar(long id) {
        AtendimentoEmergencial atendimento = atendimentos.get(id);
        if (atendimento == null) {
            throw new RecursoNaoEncontradoException("Atendimento emergencial " + id + " não encontrado.");
        }
        return atendimento;
    }

    public AtendimentoEmergencial iniciar(long id) {
        AtendimentoEmergencial atendimento = buscar(id);
        atendimento.iniciar(LocalDateTime.now());
        return atendimento;
    }

    public AtendimentoEmergencial concluir(long id) {
        AtendimentoEmergencial atendimento = buscar(id);
        atendimento.concluir();
        return atendimento;
    }
}

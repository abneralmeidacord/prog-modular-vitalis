package br.com.vitalis.service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.vitalis.document.AtendimentoEmergencialDocument;
import br.com.vitalis.entity.AtendimentoEmergencial;
import br.com.vitalis.entity.Paciente;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.exceptions.RecursoNaoEncontradoException;
import br.com.vitalis.mapper.MapeadorDominio;
import br.com.vitalis.model.CadastroEmergencia;
import br.com.vitalis.model.ObservacaoAtendimento;
import br.com.vitalis.model.PrioridadeEmergencia;
import br.com.vitalis.model.StatusAtendimento;
import br.com.vitalis.model.Validacao;
import br.com.vitalis.repository.AtendimentoEmergencialRepository;
import br.com.vitalis.repository.SequenciaRepository;

@Service
@Transactional
public class AtendimentoEmergencialService {
    public static final Comparator<AtendimentoEmergencial> ORDEM_PRIORIDADE =
            Comparator.comparingInt((AtendimentoEmergencial atendimento) ->
                    atendimento.getPrioridade().ordinal()).reversed()
                    .thenComparingLong(AtendimentoEmergencial::getId);

    private final AtendimentoEmergencialRepository atendimentos;
    private final SequenciaRepository sequencias;
    private final MapeadorDominio mapeador;

    public AtendimentoEmergencialService(AtendimentoEmergencialRepository atendimentos,
                                         SequenciaRepository sequencias, MapeadorDominio mapeador) {
        this.atendimentos = atendimentos;
        this.sequencias = sequencias;
        this.mapeador = mapeador;
    }

    public AtendimentoEmergencial cadastrar(CadastroEmergencia cadastro) {
        if (cadastro == null || cadastro.pacienteId() == null || cadastro.profissionalId() == null
                || cadastro.prioridade() == null) {
            throw new DadosInvalidosException("Paciente, profissional e prioridade são obrigatórios.");
        }
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        Paciente paciente = leitura.paciente(cadastro.pacienteId());
        Profissional profissional = leitura.profissional(cadastro.profissionalId());
        if (!paciente.isAtivo()) {
            throw new DadosInvalidosException("Não é possível registrar emergência para paciente inativo.");
        }
        if (!profissional.isDisponivel()) {
            throw new DadosInvalidosException("O profissional selecionado não está disponível.");
        }

        long id = sequencias.proximoId(AtendimentoEmergencialDocument.COLECAO);
        var atendimento = new AtendimentoEmergencial(id, paciente, profissional, cadastro.prioridade());
        paciente.getHistoricoMedico().adicionarAtendimento(atendimento);
        return salvar(atendimento);
    }

    @Transactional(readOnly = true)
    public List<AtendimentoEmergencial> listar(PrioridadeEmergencia prioridade, StatusAtendimento status,
                                                Long pacienteId, Long profissionalId) {
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        Stream<AtendimentoEmergencial> resultado = atendimentos.findAllByOrderByIdAsc().stream()
                .map(leitura::emergencia);
        if (prioridade != null) resultado = resultado.filter(a -> a.getPrioridade() == prioridade);
        if (status != null) resultado = resultado.filter(a -> a.getStatus() == status);
        if (pacienteId != null) resultado = resultado.filter(a -> a.getPaciente().getId() == pacienteId);
        if (profissionalId != null) resultado = resultado.filter(a -> a.getProfissional().getId() == profissionalId);
        return resultado.sorted(ORDEM_PRIORIDADE).toList();
    }

    @Transactional(readOnly = true)
    public AtendimentoEmergencial buscar(long id) {
        AtendimentoEmergencialDocument documento = atendimentos.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Atendimento emergencial " + id + " não encontrado."));
        return mapeador.leitura().emergencia(documento);
    }

    public AtendimentoEmergencial iniciar(long id) {
        AtendimentoEmergencial atendimento = buscar(id);
        atendimento.iniciar(LocalDateTime.now().withNano(0));
        return salvar(atendimento);
    }

    public AtendimentoEmergencial concluir(long id) {
        AtendimentoEmergencial atendimento = buscar(id);
        atendimento.concluir();
        return salvar(atendimento);
    }

    public AtendimentoEmergencial registrarObservacao(long id, ObservacaoAtendimento observacao) {
        AtendimentoEmergencial atendimento = buscar(id);
        atendimento.registrarObservacao(Validacao.obrigatorio(observacao, "Observação").texto());
        return salvar(atendimento);
    }

    private AtendimentoEmergencial salvar(AtendimentoEmergencial atendimento) {
        atendimentos.save(AtendimentoEmergencialDocument.de(atendimento));
        return atendimento;
    }
}

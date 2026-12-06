package br.com.vitalis.service;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.vitalis.document.AtendimentoEmergencialDocument;
import br.com.vitalis.entity.AtendimentoEmergencial;
import br.com.vitalis.entity.Paciente;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.exceptions.ConflitoException;
import br.com.vitalis.exceptions.RecursoNaoEncontradoException;
import br.com.vitalis.mapper.MapeadorDominio;
import br.com.vitalis.model.CadastroEmergencia;
import br.com.vitalis.model.InicioAtendimento;
import br.com.vitalis.model.ObservacaoAtendimento;
import br.com.vitalis.model.PrioridadeEmergencia;
import br.com.vitalis.model.StatusAtendimento;
import br.com.vitalis.model.Validacao;
import br.com.vitalis.repository.AtendimentoEmergencialRepository;
import br.com.vitalis.repository.SequenciaRepository;

@Service
@Transactional
public class EmergenciaService {
    /** Fila de atendimento: maior prioridade primeiro e, na mesma prioridade, quem chegou antes. */
    private static final Comparator<AtendimentoEmergencial> FILA = Comparator
            .comparing(AtendimentoEmergencial::getPrioridade, Comparator.reverseOrder())
            .thenComparingLong(AtendimentoEmergencial::getId);

    private final AtendimentoEmergencialRepository emergencias;
    private final SequenciaRepository sequencias;
    private final MapeadorDominio mapeador;

    public EmergenciaService(AtendimentoEmergencialRepository emergencias, SequenciaRepository sequencias,
                             MapeadorDominio mapeador) {
        this.emergencias = emergencias;
        this.sequencias = sequencias;
        this.mapeador = mapeador;
    }

    public AtendimentoEmergencial registrar(CadastroEmergencia cadastro) {
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        Paciente paciente = leitura.paciente(Validacao.obrigatorio(cadastro.pacienteId(), "Paciente"));
        Profissional profissional = leitura.profissional(
                Validacao.obrigatorio(cadastro.profissionalId(), "Profissional responsável"));
        PrioridadeEmergencia prioridade = Validacao.obrigatorio(cadastro.prioridade(), "Prioridade");
        if (!paciente.isAtivo()) {
            throw new ConflitoException("Paciente inativo não pode ser atendido na emergência.");
        }
        if (!profissional.isDisponivel()) {
            throw new ConflitoException("O profissional " + profissional.getNome() + " está indisponível.");
        }
        String observacao = Validacao.textoOpcional(cadastro.observacoes());

        AtendimentoEmergencial emergencia = new AtendimentoEmergencial(
                sequencias.proximoId(AtendimentoEmergencialDocument.COLECAO), paciente, profissional, prioridade);
        if (observacao != null) {
            emergencia.registrarObservacao(observacao);
        }
        paciente.getHistoricoMedico().adicionarAtendimento(emergencia);
        emergencias.save(AtendimentoEmergencialDocument.de(emergencia));
        return emergencia;
    }

    @Transactional(readOnly = true)
    public List<AtendimentoEmergencial> listar(Long pacienteId, StatusAtendimento status) {
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        return emergencias.findAllByOrderByIdAsc().stream()
                .filter(documento -> pacienteId == null || documento.getPacienteId() == pacienteId)
                .filter(documento -> status == null || documento.getStatus() == status)
                .map(leitura::emergencia)
                .sorted(FILA)
                .toList();
    }

    @Transactional(readOnly = true)
    public AtendimentoEmergencial buscar(long id) {
        AtendimentoEmergencialDocument documento = emergencias.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Emergência " + id + " não encontrada."));
        return mapeador.leitura().emergencia(documento);
    }

    public AtendimentoEmergencial iniciar(long id, InicioAtendimento inicio) {
        AtendimentoEmergencial emergencia = buscar(id);
        emergencia.iniciar(inicio == null || inicio.dataHora() == null ? agora() : inicio.dataHora());
        return salvar(emergencia);
    }

    public AtendimentoEmergencial concluir(long id) {
        AtendimentoEmergencial emergencia = buscar(id);
        emergencia.concluir();
        return salvar(emergencia);
    }

    public AtendimentoEmergencial registrarObservacao(long id, ObservacaoAtendimento observacao) {
        AtendimentoEmergencial emergencia = buscar(id);
        emergencia.registrarObservacao(Validacao.obrigatorio(observacao, "Observação").texto());
        return salvar(emergencia);
    }

    private AtendimentoEmergencial salvar(AtendimentoEmergencial emergencia) {
        emergencias.save(AtendimentoEmergencialDocument.de(emergencia));
        return emergencia;
    }

    private static LocalDateTime agora() {
        return LocalDateTime.now().withNano(0);
    }
}

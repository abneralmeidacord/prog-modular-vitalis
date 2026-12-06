package br.com.vitalis.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.vitalis.document.InternacaoDocument;
import br.com.vitalis.document.QuartoDocument;
import br.com.vitalis.entity.Internacao;
import br.com.vitalis.entity.Paciente;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.entity.Quarto;
import br.com.vitalis.exceptions.RecursoNaoEncontradoException;
import br.com.vitalis.mapper.MapeadorDominio;
import br.com.vitalis.model.AltaInternacao;
import br.com.vitalis.model.CadastroInternacao;
import br.com.vitalis.model.ObservacaoInternacao;
import br.com.vitalis.model.PrevisaoAltaInternacao;
import br.com.vitalis.model.Validacao;
import br.com.vitalis.repository.InternacaoRepository;
import br.com.vitalis.repository.QuartoRepository;
import br.com.vitalis.repository.SequenciaRepository;

/**
 * Internar e dar alta gravam a internação e a ocupação do quarto na mesma transação: se uma regra
 * rejeitar a operação, nenhum dos dois documentos é alterado.
 */
@Service
@Transactional
public class InternacaoService {
    private final InternacaoRepository internacoes;
    private final QuartoRepository quartos;
    private final SequenciaRepository sequencias;
    private final MapeadorDominio mapeador;

    public InternacaoService(InternacaoRepository internacoes, QuartoRepository quartos,
                             SequenciaRepository sequencias, MapeadorDominio mapeador) {
        this.internacoes = internacoes;
        this.quartos = quartos;
        this.sequencias = sequencias;
        this.mapeador = mapeador;
    }

    public Internacao internar(CadastroInternacao cadastro) {
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        Paciente paciente = leitura.paciente(Validacao.obrigatorio(cadastro.pacienteId(), "Paciente"));
        Profissional profissional = leitura.profissional(
                Validacao.obrigatorio(cadastro.profissionalId(), "Profissional responsável"));
        Quarto quarto = leitura.quarto(Validacao.obrigatorio(cadastro.quartoId(), "Quarto"));
        Internacao internacao = Internacao.internar(sequencias.proximoId(InternacaoDocument.COLECAO), paciente,
                profissional, quarto, agora(), cadastro.dataPrevistaAlta(), cadastro.observacoes());
        quartos.save(QuartoDocument.de(quarto));
        internacoes.save(InternacaoDocument.de(internacao));
        return internacao;
    }

    @Transactional(readOnly = true)
    public List<Internacao> listar(Boolean ativas, Long pacienteId, Long quartoId) {
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        return internacoes.findAllByOrderByIdAsc().stream()
                .filter(documento -> ativas == null || documento.isAtiva() == ativas)
                .filter(documento -> pacienteId == null || documento.getPacienteId() == pacienteId)
                .filter(documento -> quartoId == null || documento.getQuartoId() == quartoId)
                .map(leitura::internacao)
                .toList();
    }

    @Transactional(readOnly = true)
    public Internacao buscar(long id) {
        InternacaoDocument documento = internacoes.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Internação " + id + " não encontrada."));
        return mapeador.leitura().internacao(documento);
    }

    public Internacao preverAlta(long id, PrevisaoAltaInternacao previsao) {
        Internacao internacao = buscar(id);
        internacao.preverAlta(previsao.dataPrevistaAlta());
        internacoes.save(InternacaoDocument.de(internacao));
        return internacao;
    }

    public Internacao registrarAlta(long id, AltaInternacao alta) {
        Internacao internacao = buscar(id);
        internacao.registrarAlta(alta == null || alta.dataHora() == null ? agora() : alta.dataHora());
        quartos.save(QuartoDocument.de(internacao.getQuarto()));
        internacoes.save(InternacaoDocument.de(internacao));
        return internacao;
    }

    public Internacao registrarObservacao(long id, ObservacaoInternacao observacao) {
        Internacao internacao = buscar(id);
        internacao.registrarObservacao(observacao.texto());
        internacoes.save(InternacaoDocument.de(internacao));
        return internacao;
    }

    private static LocalDateTime agora() {
        return LocalDateTime.now().withNano(0);
    }
}

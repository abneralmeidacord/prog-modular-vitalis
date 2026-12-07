package br.com.vitalis.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.vitalis.document.ProcedimentoCirurgicoDocument;
import br.com.vitalis.document.ReservaSalaDocument;
import br.com.vitalis.document.SalaDocument;
import br.com.vitalis.entity.Cirurgiao;
import br.com.vitalis.entity.Paciente;
import br.com.vitalis.entity.ProcedimentoCirurgico;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.entity.ReservaSala;
import br.com.vitalis.entity.Sala;
import br.com.vitalis.exceptions.AtendimentoIndisponivelException;
import br.com.vitalis.exceptions.ConflitoException;
import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.exceptions.RecursoNaoEncontradoException;
import br.com.vitalis.exceptions.ProfissionalIncompativelException;
import br.com.vitalis.mapper.MapeadorDominio;
import br.com.vitalis.model.CadastroCirurgia;
import br.com.vitalis.model.InicioAtendimento;
import br.com.vitalis.model.ObservacaoAtendimento;
import br.com.vitalis.model.PeriodoAgenda;
import br.com.vitalis.model.StatusAtendimento;
import br.com.vitalis.model.Validacao;
import br.com.vitalis.repository.ProcedimentoCirurgicoRepository;
import br.com.vitalis.repository.ReservaSalaRepository;
import br.com.vitalis.repository.SequenciaRepository;

/**
 * Agendar uma cirurgia grava o procedimento e a reserva da sala na mesma transação; cancelar libera a
 * reserva junto. Se uma regra rejeitar a operação, nenhum dos dois documentos é alterado.
 *
 * <p>O intervalo reservado também entra na agenda comum: o cirurgião e o paciente não podem ter outro
 * atendimento (consulta ou cirurgia) que se sobreponha a ele.</p>
 */
@Service
@Transactional
public class CirurgiaService {
    private final ProcedimentoCirurgicoRepository cirurgias;
    private final ReservaSalaRepository reservas;
    private final SequenciaRepository sequencias;
    private final MapeadorDominio mapeador;
    private final MongoOperations mongo;
    private final AgendaService agenda;

    public CirurgiaService(ProcedimentoCirurgicoRepository cirurgias, ReservaSalaRepository reservas,
                           SequenciaRepository sequencias, MapeadorDominio mapeador, MongoOperations mongo,
                           AgendaService agenda) {
        this.cirurgias = cirurgias;
        this.reservas = reservas;
        this.sequencias = sequencias;
        this.mapeador = mapeador;
        this.mongo = mongo;
        this.agenda = agenda;
    }

    public ProcedimentoCirurgico agendar(CadastroCirurgia cadastro) {
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        Paciente paciente = leitura.paciente(Validacao.obrigatorio(cadastro.pacienteId(), "Paciente"));
        Profissional profissional = leitura.profissional(Validacao.obrigatorio(cadastro.cirurgiaoId(), "Cirurgião"));
        Sala sala = leitura.sala(Validacao.obrigatorio(cadastro.salaId(), "Sala"));
        if (!(profissional instanceof Cirurgiao cirurgiao)) {
            throw new ProfissionalIncompativelException("O procedimento cirúrgico exige um cirurgião responsável.");
        }
        String descricao = Validacao.textoObrigatorio(cadastro.descricao(), "Descrição");
        String tipo = Validacao.textoObrigatorio(cadastro.tipo(), "Tipo");
        LocalDateTime inicio = Validacao.obrigatorio(cadastro.dataHoraPrevista(), "Data e hora previstas");
        if (!inicio.isAfter(LocalDateTime.now())) {
            throw new DadosInvalidosException("A cirurgia precisa ser agendada para uma data futura.");
        }
        int duracao = Validacao.obrigatorio(cadastro.duracaoMinutos(), "Duração prevista");
        if (!paciente.isAtivo()) {
            throw new ConflitoException("Paciente inativo não pode ter cirurgia agendada.");
        }
        if (!cirurgiao.isDisponivel()) {
            throw new AtendimentoIndisponivelException("O cirurgião " + cirurgiao.getNome() + " está indisponível.");
        }

        ProcedimentoCirurgico cirurgia = new ProcedimentoCirurgico(
                sequencias.proximoId(ProcedimentoCirurgicoDocument.COLECAO), paciente, cirurgiao, descricao, tipo,
                inicio);
        ReservaSala reserva = ReservaSala.reservar(sequencias.proximoId(ReservaSalaDocument.COLECAO), sala, cirurgia,
                duracao);
        exigirSalaLivre(reserva);
        agenda.reservarHorario(new AgendaService.Referencia(AgendaService.Modalidade.CIRURGIA, cirurgia.getId()),
                paciente.getId(), cirurgiao, new PeriodoAgenda(reserva.getInicio(), reserva.getFim()));
        cirurgia.vincularReservaSala(reserva);
        String observacoesPre = Validacao.textoOpcional(cadastro.observacoesPreOperatorias());
        if (observacoesPre != null) {
            cirurgia.registrarObservacoesPreOperatorias(observacoesPre);
        }
        paciente.getHistoricoMedico().adicionarAtendimento(cirurgia);

        marcarNovaReserva(sala);
        reservas.save(ReservaSalaDocument.de(reserva));
        cirurgias.save(ProcedimentoCirurgicoDocument.de(cirurgia));
        return cirurgia;
    }

    @Transactional(readOnly = true)
    public List<ProcedimentoCirurgico> listar(Long pacienteId, StatusAtendimento status) {
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        return cirurgias.findAllByOrderByIdAsc().stream()
                .filter(documento -> pacienteId == null || documento.getPacienteId() == pacienteId)
                .filter(documento -> status == null || documento.getStatus() == status)
                .map(leitura::cirurgia)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProcedimentoCirurgico buscar(long id) {
        ProcedimentoCirurgicoDocument documento = cirurgias.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Cirurgia " + id + " não encontrada."));
        return mapeador.leitura().cirurgia(documento);
    }

    public ProcedimentoCirurgico iniciar(long id, InicioAtendimento inicio) {
        ProcedimentoCirurgico cirurgia = buscar(id);
        cirurgia.iniciar(inicio == null || inicio.dataHora() == null ? agora() : inicio.dataHora());
        return salvar(cirurgia);
    }

    public ProcedimentoCirurgico concluir(long id) {
        ProcedimentoCirurgico cirurgia = buscar(id);
        cirurgia.concluir();
        return salvar(cirurgia);
    }

    public ProcedimentoCirurgico cancelar(long id) {
        ProcedimentoCirurgico cirurgia = buscar(id);
        cirurgia.cancelar();
        if (cirurgia.getReservaSala() != null) {
            reservas.save(ReservaSalaDocument.de(cirurgia.getReservaSala()));
        }
        return salvar(cirurgia);
    }

    public ProcedimentoCirurgico registrarObservacoesPreOperatorias(long id, ObservacaoAtendimento observacao) {
        ProcedimentoCirurgico cirurgia = buscar(id);
        cirurgia.registrarObservacoesPreOperatorias(Validacao.obrigatorio(observacao, "Observação").texto());
        return salvar(cirurgia);
    }

    public ProcedimentoCirurgico registrarObservacoesPosOperatorias(long id, ObservacaoAtendimento observacao) {
        ProcedimentoCirurgico cirurgia = buscar(id);
        cirurgia.registrarObservacoesPosOperatorias(Validacao.obrigatorio(observacao, "Observação").texto());
        return salvar(cirurgia);
    }

    private void exigirSalaLivre(ReservaSala reserva) {
        if (reservas.existsBySalaIdAndStatusAndInicioLessThanAndFimGreaterThan(reserva.getSala().getId(),
                ReservaSala.Status.ATIVA, reserva.getFim(), reserva.getInicio())) {
            throw new AtendimentoIndisponivelException(
                    "A sala " + reserva.getSala().getNumero() + " já está reservada nesse horário.");
        }
    }

    /**
     * Altera o documento da sala dentro da transação. Se outra reserva para a mesma sala estiver sendo
     * gravada ao mesmo tempo, o MongoDB rejeita uma das duas, e a sala nunca fica com reservas sobrepostas.
     */
    private void marcarNovaReserva(Sala sala) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(sala.getId())),
                new Update().inc(SalaDocument.CAMPO_RESERVAS_REGISTRADAS, 1L), SalaDocument.class);
    }

    private ProcedimentoCirurgico salvar(ProcedimentoCirurgico cirurgia) {
        cirurgias.save(ProcedimentoCirurgicoDocument.de(cirurgia));
        return cirurgia;
    }

    private static LocalDateTime agora() {
        return LocalDateTime.now().withNano(0);
    }
}

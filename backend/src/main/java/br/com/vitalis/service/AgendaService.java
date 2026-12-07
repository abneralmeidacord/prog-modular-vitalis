package br.com.vitalis.service;

import java.util.List;

import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.vitalis.document.ConsultaDocument;
import br.com.vitalis.document.PacienteDocument;
import br.com.vitalis.document.ProcedimentoCirurgicoDocument;
import br.com.vitalis.document.ProfissionalDocument;
import br.com.vitalis.document.ReservaSalaDocument;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.entity.ReservaSala;
import br.com.vitalis.exceptions.AtendimentoIndisponivelException;
import br.com.vitalis.model.PeriodoAgenda;

/**
 * Agenda comum de consultas e cirurgias, conferida no banco de dados.
 *
 * <p>Um profissional não pode ter dois atendimentos no mesmo horário e um paciente não pode ter dois atendimentos
 * simultâneos, qualquer que seja a modalidade. Consultas ocupam um horário pontual; cirurgias ocupam o intervalo
 * da reserva da sala, com início inclusivo e fim exclusivo.</p>
 *
 * <p>Deve ser chamada dentro da transação que grava o atendimento. Ela altera o documento do paciente e o do
 * profissional; assim, se dois agendamentos para o mesmo paciente ou profissional forem gravados ao mesmo tempo,
 * o MongoDB rejeita um deles e a agenda nunca fica com horários sobrepostos.</p>
 */
@Service
@Transactional
public class AgendaService {
    /** Campo alterado a cada agendamento, só para que agendamentos simultâneos entrem em conflito. */
    static final String CAMPO_AGENDAMENTOS = "agendamentosRegistrados";

    public enum Modalidade {
        CONSULTA, CIRURGIA
    }

    /** Atendimento que está sendo agendado; ao reagendar, ele não conflita com o próprio horário anterior. */
    public record Referencia(Modalidade modalidade, long id) {}

    private final MongoOperations mongo;

    public AgendaService(MongoOperations mongo) {
        this.mongo = mongo;
    }

    public void reservarHorario(Referencia referencia, long pacienteId, Profissional profissional,
                                PeriodoAgenda periodo) {
        if (!profissional.isDisponivel()) {
            throw new AtendimentoIndisponivelException("O profissional selecionado não está disponível.");
        }
        marcarAgendamento(PacienteDocument.COLECAO, pacienteId);
        marcarAgendamento(ProfissionalDocument.COLECAO, profissional.getId());

        if (existeConsulta(Criteria.where("profissionalId").is(profissional.getId()), referencia, periodo)
                || existeCirurgia(Criteria.where("cirurgiaoId").is(profissional.getId()), referencia, periodo, null)) {
            throw new AtendimentoIndisponivelException("O profissional já possui um atendimento neste horário.");
        }
        if (existeConsulta(Criteria.where("pacienteId").is(pacienteId), referencia, periodo)
                || existeCirurgia(new Criteria(), referencia, periodo, pacienteId)) {
            throw new AtendimentoIndisponivelException("O paciente já possui um atendimento neste horário.");
        }
    }

    /** Consultas que ainda ocupam a agenda e caem dentro do período. */
    private boolean existeConsulta(Criteria dono, Referencia referencia, PeriodoAgenda periodo) {
        Criteria horario = periodo.fim() == null
                ? Criteria.where("dataHoraInicio").is(periodo.inicio())
                : Criteria.where("dataHoraInicio").gte(periodo.inicio()).lt(periodo.fim());
        Criteria criterio = new Criteria().andOperator(dono, horario, Criteria.where("ocupaAgenda").is(true));
        if (referencia.modalidade() == Modalidade.CONSULTA) {
            criterio = new Criteria().andOperator(criterio, Criteria.where("_id").ne(referencia.id()));
        }
        return mongo.exists(Query.query(criterio), ConsultaDocument.class);
    }

    /**
     * Cirurgias com reserva ativa que se sobrepõe ao período. Quando o paciente é informado, conta só as
     * cirurgias dele.
     */
    private boolean existeCirurgia(Criteria dono, Referencia referencia, PeriodoAgenda periodo, Long pacienteId) {
        Criteria inicio = periodo.fim() == null
                ? Criteria.where("inicio").lte(periodo.inicio())
                : Criteria.where("inicio").lt(periodo.fim());
        Criteria criterio = new Criteria().andOperator(dono, inicio, Criteria.where("fim").gt(periodo.inicio()),
                Criteria.where("status").is(ReservaSala.Status.ATIVA));
        if (referencia.modalidade() == Modalidade.CIRURGIA) {
            criterio = new Criteria().andOperator(criterio, Criteria.where("cirurgiaId").ne(referencia.id()));
        }
        List<ReservaSalaDocument> sobrepostas = mongo.find(Query.query(criterio), ReservaSalaDocument.class);
        if (pacienteId == null || sobrepostas.isEmpty()) {
            return !sobrepostas.isEmpty();
        }
        List<Long> cirurgias = sobrepostas.stream().map(ReservaSalaDocument::getCirurgiaId).toList();
        return mongo.exists(Query.query(Criteria.where("_id").in(cirurgias).and("pacienteId").is(pacienteId)),
                ProcedimentoCirurgicoDocument.class);
    }

    private void marcarAgendamento(String colecao, long id) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)), new Update().inc(CAMPO_AGENDAMENTOS, 1L),
                colecao);
    }
}

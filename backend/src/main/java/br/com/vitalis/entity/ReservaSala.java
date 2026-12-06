package br.com.vitalis.entity;

import java.time.LocalDateTime;

import br.com.vitalis.exceptions.ConflitoException;
import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.model.Validacao;

/** Ocupação de uma sala cirúrgica por um procedimento, entre o início e o fim previstos. */
public class ReservaSala {
    public enum Status {
        ATIVA, CANCELADA
    }

    public static final int DURACAO_MAXIMA_MINUTOS = 24 * 60;

    private final long id;
    private final Sala sala;
    private final long cirurgiaId;
    private final long cirurgiaoId;
    private final LocalDateTime inicio;
    private final LocalDateTime fim;
    private Status status = Status.ATIVA;

    private ReservaSala(long id, Sala sala, long cirurgiaId, long cirurgiaoId, LocalDateTime inicio,
                        LocalDateTime fim) {
        this.id = id;
        this.sala = Validacao.obrigatorio(sala, "Sala");
        this.cirurgiaId = cirurgiaId;
        this.cirurgiaoId = cirurgiaoId;
        this.inicio = Validacao.obrigatorio(inicio, "Início da reserva");
        this.fim = Validacao.obrigatorio(fim, "Fim da reserva");
    }

    /** Reserva a sala para a cirurgia a partir do horário previsto, pela duração informada. */
    public static ReservaSala reservar(long id, Sala sala, ProcedimentoCirurgico cirurgia, Integer duracaoMinutos) {
        Validacao.obrigatorio(cirurgia, "Cirurgia");
        int duracao = Validacao.obrigatorio(duracaoMinutos, "Duração prevista");
        if (duracao < 1 || duracao > DURACAO_MAXIMA_MINUTOS) {
            throw new DadosInvalidosException(
                    "A duração prevista deve estar entre 1 e " + DURACAO_MAXIMA_MINUTOS + " minutos.");
        }
        LocalDateTime inicio = cirurgia.getDataHoraPrevista();
        return new ReservaSala(id, sala, cirurgia.getId(), cirurgia.getProfissional().getId(), inicio,
                inicio.plusMinutes(duracao));
    }

    /** Recria uma reserva gravada no banco com a situação salva. */
    public static ReservaSala restaurar(long id, Sala sala, long cirurgiaId, long cirurgiaoId, LocalDateTime inicio,
                                       LocalDateTime fim, Status status) {
        ReservaSala reserva = new ReservaSala(id, sala, cirurgiaId, cirurgiaoId, inicio, fim);
        reserva.status = Validacao.obrigatorio(status, "Situação da reserva");
        return reserva;
    }

    public long getId() {
        return id;
    }

    public Sala getSala() {
        return sala;
    }

    public long getCirurgiaId() {
        return cirurgiaId;
    }

    public long getCirurgiaoId() {
        return cirurgiaoId;
    }

    public LocalDateTime getInicio() {
        return inicio;
    }

    public LocalDateTime getFim() {
        return fim;
    }

    public Status getStatus() {
        return status;
    }

    public boolean estaAtiva() {
        return status == Status.ATIVA;
    }

    /** Duas reservas conflitam quando os intervalos se sobrepõem; encostar fim com início não conflita. */
    public boolean conflitaCom(LocalDateTime outroInicio, LocalDateTime outroFim) {
        return estaAtiva() && inicio.isBefore(outroFim) && fim.isAfter(outroInicio);
    }

    public void cancelar() {
        if (!estaAtiva()) {
            throw new ConflitoException("A reserva " + id + " já foi cancelada.");
        }
        status = Status.CANCELADA;
    }
}

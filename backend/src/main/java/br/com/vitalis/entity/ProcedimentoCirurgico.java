package br.com.vitalis.entity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import br.com.vitalis.model.StatusAtendimento;

public class ProcedimentoCirurgico extends Atendimento {
    private final String descricao;
    private final String tipo;
    private final LocalDateTime dataHoraPrevista;
    private String observacoesPreOperatorias = "";
    private String observacoesPosOperatorias = "";
    private LocalDateTime dataHoraEfetiva;
    private StatusAtendimento status = StatusAtendimento.AGENDADO;
    private ReservaSala reservaSala;

    public ProcedimentoCirurgico(long id, Paciente paciente, Cirurgiao cirurgiao,
                                 String descricao, String tipo,
                                 LocalDateTime dataHoraPrevista) {
        super(id, paciente, cirurgiao, null);
        this.descricao = validarTexto(descricao, "Descrição");
        this.tipo = validarTexto(tipo, "Tipo");
        this.dataHoraPrevista = Objects.requireNonNull(
                dataHoraPrevista, "Data e hora previstas obrigatórias");
    }

    /** Recria um procedimento gravado no banco com o estado salvo. */
    public static ProcedimentoCirurgico restaurar(long id, Paciente paciente, Cirurgiao cirurgiao,
                                                  String descricao, String tipo,
                                                  LocalDateTime dataHoraPrevista, LocalDateTime dataHoraEfetiva,
                                                  StatusAtendimento status, String observacoesPreOperatorias,
                                                  String observacoesPosOperatorias, List<String> observacoes) {
        ProcedimentoCirurgico procedimento = new ProcedimentoCirurgico(id, paciente, cirurgiao, descricao, tipo,
                dataHoraPrevista);
        procedimento.dataHoraEfetiva = dataHoraEfetiva;
        procedimento.status = Objects.requireNonNull(status, "Status obrigatório");
        procedimento.observacoesPreOperatorias = observacoesPreOperatorias == null ? "" : observacoesPreOperatorias;
        procedimento.observacoesPosOperatorias = observacoesPosOperatorias == null ? "" : observacoesPosOperatorias;
        procedimento.restaurarObservacoes(observacoes);
        return procedimento;
    }

    public String getDescricao() {
        return descricao;
    }

    public String getTipo() {
        return tipo;
    }

    public LocalDateTime getDataHoraPrevista() {
        return dataHoraPrevista;
    }

    public LocalDateTime getDataHoraEfetiva() {
        return dataHoraEfetiva;
    }

    @Override
    public LocalDateTime getDataHoraInicio() {
        return dataHoraEfetiva;
    }

    public StatusAtendimento getStatus() {
        return status;
    }

    public ReservaSala getReservaSala() {
        return reservaSala;
    }

    /** Liga a reserva da sala cirúrgica a este procedimento. */
    public void vincularReservaSala(ReservaSala reserva) {
        Objects.requireNonNull(reserva, "Reserva da sala obrigatória");
        if (reserva.getCirurgiaId() != getId()) {
            throw new IllegalArgumentException("A reserva pertence a outra cirurgia");
        }
        if (reservaSala != null && reservaSala != reserva) {
            throw new IllegalStateException("A cirurgia já tem uma sala reservada");
        }
        reservaSala = reserva;
    }

    public String getObservacoesPreOperatorias() {
        return observacoesPreOperatorias;
    }

    public String getObservacoesPosOperatorias() {
        return observacoesPosOperatorias;
    }

    public void registrarObservacoesPreOperatorias(String texto) {
        observacoesPreOperatorias = validarTexto(texto, "Observações pré-operatórias");
    }

    public void registrarObservacoesPosOperatorias(String texto) {
        observacoesPosOperatorias = validarTexto(texto, "Observações pós-operatórias");
    }

    public void iniciar(LocalDateTime dataHora) {
        if (status != StatusAtendimento.AGENDADO) {
            throw new IllegalStateException("A cirurgia precisa estar agendada para iniciar");
        }

        dataHoraEfetiva = Objects.requireNonNull(dataHora, "Data e hora efetivas obrigatórias");
        status = StatusAtendimento.EM_ANDAMENTO;
    }

    public void concluir() {
        if (status != StatusAtendimento.EM_ANDAMENTO) {
            throw new IllegalStateException("A cirurgia precisa ser iniciada antes de concluir");
        }

        status = StatusAtendimento.CONCLUIDO;
    }

    public void cancelar() {
        if (status != StatusAtendimento.AGENDADO) {
            throw new IllegalStateException("A cirurgia precisa estar agendada para cancelar");
        }

        status = StatusAtendimento.CANCELADO;
        if (reservaSala != null) {
            reservaSala.cancelar();
        }
    }

    private static String validarTexto(String texto, String campo) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException(campo + " é obrigatório");
        }

        return texto;
    }
}

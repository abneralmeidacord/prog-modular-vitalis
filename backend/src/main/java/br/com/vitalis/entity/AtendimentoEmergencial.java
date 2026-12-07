package br.com.vitalis.entity;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import com.fasterxml.jackson.annotation.JsonIgnore;

import br.com.vitalis.model.PrioridadeEmergencia;
import br.com.vitalis.model.StatusAtendimento;

public class AtendimentoEmergencial extends Atendimento {
    private final PrioridadeEmergencia prioridade;
    private StatusAtendimento status = StatusAtendimento.AGUARDANDO_AVALIACAO;
    private LocalDateTime dataHoraInicio;

    public AtendimentoEmergencial(long id, Paciente paciente, Profissional profissional,
                                  PrioridadeEmergencia prioridade) {
        super(id, paciente, profissional, null);
        this.prioridade = Objects.requireNonNull(prioridade, "Prioridade obrigatória");
    }

    /** Recria uma emergência gravada no banco com o estado salvo. */
    public static AtendimentoEmergencial restaurar(long id, Paciente paciente, Profissional profissional,
                                                  PrioridadeEmergencia prioridade, StatusAtendimento status,
                                                  LocalDateTime dataHoraInicio, List<String> observacoes) {
        AtendimentoEmergencial emergencia = new AtendimentoEmergencial(id, paciente, profissional, prioridade);
        emergencia.status = Objects.requireNonNull(status, "Status obrigatório");
        emergencia.dataHoraInicio = dataHoraInicio;
        emergencia.restaurarObservacoes(observacoes);
        return emergencia;
    }

    public PrioridadeEmergencia getPrioridade() {
        return prioridade;
    }

    public StatusAtendimento getStatus() {
        return status;
    }

    @JsonIgnore(false)
    @Override
    public LocalDateTime getDataHoraInicio() {
        return dataHoraInicio;
    }

    @Override
    public void registrarObservacao(String texto) {
        if (status == StatusAtendimento.CONCLUIDO) {
            throw new IllegalStateException("A emergência já foi concluída e não aceita novas observações");
        }
        super.registrarObservacao(texto);
    }

    public void iniciar(LocalDateTime dataHora) {
        if (status != StatusAtendimento.AGUARDANDO_AVALIACAO) {
            throw new IllegalStateException("A emergência precisa estar aguardando avaliação");
        }

        dataHoraInicio = Objects.requireNonNull(dataHora, "Data e hora de início obrigatórias");
        status = StatusAtendimento.EM_ANDAMENTO;
    }

    public void concluir() {
        if (status != StatusAtendimento.EM_ANDAMENTO) {
            throw new IllegalStateException("A emergência precisa ser iniciada antes de concluir");
        }

        status = StatusAtendimento.CONCLUIDO;
    }
}

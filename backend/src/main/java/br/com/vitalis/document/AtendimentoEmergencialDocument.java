package br.com.vitalis.document;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import br.com.vitalis.entity.AtendimentoEmergencial;
import br.com.vitalis.model.PrioridadeEmergencia;
import br.com.vitalis.model.StatusAtendimento;

@Document(collection = AtendimentoEmergencialDocument.COLECAO)
public class AtendimentoEmergencialDocument {
    public static final String COLECAO = "emergencias";

    @Id
    private Long id;
    private long pacienteId;
    private long profissionalId;
    private PrioridadeEmergencia prioridade;
    private StatusAtendimento status;
    private LocalDateTime dataHoraInicio;
    private List<String> observacoes;

    protected AtendimentoEmergencialDocument() {
    }

    public static AtendimentoEmergencialDocument de(AtendimentoEmergencial emergencia) {
        AtendimentoEmergencialDocument documento = new AtendimentoEmergencialDocument();
        documento.id = emergencia.getId();
        documento.pacienteId = emergencia.getPaciente().getId();
        documento.profissionalId = emergencia.getProfissional().getId();
        documento.prioridade = emergencia.getPrioridade();
        documento.status = emergencia.getStatus();
        documento.dataHoraInicio = emergencia.getDataHoraInicio();
        documento.observacoes = emergencia.getObservacoes();
        return documento;
    }

    public Long getId() {
        return id;
    }

    public long getPacienteId() {
        return pacienteId;
    }

    public long getProfissionalId() {
        return profissionalId;
    }

    public PrioridadeEmergencia getPrioridade() {
        return prioridade;
    }

    public StatusAtendimento getStatus() {
        return status;
    }

    public LocalDateTime getDataHoraInicio() {
        return dataHoraInicio;
    }

    public List<String> getObservacoes() {
        return observacoes == null ? List.of() : observacoes;
    }
}

package br.com.vitalis.document;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import br.com.vitalis.entity.ProcedimentoCirurgico;
import br.com.vitalis.model.StatusAtendimento;

@Document(collection = ProcedimentoCirurgicoDocument.COLECAO)
public class ProcedimentoCirurgicoDocument {
    public static final String COLECAO = "cirurgias";

    @Id
    private Long id;
    private long pacienteId;
    private long cirurgiaoId;
    private String descricao;
    private String tipo;
    private LocalDateTime dataHoraPrevista;
    private LocalDateTime dataHoraEfetiva;
    private StatusAtendimento status;
    private String observacoesPreOperatorias;
    private String observacoesPosOperatorias;
    private List<String> observacoes;

    protected ProcedimentoCirurgicoDocument() {
    }

    public static ProcedimentoCirurgicoDocument de(ProcedimentoCirurgico procedimento) {
        ProcedimentoCirurgicoDocument documento = new ProcedimentoCirurgicoDocument();
        documento.id = procedimento.getId();
        documento.pacienteId = procedimento.getPaciente().getId();
        documento.cirurgiaoId = procedimento.getProfissional().getId();
        documento.descricao = procedimento.getDescricao();
        documento.tipo = procedimento.getTipo();
        documento.dataHoraPrevista = procedimento.getDataHoraPrevista();
        documento.dataHoraEfetiva = procedimento.getDataHoraEfetiva();
        documento.status = procedimento.getStatus();
        documento.observacoesPreOperatorias = procedimento.getObservacoesPreOperatorias();
        documento.observacoesPosOperatorias = procedimento.getObservacoesPosOperatorias();
        documento.observacoes = procedimento.getObservacoes();
        return documento;
    }

    public Long getId() {
        return id;
    }

    public long getPacienteId() {
        return pacienteId;
    }

    public long getCirurgiaoId() {
        return cirurgiaoId;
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

    public StatusAtendimento getStatus() {
        return status;
    }

    public String getObservacoesPreOperatorias() {
        return observacoesPreOperatorias;
    }

    public String getObservacoesPosOperatorias() {
        return observacoesPosOperatorias;
    }

    public List<String> getObservacoes() {
        return observacoes == null ? List.of() : observacoes;
    }
}

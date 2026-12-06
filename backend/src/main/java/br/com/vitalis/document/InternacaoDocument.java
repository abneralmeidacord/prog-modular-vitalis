package br.com.vitalis.document;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import br.com.vitalis.entity.Internacao;

@Document(collection = InternacaoDocument.COLECAO)
public class InternacaoDocument {
    public static final String COLECAO = "internacoes";

    @Id
    private Long id;
    private long pacienteId;
    private long profissionalId;
    private long quartoId;
    private LocalDateTime dataEntrada;
    private LocalDate dataPrevistaAlta;
    private LocalDateTime dataEfetivaAlta;
    /** Copiado do domínio para o índice que impede duas internações ativas do mesmo paciente. */
    private boolean ativa;
    private List<String> observacoes;

    protected InternacaoDocument() {
    }

    public static InternacaoDocument de(Internacao internacao) {
        InternacaoDocument documento = new InternacaoDocument();
        documento.id = internacao.getId();
        documento.pacienteId = internacao.getPaciente().getId();
        documento.profissionalId = internacao.getProfissional().getId();
        documento.quartoId = internacao.getQuarto().getId();
        documento.dataEntrada = internacao.getDataEntrada();
        documento.dataPrevistaAlta = internacao.getDataPrevistaAlta();
        documento.dataEfetivaAlta = internacao.getDataEfetivaAlta();
        documento.ativa = internacao.estaAtiva();
        documento.observacoes = internacao.getObservacoes();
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

    public long getQuartoId() {
        return quartoId;
    }

    public LocalDateTime getDataEntrada() {
        return dataEntrada;
    }

    public LocalDate getDataPrevistaAlta() {
        return dataPrevistaAlta;
    }

    public LocalDateTime getDataEfetivaAlta() {
        return dataEfetivaAlta;
    }

    public boolean isAtiva() {
        return ativa;
    }

    public List<String> getObservacoes() {
        return observacoes == null ? List.of() : observacoes;
    }
}

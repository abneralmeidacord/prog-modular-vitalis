package br.com.vitalis.document;

import java.time.LocalDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import br.com.vitalis.entity.ReservaSala;

@Document(collection = ReservaSalaDocument.COLECAO)
public class ReservaSalaDocument {
    public static final String COLECAO = "reservas_salas";

    @Id
    private Long id;
    private long salaId;
    private long cirurgiaId;
    private long cirurgiaoId;
    private LocalDateTime inicio;
    private LocalDateTime fim;
    private ReservaSala.Status status;

    protected ReservaSalaDocument() {
    }

    public static ReservaSalaDocument de(ReservaSala reserva) {
        ReservaSalaDocument documento = new ReservaSalaDocument();
        documento.id = reserva.getId();
        documento.salaId = reserva.getSala().getId();
        documento.cirurgiaId = reserva.getCirurgiaId();
        documento.cirurgiaoId = reserva.getCirurgiaoId();
        documento.inicio = reserva.getInicio();
        documento.fim = reserva.getFim();
        documento.status = reserva.getStatus();
        return documento;
    }

    public Long getId() {
        return id;
    }

    public long getSalaId() {
        return salaId;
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

    public ReservaSala.Status getStatus() {
        return status;
    }
}

package br.com.vitalis.document;

import java.util.Locale;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import br.com.vitalis.entity.Sala;

@Document(collection = SalaDocument.COLECAO)
public class SalaDocument {
    public static final String COLECAO = "salas";
    /** Incrementado a cada reserva, dentro da transação: duas reservas simultâneas na mesma sala conflitam. */
    public static final String CAMPO_RESERVAS_REGISTRADAS = "reservasRegistradas";

    @Id
    private Long id;
    private String numero;
    private String numeroNormalizado;
    private String andar;
    private long reservasRegistradas;

    protected SalaDocument() {
    }

    public static SalaDocument de(Sala sala) {
        SalaDocument documento = new SalaDocument();
        documento.id = sala.getId();
        documento.numero = sala.getNumero();
        documento.numeroNormalizado = normalizarNumero(sala.getNumero());
        documento.andar = sala.getAndar();
        return documento;
    }

    /** Usado no índice único: o número da sala não se repete, ignorando maiúsculas e espaços nas pontas. */
    public static String normalizarNumero(String numero) {
        return numero == null ? "" : numero.strip().toLowerCase(Locale.ROOT);
    }

    public Sala paraEntidade() {
        return new Sala(id, numero, andar);
    }

    public Long getId() {
        return id;
    }
}

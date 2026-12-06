package br.com.vitalis.document;

import java.util.Locale;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import br.com.vitalis.entity.Quarto;
import br.com.vitalis.model.TipoQuarto;

@Document(collection = QuartoDocument.COLECAO)
public class QuartoDocument {
    public static final String COLECAO = "quartos";

    @Id
    private Long id;
    private String numero;
    private String numeroNormalizado;
    private String andar;
    private TipoQuarto tipo;
    private int capacidade;
    private int ocupados;

    protected QuartoDocument() {
    }

    public static QuartoDocument de(Quarto quarto) {
        QuartoDocument documento = new QuartoDocument();
        documento.id = quarto.getId();
        documento.numero = quarto.getNumero();
        documento.numeroNormalizado = normalizarNumero(quarto.getNumero());
        documento.andar = quarto.getAndar();
        documento.tipo = quarto.getTipo();
        documento.capacidade = quarto.getCapacidade();
        documento.ocupados = quarto.getOcupados();
        return documento;
    }

    /** Usado no índice único: o número do quarto não se repete, ignorando maiúsculas e espaços nas pontas. */
    public static String normalizarNumero(String numero) {
        return numero == null ? "" : numero.strip().toLowerCase(Locale.ROOT);
    }

    public Quarto paraEntidade() {
        return Quarto.restaurar(id, numero, andar, tipo, capacidade, ocupados);
    }

    public Long getId() {
        return id;
    }

    public boolean isDisponivel() {
        return ocupados < capacidade;
    }
}

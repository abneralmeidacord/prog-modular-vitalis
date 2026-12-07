package br.com.vitalis.entity;

import br.com.vitalis.model.Validacao;

/** Sala cirúrgica que pode ser reservada para procedimentos. */
public class Sala {
    private final Long id;
    private final String numero;
    private final String andar;

    public Sala(Long id, String numero, String andar) {
        this.id = id;
        this.numero = Validacao.textoObrigatorio(numero, "Número da sala");
        this.andar = andar == null ? "" : andar.strip();
    }

    public Long getId() {
        return id;
    }

    public String getNumero() {
        return numero;
    }

    public String getAndar() {
        return andar;
    }
}

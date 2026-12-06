package br.com.vitalis.exceptions;

public class QuartoSemVagasException extends ConflitoException {
    public QuartoSemVagasException(String numeroQuarto) {
        super("O quarto " + numeroQuarto + " não tem leito disponível.");
    }
}

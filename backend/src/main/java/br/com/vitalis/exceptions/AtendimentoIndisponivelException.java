package br.com.vitalis.exceptions;

public class AtendimentoIndisponivelException extends ConflitoException {
    public AtendimentoIndisponivelException(String mensagem) {
        super(mensagem);
    }
}

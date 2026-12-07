package br.com.vitalis.exceptions;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.mongodb.MongoException;

import br.com.vitalis.controller.AtendimentoEmergencialController;
import br.com.vitalis.controller.CirurgiaController;
import br.com.vitalis.controller.ConsultaController;
import br.com.vitalis.controller.InternacaoController;
import br.com.vitalis.controller.IndicadoresController;
import br.com.vitalis.controller.PacienteController;
import br.com.vitalis.controller.ProfissionalController;
import br.com.vitalis.controller.SalaController;

@RestControllerAdvice(assignableTypes = {ConsultaController.class, InternacaoController.class,
        AtendimentoEmergencialController.class, PacienteController.class, ProfissionalController.class,
        CirurgiaController.class, SalaController.class, IndicadoresController.class})
public class ApiExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final String MENSAGEM_CONCORRENCIA =
            "Os dados foram alterados por outra operação ao mesmo tempo. Tente de novo.";
    /** Código do MongoDB para duas transações que alteraram o mesmo documento ao mesmo tempo. */
    private static final int WRITE_CONFLICT = 112;

    @ExceptionHandler(DadosInvalidosException.class)
    public ProblemDetail tratarDadosInvalidos(DadosInvalidosException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(ConflitoException.class)
    public ProblemDetail tratarConflito(ConflitoException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }

    /** Transição de estado recusada pelas entidades de emergência e cirurgia. */
    @ExceptionHandler(IllegalStateException.class)
    public ProblemDetail tratarEstadoInvalido(IllegalStateException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
    }

    /** Dado obrigatório ausente nas entidades de emergência e cirurgia. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail tratarArgumentoInvalido(IllegalArgumentException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    /** Duas requisições simultâneas passaram pela validação e o índice único do banco barrou a segunda. */
    @ExceptionHandler(DuplicateKeyException.class)
    public ProblemDetail tratarRegistroDuplicado(DuplicateKeyException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "A operação conflita com um registro já gravado. Atualize os dados e tente de novo.");
    }

    /** Outra transação alterou os mesmos registros ao mesmo tempo; nada desta operação foi gravado. */
    @ExceptionHandler(TransientDataAccessException.class)
    public ProblemDetail tratarConcorrencia(TransientDataAccessException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, MENSAGEM_CONCORRENCIA);
    }

    /**
     * Quando duas operações disputam o mesmo registro (por exemplo, duas internações para o último leito), o
     * MongoDB cancela a transação inteira de uma delas e nada dela é gravado. Esse cancelamento chega com
     * tipos de exceção diferentes conforme o momento em que ocorre, então é reconhecido pela causa.
     */
    @ExceptionHandler({DataAccessException.class, TransactionSystemException.class, MongoException.class})
    public ProblemDetail tratarFalhaNoBanco(RuntimeException exception) {
        if (conflitoEntreTransacoes(exception)) {
            return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, MENSAGEM_CONCORRENCIA);
        }
        LOG.error("Falha ao acessar o banco de dados.", exception);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
                "Não foi possível acessar o banco de dados.");
    }

    private static boolean conflitoEntreTransacoes(Throwable erro) {
        for (Throwable atual = erro; atual != null; atual = atual.getCause() == atual ? null : atual.getCause()) {
            if (atual instanceof MongoException mongo && (mongo.getCode() == WRITE_CONFLICT
                    || mongo.hasErrorLabel(MongoException.TRANSIENT_TRANSACTION_ERROR_LABEL))) {
                return true;
            }
        }
        return false;
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ProblemDetail tratarNaoEncontrado(RecursoNaoEncontradoException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }
}

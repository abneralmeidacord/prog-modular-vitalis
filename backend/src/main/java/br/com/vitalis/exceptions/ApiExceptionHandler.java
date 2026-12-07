package br.com.vitalis.exceptions;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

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
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Os dados foram alterados por outra operação ao mesmo tempo. Tente de novo.");
    }

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ProblemDetail tratarNaoEncontrado(RecursoNaoEncontradoException exception) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }
}

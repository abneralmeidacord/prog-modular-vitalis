package br.com.vitalis.exceptions;

import java.util.Map;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import br.com.vitalis.controller.QuartoController;

@RestControllerAdvice(assignableTypes = QuartoController.class)
public class QuartoExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> dadosInvalidos(
            IllegalArgumentException ex) {

        return ResponseEntity.badRequest()
            .body(Map.of("erro", ex.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> conflito(
            IllegalStateException ex) {

        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(Map.of("erro", ex.getMessage()));
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<Map<String, String>> duplicado(
            DuplicateKeyException ex) {

        return ResponseEntity.badRequest()
            .body(Map.of("erro", "Já existe um quarto com esse número."));
    }

    @ExceptionHandler(QuartoNaoEncontradoException.class)
    public ResponseEntity<Map<String, String>> naoEncontrado(
            QuartoNaoEncontradoException ex) {

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(Map.of("erro", ex.getMessage()));
    }
}

package br.com.vitalis.model;

import java.time.LocalDateTime;

public record CadastroCirurgia(Long pacienteId, Long cirurgiaoId, Long salaId, String descricao, String tipo,
        LocalDateTime dataHoraPrevista, Integer duracaoMinutos, String observacoesPreOperatorias) {
}

package br.com.vitalis.model;

import java.time.LocalDateTime;

import br.com.vitalis.exceptions.DadosInvalidosException;

/** Horário pontual ou intervalo com início inclusivo e fim exclusivo. */
public record PeriodoAgenda(LocalDateTime inicio, LocalDateTime fim) {
    public PeriodoAgenda {
        Validacao.obrigatorio(inicio, "Início do atendimento");
        if (fim != null && !fim.isAfter(inicio)) {
            throw new DadosInvalidosException("O fim do atendimento deve ser posterior ao início.");
        }
    }

    public static PeriodoAgenda pontual(LocalDateTime inicio) {
        return new PeriodoAgenda(inicio, null);
    }

    public boolean sobrepoe(PeriodoAgenda outro) {
        if (fim == null) {
            return outro.contem(inicio);
        }
        if (outro.fim == null) {
            return contem(outro.inicio);
        }
        return inicio.isBefore(outro.fim) && outro.inicio.isBefore(fim);
    }

    private boolean contem(LocalDateTime horario) {
        return fim == null ? inicio.equals(horario) : !horario.isBefore(inicio) && horario.isBefore(fim);
    }
}

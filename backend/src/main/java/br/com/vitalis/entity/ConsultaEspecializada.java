package br.com.vitalis.entity;

import java.time.LocalDate;
import java.time.LocalTime;

import br.com.vitalis.exceptions.ProfissionalIncompativelException;
import br.com.vitalis.model.Validacao;

public class ConsultaEspecializada extends Consulta {
    private final String especialidade;

    public ConsultaEspecializada(long pacienteId, Especialista profissional, LocalDate data, LocalTime horario, String motivo, String especialidade) {
        super(pacienteId, profissional, data, horario, motivo);

        this.especialidade =
                Validacao.textoObrigatorio(especialidade, "Especialidade");

        if (!profissional.getArea().equalsIgnoreCase(this.especialidade)) {
            throw new ProfissionalIncompativelException(
                    "A especialidade da consulta não corresponde à área do profissional.");
        }
    }

    public String getEspecialidade() {
        return especialidade;
    }


}

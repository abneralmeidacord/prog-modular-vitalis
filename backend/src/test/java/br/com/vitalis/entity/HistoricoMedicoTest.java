package br.com.vitalis.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

import br.com.vitalis.exceptions.DadosInvalidosException;

class HistoricoMedicoTest {
    private final Paciente paciente = new Paciente(1, "Mariana Costa", "11111111111", null,
            null, null, null, null);
    private final ClinicoGeral clinico = new ClinicoGeral(1, "Paula Mendes", "CRM 101", "555-0100",
            "paula@example.com", true);

    @Test
    void guardaConsultasDoPacienteEListaSomenteAsConcluidasComoRealizadas() {
        ConsultaRotina concluida = consulta(1);
        concluida.realizar();
        concluida.concluir("Paciente orientada e medicada");
        ConsultaRotina agendada = consulta(1);

        paciente.getHistoricoMedico().adicionarConsulta(concluida);
        paciente.getHistoricoMedico().adicionarConsulta(agendada);

        assertEquals(List.of(concluida, agendada), paciente.getHistoricoMedico().getConsultas());
        assertEquals(List.of(concluida), paciente.getHistoricoMedico().getConsultasRealizadas());
        assertEquals(List.of("Paciente orientada e medicada"),
                paciente.getHistoricoMedico().getInformacoesRelevantes());
    }

    @Test
    void rejeitaConsultaDeOutroPaciente() {
        assertThrows(DadosInvalidosException.class,
                () -> paciente.getHistoricoMedico().adicionarConsulta(consulta(2)));
    }

    private ConsultaRotina consulta(long pacienteId) {
        return new ConsultaRotina(pacienteId, clinico, LocalDate.now().plusDays(1),
                LocalTime.of(10, 30), "Acompanhamento");
    }
}

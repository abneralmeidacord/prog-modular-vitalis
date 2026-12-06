package br.com.vitalis.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import br.com.vitalis.exceptions.ConflitoException;
import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.model.PrioridadeEmergencia;
import br.com.vitalis.model.StatusAtendimento;

class ReservaSalaTest {
    private final Paciente paciente = new Paciente(1, "Rafael Costa", "111.119.704-11", null, null, null, null,
            null);
    private final Cirurgiao cirurgiao = new Cirurgiao(2, "Ana Costa", "CRM 2", "555-0101", "ana@example.com", true,
            "Cirurgia geral");
    private final Sala sala = new Sala(3L, " SC-1 ", "2º andar");
    private final LocalDateTime prevista = LocalDateTime.of(2026, 12, 20, 8, 0);

    @Test
    void reservaASalaPelaDuracaoPrevistaDaCirurgia() {
        ProcedimentoCirurgico cirurgia = cirurgia(10);

        ReservaSala reserva = ReservaSala.reservar(20, sala, cirurgia, 90);

        assertEquals("SC-1", reserva.getSala().getNumero());
        assertEquals(10, reserva.getCirurgiaId());
        assertEquals(2, reserva.getCirurgiaoId());
        assertEquals(prevista, reserva.getInicio());
        assertEquals(prevista.plusMinutes(90), reserva.getFim());
        assertTrue(reserva.estaAtiva());
    }

    @Test
    void rejeitaDuracaoAusenteOuForaDoLimite() {
        ProcedimentoCirurgico cirurgia = cirurgia(10);

        assertThrows(DadosInvalidosException.class, () -> ReservaSala.reservar(20, sala, cirurgia, null));
        assertThrows(DadosInvalidosException.class, () -> ReservaSala.reservar(20, sala, cirurgia, 0));
        assertThrows(DadosInvalidosException.class,
                () -> ReservaSala.reservar(20, sala, cirurgia, ReservaSala.DURACAO_MAXIMA_MINUTOS + 1));
        assertThrows(DadosInvalidosException.class, () -> new Sala(1L, " ", null));
    }

    @Test
    void conflitaSoComIntervalosSobrepostosEnquantoAtiva() {
        ReservaSala reserva = ReservaSala.reservar(20, sala, cirurgia(10), 60);

        assertTrue(reserva.conflitaCom(prevista.plusMinutes(30), prevista.plusMinutes(90)));
        assertTrue(reserva.conflitaCom(prevista.minusMinutes(30), prevista.plusMinutes(1)));
        assertFalse(reserva.conflitaCom(prevista.plusMinutes(60), prevista.plusMinutes(120)));
        assertFalse(reserva.conflitaCom(prevista.minusMinutes(60), prevista));

        reserva.cancelar();
        assertFalse(reserva.conflitaCom(prevista, prevista.plusMinutes(60)));
        assertThrows(ConflitoException.class, reserva::cancelar);
    }

    @Test
    void cancelarCirurgiaLiberaASalaEIniciarMantemAReserva() {
        ProcedimentoCirurgico cancelada = cirurgia(10);
        ReservaSala reservaCancelada = ReservaSala.reservar(20, sala, cancelada, 60);
        cancelada.vincularReservaSala(reservaCancelada);
        ProcedimentoCirurgico iniciada = cirurgia(11);
        ReservaSala reservaIniciada = ReservaSala.reservar(21, sala, iniciada, 60);
        iniciada.vincularReservaSala(reservaIniciada);

        cancelada.cancelar();
        iniciada.iniciar(prevista);

        assertSame(reservaCancelada, cancelada.getReservaSala());
        assertEquals(ReservaSala.Status.CANCELADA, reservaCancelada.getStatus());
        assertEquals(ReservaSala.Status.ATIVA, reservaIniciada.getStatus());
    }

    @Test
    void vinculaSoAReservaDaPropriaCirurgia() {
        ProcedimentoCirurgico cirurgia = cirurgia(10);
        ReservaSala daOutra = ReservaSala.reservar(20, sala, cirurgia(11), 60);
        ReservaSala propria = ReservaSala.reservar(21, sala, cirurgia, 60);

        assertThrows(IllegalArgumentException.class, () -> cirurgia.vincularReservaSala(daOutra));
        cirurgia.vincularReservaSala(propria);
        assertThrows(IllegalStateException.class,
                () -> cirurgia.vincularReservaSala(ReservaSala.reservar(22, sala, cirurgia, 30)));
    }

    @Test
    void emergenciaConcluidaNaoAceitaObservacoes() {
        AtendimentoEmergencial emergencia = new AtendimentoEmergencial(1, paciente, cirurgiao,
                PrioridadeEmergencia.CRITICA);
        emergencia.registrarObservacao("Dor torácica");
        emergencia.iniciar(prevista);
        emergencia.concluir();

        assertEquals(StatusAtendimento.CONCLUIDO, emergencia.getStatus());
        assertThrows(IllegalStateException.class, () -> emergencia.registrarObservacao("Retorno"));
        assertEquals(1, emergencia.getObservacoes().size());
    }

    private ProcedimentoCirurgico cirurgia(long id) {
        return new ProcedimentoCirurgico(id, paciente, cirurgiao, "Apendicectomia", "Eletiva", prevista);
    }
}

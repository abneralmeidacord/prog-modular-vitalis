package br.com.vitalis.service;

import static br.com.vitalis.service.AgendaService.Modalidade.CIRURGIA;
import static br.com.vitalis.service.AgendaService.Modalidade.CONSULTA;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import br.com.vitalis.entity.Cirurgiao;
import br.com.vitalis.entity.ClinicoGeral;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.exceptions.AtendimentoIndisponivelException;
import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.model.PeriodoAgenda;
import br.com.vitalis.service.AgendaService.Referencia;

class AgendaServiceTest {
    private final AgendaService agenda = new AgendaService();
    private final LocalDateTime inicio = LocalDateTime.of(2026, 12, 7, 9, 0);
    private final LocalDateTime fim = inicio.plusHours(1);
    private final Referencia cirurgia = new Referencia(CIRURGIA, 1);
    private final Referencia consulta = new Referencia(CONSULTA, 1);
    private final Profissional cirurgiao = new Cirurgiao(
            1, "Ana", "CRM 1", "555-0101", "ana@example.com", true, "Cirurgia geral");
    private final Profissional clinico = new ClinicoGeral(
            2, "Paula", "CRM 2", "555-0102", "paula@example.com", true);

    @Test
    void comparaConsultaComIntervaloDeCirurgiaEPermiteHorarioNoFim() {
        agenda.reservar(cirurgia, 1, cirurgiao, new PeriodoAgenda(inicio, fim), () -> "cirurgia");

        assertThrows(AtendimentoIndisponivelException.class, () ->
                agenda.reservar(consulta, 1, clinico, PeriodoAgenda.pontual(inicio), () -> "consulta"));
        assertThrows(AtendimentoIndisponivelException.class, () ->
                agenda.reservar(consulta, 1, clinico, PeriodoAgenda.pontual(inicio.plusMinutes(30)), () -> "consulta"));
        assertEquals("consulta",
                agenda.reservar(consulta, 1, clinico, PeriodoAgenda.pontual(fim), () -> "consulta"));
    }

    @Test
    void impedeCirurgiaSobrepostaAConsultaOuOutraCirurgiaMesmoEmOrdemInversa() {
        agenda.reservar(consulta, 1, clinico, PeriodoAgenda.pontual(inicio.plusMinutes(30)), () -> "consulta");
        assertThrows(AtendimentoIndisponivelException.class, () ->
                agenda.reservar(cirurgia, 1, cirurgiao, new PeriodoAgenda(inicio, fim), () -> "cirurgia"));
        agenda.reservar(cirurgia, 2, cirurgiao, new PeriodoAgenda(inicio, fim), () -> "cirurgia");

        Referencia outraCirurgia = new Referencia(CIRURGIA, 2);
        assertThrows(AtendimentoIndisponivelException.class, () ->
                agenda.reservar(outraCirurgia, 3, cirurgiao,
                        new PeriodoAgenda(fim.minusMinutes(1), fim.plusHours(1)), () -> "cirurgia"));
        assertEquals("cirurgia", agenda.reservar(outraCirurgia, 3, cirurgiao,
                new PeriodoAgenda(fim, fim.plusHours(1)), () -> "cirurgia"));
    }

    @Test
    void preservaReservaOriginalSeGravacaoOuCancelamentoFalhar() {
        agenda.reservar(cirurgia, 1, cirurgiao, new PeriodoAgenda(inicio, fim), () -> "cirurgia");

        assertThrows(IllegalStateException.class, () -> agenda.reservar(cirurgia, 1, cirurgiao,
                new PeriodoAgenda(fim, fim.plusHours(1)), () -> {
                    throw new IllegalStateException("Falha ao gravar");
                }));
        assertThrows(IllegalStateException.class, () -> agenda.liberar(cirurgia, () -> {
            throw new IllegalStateException("Falha ao cancelar");
        }));
        assertThrows(AtendimentoIndisponivelException.class,
                () -> agenda.reservar(consulta, 1, clinico, PeriodoAgenda.pontual(inicio), () -> "consulta"));
        agenda.reservar(consulta, 1, clinico, PeriodoAgenda.pontual(fim), () -> "consulta");

        agenda.liberar(cirurgia, () -> "cancelada");
        assertEquals("reagendada",
                agenda.reservar(consulta, 1, clinico, PeriodoAgenda.pontual(inicio), () -> "reagendada"));
    }

    @Test
    void permiteApenasUmaGravacaoQuandoAsModalidadesDisputamOPaciente() throws Exception {
        var executor = Executors.newFixedThreadPool(2);
        var partida = new CountDownLatch(1);
        var gravacoes = new AtomicInteger();
        try {
            var primeira = executor.submit(() -> {
                partida.await();
                return tentarReservar(cirurgia, cirurgiao, new PeriodoAgenda(inicio, fim), gravacoes);
            });
            var segunda = executor.submit(() -> {
                partida.await();
                return tentarReservar(consulta, clinico, PeriodoAgenda.pontual(inicio), gravacoes);
            });
            partida.countDown();

            assertEquals(1, primeira.get(5, TimeUnit.SECONDS) + segunda.get(5, TimeUnit.SECONDS));
            assertEquals(1, gravacoes.get());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rejeitaIntervaloComFimAnteriorOuIgualAoInicio() {
        assertThrows(DadosInvalidosException.class, () -> new PeriodoAgenda(inicio, inicio.minusMinutes(1)));
        assertThrows(DadosInvalidosException.class, () -> new PeriodoAgenda(inicio, inicio));
    }

    private int tentarReservar(Referencia referencia, Profissional profissional, PeriodoAgenda periodo,
                              AtomicInteger gravacoes) {
        try {
            agenda.reservar(referencia, 1, profissional, periodo, gravacoes::incrementAndGet);
            return 1;
        } catch (AtendimentoIndisponivelException exception) {
            return 0;
        }
    }
}

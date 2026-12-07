package br.com.vitalis.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.TransactionSystemException;

import br.com.vitalis.entity.Profissional;
import br.com.vitalis.exceptions.AtendimentoIndisponivelException;
import br.com.vitalis.exceptions.ConflitoException;
import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.model.CadastroCirurgia;
import br.com.vitalis.model.CadastroPaciente;
import br.com.vitalis.model.CadastroProfissional;
import br.com.vitalis.model.CadastroSala;
import br.com.vitalis.model.CriarConsultaRequest;
import br.com.vitalis.model.PeriodoAgenda;
import br.com.vitalis.model.TipoConsulta;

/**
 * Agenda comum de consultas e cirurgias, conferida no banco: o profissional não tem dois atendimentos no mesmo
 * horário e o paciente não tem dois atendimentos simultâneos, qualquer que seja a modalidade.
 */
@SpringBootTest
@ActiveProfiles("test")
class AgendaServiceTest {
    private final LocalDateTime amanha = LocalDateTime.now().plusDays(1).truncatedTo(ChronoUnit.DAYS).withHour(8);

    @Autowired
    private PacienteService pacientes;
    @Autowired
    private ProfissionalService profissionais;
    @Autowired
    private SalaService salas;
    @Autowired
    private ConsultaService consultas;
    @Autowired
    private CirurgiaService cirurgias;

    @Test
    void consultaDoPacienteNaoCaiDentroDeCirurgiaEOFimDaCirurgiaFicaLivre() {
        long paciente = paciente("720.000.000-01");
        long clinico = profissional(Profissional.Categoria.CLINICO_GERAL, "CRM AGD-1");
        cirurgia(paciente, profissional(Profissional.Categoria.CIRURGIAO, "CRM AGD-2"), sala("AGD-1"), amanha, 120);

        AtendimentoIndisponivelException erro = assertThrows(AtendimentoIndisponivelException.class,
                () -> consulta(paciente, clinico, amanha.plusMinutes(60)));
        assertEquals("O paciente já possui um atendimento neste horário.", erro.getMessage());
        assertEquals(0, consultas.listar(paciente, null, null).size());

        consulta(paciente, clinico, amanha.plusMinutes(120));
        assertEquals(1, consultas.listar(paciente, null, null).size());
    }

    @Test
    void cirurgiaNaoSeSobrepoeAConsultaDoPaciente() {
        long paciente = paciente("721.000.000-01");
        long cirurgiao = profissional(Profissional.Categoria.CIRURGIAO, "CRM AGD-3");
        long sala = sala("AGD-2");
        consulta(paciente, profissional(Profissional.Categoria.CLINICO_GERAL, "CRM AGD-4"), amanha.plusMinutes(30));

        AtendimentoIndisponivelException erro = assertThrows(AtendimentoIndisponivelException.class,
                () -> cirurgia(paciente, cirurgiao, sala, amanha, 60));
        assertEquals("O paciente já possui um atendimento neste horário.", erro.getMessage());
        assertEquals(0, cirurgias.listar(paciente, null).size());
        assertTrue(salas.listarReservas(sala, null).isEmpty());

        cirurgia(paciente, cirurgiao, sala, amanha.plusMinutes(60), 60);
        assertEquals(1, cirurgias.listar(paciente, null).size());
    }

    @Test
    void cirurgiaoNaoTemDuasCirurgiasSobrepostasMesmoEmSalasDiferentes() {
        long cirurgiao = profissional(Profissional.Categoria.CIRURGIAO, "CRM AGD-5");
        cirurgia(paciente("722.000.000-01"), cirurgiao, sala("AGD-3"), amanha, 120);
        long outroPaciente = paciente("722.000.000-02");
        long outraSala = sala("AGD-4");

        AtendimentoIndisponivelException erro = assertThrows(AtendimentoIndisponivelException.class,
                () -> cirurgia(outroPaciente, cirurgiao, outraSala, amanha.plusMinutes(90), 60));
        assertEquals("O profissional já possui um atendimento neste horário.", erro.getMessage());

        cirurgia(outroPaciente, cirurgiao, outraSala, amanha.plusMinutes(120), 60);
    }

    @Test
    void cirurgiaComSalaOcupadaLancaAtendimentoIndisponivel() {
        long sala = sala("AGD-5");
        cirurgia(paciente("723.000.000-01"), profissional(Profissional.Categoria.CIRURGIAO, "CRM AGD-6"), sala,
                amanha, 60);
        long outroCirurgiao = profissional(Profissional.Categoria.CIRURGIAO, "CRM AGD-7");
        long outroPaciente = paciente("723.000.000-02");

        assertThrows(AtendimentoIndisponivelException.class,
                () -> cirurgia(outroPaciente, outroCirurgiao, sala, amanha.plusMinutes(30), 60));
    }

    /**
     * Uma consulta e uma cirurgia disputam o mesmo horário do paciente ao mesmo tempo: só uma é gravada. A outra
     * é recusada pela regra da agenda ou, se as transações se cruzarem, pelo conflito de escrita no paciente.
     */
    @Test
    void apenasUmAtendimentoEGravadoQuandoConsultaECirurgiaDisputamOPaciente() throws Exception {
        long paciente = paciente("724.000.000-01");
        long clinico = profissional(Profissional.Categoria.CLINICO_GERAL, "CRM AGD-8");
        long cirurgiao = profissional(Profissional.Categoria.CIRURGIAO, "CRM AGD-9");
        long sala = sala("AGD-6");
        var prontos = new CountDownLatch(2);
        var inicio = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);

        try {
            var primeira = executor.submit(tentativa(() -> consulta(paciente, clinico, amanha), prontos, inicio));
            var segunda = executor.submit(tentativa(() -> cirurgia(paciente, cirurgiao, sala, amanha, 60),
                    prontos, inicio));
            assertTrue(prontos.await(5, TimeUnit.SECONDS));
            inicio.countDown();

            boolean consultaGravada = primeira.get(10, TimeUnit.SECONDS);
            boolean cirurgiaGravada = segunda.get(10, TimeUnit.SECONDS);
            assertTrue(consultaGravada ^ cirurgiaGravada);
            assertEquals(consultaGravada ? 1 : 0, consultas.listar(paciente, null, null).size());
            assertEquals(cirurgiaGravada ? 1 : 0, cirurgias.listar(paciente, null).size());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rejeitaIntervaloComFimAnteriorOuIgualAoInicio() {
        assertThrows(DadosInvalidosException.class, () -> new PeriodoAgenda(amanha, amanha.minusMinutes(1)));
        assertThrows(DadosInvalidosException.class, () -> new PeriodoAgenda(amanha, amanha));
    }

    private Callable<Boolean> tentativa(Runnable agendamento, CountDownLatch prontos, CountDownLatch inicio) {
        return () -> {
            prontos.countDown();
            assertTrue(inicio.await(5, TimeUnit.SECONDS));
            try {
                agendamento.run();
                return true;
            } catch (ConflitoException | DataAccessException | TransactionSystemException exception) {
                return false;
            }
        };
    }

    private void consulta(long paciente, long clinico, LocalDateTime horario) {
        consultas.cadastrar(new CriarConsultaRequest(TipoConsulta.ROTINA, paciente, clinico, horario.toLocalDate(),
                horario.toLocalTime(), "Retorno", null));
    }

    private void cirurgia(long paciente, long cirurgiao, long sala, LocalDateTime inicio, int duracao) {
        cirurgias.agendar(new CadastroCirurgia(paciente, cirurgiao, sala, "Apendicectomia", "Eletiva", inicio,
                duracao, null));
    }

    private long paciente(String cpf) {
        return pacientes.cadastrar(new CadastroPaciente("Paciente " + cpf, cpf, null, null, null, null, null))
                .getId();
    }

    private long profissional(Profissional.Categoria categoria, String registro) {
        String area = categoria == Profissional.Categoria.CIRURGIAO ? "Cirurgia geral" : null;
        return profissionais.cadastrar(new CadastroProfissional(categoria, "Ana Costa", registro, "555-0101",
                "ana@example.com", true, null, area)).getId();
    }

    private long sala(String numero) {
        return salas.cadastrar(new CadastroSala(numero, "2")).getId();
    }
}

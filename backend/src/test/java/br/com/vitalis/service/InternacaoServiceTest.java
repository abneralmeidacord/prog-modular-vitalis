package br.com.vitalis.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.test.context.ActiveProfiles;

import br.com.vitalis.entity.Internacao;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.entity.Quarto;
import br.com.vitalis.exceptions.ConflitoException;
import br.com.vitalis.exceptions.QuartoSemVagasException;
import br.com.vitalis.model.CadastroInternacao;
import br.com.vitalis.model.CadastroPaciente;
import br.com.vitalis.model.CadastroProfissional;
import br.com.vitalis.model.CadastroQuarto;
import br.com.vitalis.model.TipoQuarto;

/** Cenários de ocupação e alta pelo InternacaoService, lidos de volta do banco a cada passo. */
@SpringBootTest
@ActiveProfiles("test")
class InternacaoServiceTest {
    @Autowired
    private PacienteService pacientes;
    @Autowired
    private ProfissionalService profissionais;
    @Autowired
    private QuartoService quartos;
    @Autowired
    private InternacaoService internacoes;

    @Test
    void deveOcuparELiberarLeitoNaAlta() {
        long profissional = profissional("CRM SVC-1");
        Quarto quarto = quarto("SVC-401", TipoQuarto.ENFERMARIA, 2);

        Internacao internacao = internar(paciente("701.000.000-01"), profissional, quarto);

        assertEquals(1, quartos.buscar(quarto.getId()).getOcupados());
        assertEquals(Internacao.Status.ATIVA, internacoes.buscar(internacao.getId()).getStatus());

        internacoes.registrarAlta(internacao.getId(), null);

        assertEquals(0, quartos.buscar(quarto.getId()).getOcupados());
        assertEquals(Internacao.Status.ENCERRADA, internacoes.buscar(internacao.getId()).getStatus());
    }

    @Test
    void deveImpedirInternacaoDuplicada() {
        long profissional = profissional("CRM SVC-2");
        Quarto quarto = quarto("SVC-402", TipoQuarto.ENFERMARIA, 2);
        long paciente = paciente("702.000.000-01");

        internar(paciente, profissional, quarto);

        assertThrows(ConflitoException.class, () -> internar(paciente, profissional, quarto));
        assertEquals(1, quartos.buscar(quarto.getId()).getOcupados());
    }

    @Test
    void deveImpedirInternacaoSemVagas() {
        long profissional = profissional("CRM SVC-3");
        Quarto quarto = quarto("SVC-403", TipoQuarto.ISOLAMENTO, 1);
        long segundoPaciente = paciente("703.000.000-02");

        internar(paciente("703.000.000-01"), profissional, quarto);

        assertThrows(QuartoSemVagasException.class, () -> internar(segundoPaciente, profissional, quarto));
        assertEquals(1, quartos.buscar(quarto.getId()).getOcupados());
        assertEquals(0, pacientes.listarInternacoes(segundoPaciente).size());
    }

    /**
     * Duas internações disputam a última vaga ao mesmo tempo: só uma é gravada. A outra é recusada pela regra
     * de lotação ou, se as transações se cruzarem, pelo conflito de escrita no documento do quarto.
     */
    @Test
    void apenasUmPacienteOcupaUltimaVagaEmSolicitacoesConcorrentes() throws Exception {
        long profissional = profissional("CRM SVC-7");
        Quarto quarto = quarto("SVC-407", TipoQuarto.ISOLAMENTO, 1);
        long primeiro = paciente("707.000.000-01");
        long segundo = paciente("707.000.000-02");
        var prontos = new CountDownLatch(2);
        var inicio = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);

        try {
            var primeira = executor.submit(tentativaDeInternacao(primeiro, profissional, quarto, prontos, inicio));
            var segunda = executor.submit(tentativaDeInternacao(segundo, profissional, quarto, prontos, inicio));
            assertTrue(prontos.await(5, TimeUnit.SECONDS));
            inicio.countDown();

            boolean primeiroInternado = primeira.get(10, TimeUnit.SECONDS);
            boolean segundoInternado = segunda.get(10, TimeUnit.SECONDS);
            assertTrue(primeiroInternado ^ segundoInternado);
            Quarto gravado = quartos.buscar(quarto.getId());
            assertEquals(1, gravado.getOcupados());
            assertEquals(0, gravado.getDisponiveis());
            assertEquals(1, internacoes.listar(null, null, quarto.getId()).size());
            assertTrue(pacientes.listarInternacoes(primeiroInternado ? segundo : primeiro).isEmpty());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void deveImpedirAltaDuplicada() {
        long profissional = profissional("CRM SVC-4");
        Quarto quarto = quarto("SVC-404", TipoQuarto.UTI, 1);
        Internacao internacao = internar(paciente("704.000.000-01"), profissional, quarto);

        internacoes.registrarAlta(internacao.getId(), null);

        assertThrows(ConflitoException.class, () -> internacoes.registrarAlta(internacao.getId(), null));
        assertEquals(0, quartos.buscar(quarto.getId()).getOcupados());
    }

    private long profissional(String registro) {
        return profissionais.cadastrar(new CadastroProfissional(Profissional.Categoria.CLINICO_GERAL,
                "Paula Mendes", registro, "555-0100", "paula@example.com", true, null, null)).getId();
    }

    private Quarto quarto(String numero, TipoQuarto tipo, int capacidade) {
        return quartos.cadastrar(new CadastroQuarto(numero, "4", tipo, capacidade));
    }

    private long paciente(String cpf) {
        return pacientes.cadastrar(new CadastroPaciente("Paciente " + cpf, cpf, null, null, null, null, null))
                .getId();
    }

    private Callable<Boolean> tentativaDeInternacao(long paciente, long profissional, Quarto quarto,
            CountDownLatch prontos, CountDownLatch inicio) {
        return () -> {
            prontos.countDown();
            assertTrue(inicio.await(5, TimeUnit.SECONDS));
            try {
                internar(paciente, profissional, quarto);
                return true;
            } catch (ConflitoException | DataAccessException exception) {
                return false;
            }
        };
    }

    private Internacao internar(long paciente, long profissional, Quarto quarto) {
        return internacoes.internar(new CadastroInternacao(paciente, profissional, quarto.getId(), null, null));
    }
}

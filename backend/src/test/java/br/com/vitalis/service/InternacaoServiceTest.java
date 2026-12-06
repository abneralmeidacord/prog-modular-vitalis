package br.com.vitalis.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import br.com.vitalis.entity.Internacao;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.entity.Quarto;
import br.com.vitalis.exceptions.ConflitoException;
import br.com.vitalis.model.CadastroInternacao;
import br.com.vitalis.model.CadastroPaciente;
import br.com.vitalis.model.CadastroProfissional;
import br.com.vitalis.model.CadastroQuarto;
import br.com.vitalis.model.TipoQuarto;

/** Cenários de ocupação e alta pelo InternacaoService, lidos de volta do banco a cada passo. */
@SpringBootTest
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

        assertThrows(ConflitoException.class, () -> internar(segundoPaciente, profissional, quarto));
        assertEquals(1, quartos.buscar(quarto.getId()).getOcupados());
        assertEquals(0, pacientes.listarInternacoes(segundoPaciente).size());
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

    private Internacao internar(long paciente, long profissional, Quarto quarto) {
        return internacoes.internar(new CadastroInternacao(paciente, profissional, quarto.getId(), null, null));
    }
}

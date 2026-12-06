package br.com.vitalis.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import br.com.vitalis.entity.AtendimentoEmergencial;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.model.CadastroEmergencia;
import br.com.vitalis.model.CadastroPaciente;
import br.com.vitalis.model.CadastroProfissional;
import br.com.vitalis.model.PrioridadeEmergencia;
import br.com.vitalis.model.StatusAtendimento;

class AtendimentoEmergencialServiceTest {
    private AtendimentoEmergencialService service;
    private PacienteService pacienteService;
    private ProfissionalService profissionalService;

    @BeforeEach
    void configurar() {
        pacienteService = new PacienteService();
        profissionalService = new ProfissionalService();
        service = new AtendimentoEmergencialService(pacienteService, profissionalService);
        pacienteService.cadastrar(new CadastroPaciente("Maria Silva", "12345678901",
                LocalDate.of(1990, 1, 1), "31999999999", "maria@example.com", null, null));
        profissionalService.cadastrar(new CadastroProfissional(Profissional.Categoria.CLINICO_GERAL,
                "Ana Costa", "CRM 123", "3133333333", "ana@example.com", true, null, null));
    }

    @Test
    void cadastraEListaPorPrioridadeDaMaisAltaParaMaisBaixa() {
        service.cadastrar(new CadastroEmergencia(1L, 1L, PrioridadeEmergencia.BAIXA));
        service.cadastrar(new CadastroEmergencia(1L, 1L, PrioridadeEmergencia.CRITICA));
        service.cadastrar(new CadastroEmergencia(1L, 1L, PrioridadeEmergencia.MODERADA));
        service.cadastrar(new CadastroEmergencia(1L, 1L, PrioridadeEmergencia.ALTA));

        assertEquals(
                java.util.List.of(PrioridadeEmergencia.CRITICA, PrioridadeEmergencia.ALTA,
                        PrioridadeEmergencia.MODERADA, PrioridadeEmergencia.BAIXA),
                service.listar(null, null, null, null).stream().map(AtendimentoEmergencial::getPrioridade).toList());
    }

    @Test
    void filtraAtendimentosPorPacienteEStatus() {
        service.cadastrar(new CadastroEmergencia(1L, 1L, PrioridadeEmergencia.ALTA));
        service.iniciar(1);

        assertEquals(1, service.listar(null, StatusAtendimento.EM_ANDAMENTO, 1L, null).size());
        assertEquals(0, service.listar(null, StatusAtendimento.CONCLUIDO, 1L, null).size());
    }

    @Test
    void rejeitaCadastroSemCamposObrigatorios() {
        assertThrows(DadosInvalidosException.class, () -> service.cadastrar(null));
        assertThrows(DadosInvalidosException.class,
                () -> service.cadastrar(new CadastroEmergencia(1L, 1L, null)));
    }

    @Test
    void rejeitaConcluirEmergenciaAntesDeIniciar() {
        service.cadastrar(new CadastroEmergencia(1L, 1L, PrioridadeEmergencia.CRITICA));

        assertThrows(IllegalStateException.class, () -> service.concluir(1));
        assertEquals(StatusAtendimento.AGUARDANDO_AVALIACAO, service.buscar(1).getStatus());
    }
}

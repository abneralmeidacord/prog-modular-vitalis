package br.com.vitalis.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import br.com.vitalis.entity.AtendimentoEmergencial;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.model.CadastroEmergencia;
import br.com.vitalis.model.CadastroPaciente;
import br.com.vitalis.model.CadastroProfissional;
import br.com.vitalis.model.PrioridadeEmergencia;
import br.com.vitalis.model.StatusAtendimento;

@SpringBootTest
@ActiveProfiles("test")
class AtendimentoEmergencialServiceTest {
    private static int sequencia;

    @Autowired
    private AtendimentoEmergencialService service;
    @Autowired
    private PacienteService pacienteService;
    @Autowired
    private ProfissionalService profissionalService;

    private long paciente;
    private long profissional;

    @BeforeEach
    void configurar() {
        int numero = ++sequencia;
        paciente = pacienteService.cadastrar(new CadastroPaciente("Maria Silva",
                String.format("9%02d.100.000-00", numero), LocalDate.of(1990, 1, 1), "31999999999",
                "maria@example.com", null, null)).getId();
        profissional = profissionalService.cadastrar(new CadastroProfissional(Profissional.Categoria.CLINICO_GERAL,
                "Ana Costa", "CRM EMS-" + numero, "3133333333", "ana@example.com", true, null, null)).getId();
    }

    @Test
    void cadastraEListaPorPrioridadeDaMaisAltaParaMaisBaixa() {
        service.cadastrar(new CadastroEmergencia(paciente, profissional, PrioridadeEmergencia.BAIXA));
        service.cadastrar(new CadastroEmergencia(paciente, profissional, PrioridadeEmergencia.CRITICA));
        service.cadastrar(new CadastroEmergencia(paciente, profissional, PrioridadeEmergencia.MODERADA));
        service.cadastrar(new CadastroEmergencia(paciente, profissional, PrioridadeEmergencia.ALTA));

        assertEquals(
                List.of(PrioridadeEmergencia.CRITICA, PrioridadeEmergencia.ALTA,
                        PrioridadeEmergencia.MODERADA, PrioridadeEmergencia.BAIXA),
                service.listar(null, null, paciente, null).stream().map(AtendimentoEmergencial::getPrioridade)
                        .toList());
    }

    @Test
    void filtraAtendimentosPorPacienteEStatus() {
        long id = service.cadastrar(new CadastroEmergencia(paciente, profissional, PrioridadeEmergencia.ALTA))
                .getId();
        service.iniciar(id);

        assertEquals(1, service.listar(null, StatusAtendimento.EM_ANDAMENTO, paciente, null).size());
        assertEquals(0, service.listar(null, StatusAtendimento.CONCLUIDO, paciente, null).size());
    }

    @Test
    void rejeitaCadastroSemCamposObrigatorios() {
        assertThrows(DadosInvalidosException.class, () -> service.cadastrar(null));
        assertThrows(DadosInvalidosException.class,
                () -> service.cadastrar(new CadastroEmergencia(paciente, profissional, null)));
    }

    @Test
    void rejeitaConcluirEmergenciaAntesDeIniciar() {
        long id = service.cadastrar(new CadastroEmergencia(paciente, profissional, PrioridadeEmergencia.CRITICA))
                .getId();

        assertThrows(IllegalStateException.class, () -> service.concluir(id));
        assertEquals(StatusAtendimento.AGUARDANDO_AVALIACAO, service.buscar(id).getStatus());
    }
}

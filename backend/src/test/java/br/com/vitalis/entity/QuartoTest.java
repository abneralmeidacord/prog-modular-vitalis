
package br.com.vitalis.entity;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import br.com.vitalis.exceptions.QuartoSemVagasException;
import br.com.vitalis.model.TipoQuarto;

class QuartoTest {

    @Test
    void deveCriarQuartoDisponivel() {
        Quarto quarto = new Quarto(
            1L, "101", "1", TipoQuarto.ENFERMARIA, 2
        );

        assertEquals(2, quarto.getDisponiveis());
        assertTrue(quarto.isDisponivel());
    }

    @Test
    void deveOcuparQuarto() {
        Quarto quarto = new Quarto(
            1L, "102", "1", TipoQuarto.ENFERMARIA, 2
        );

        quarto.ocupar();

        assertEquals(1, quarto.getOcupados());
        assertEquals(1, quarto.getDisponiveis());
    }

    @Test
    void deveImpedirSuperlotacao() {
        Quarto quarto = new Quarto(
            1L, "103", "1", TipoQuarto.ISOLAMENTO, 1
        );

        quarto.ocupar();

        assertThrows(
            QuartoSemVagasException.class,
            quarto::ocupar
        );
        assertEquals(1, quarto.getOcupados());
        assertEquals(0, quarto.getDisponiveis());
    }

    @Test
    void deveLiberarLeito() {
        Quarto quarto = new Quarto(
            1L, "104", "1", TipoQuarto.UTI, 1
        );

        quarto.ocupar();
        quarto.liberar();

        assertEquals(0, quarto.getOcupados());
        assertTrue(quarto.isDisponivel());
    }

    @ParameterizedTest
    @EnumSource(TipoQuarto.class)
    void validaLimitesDeCapacidadePorTipo(TipoQuarto tipo) {
        int maximo = tipo.getCapacidadeMaxima();
        assertEquals(maximo, new Quarto(1L, "105", "1", tipo, maximo).getDisponiveis());
        assertThrows(IllegalArgumentException.class, () -> new Quarto(1L, "105", "1", tipo, 0));
        assertThrows(IllegalArgumentException.class, () -> new Quarto(1L, "105", "1", tipo, maximo + 1));
    }

    @Test
    void deveImpedirLiberacaoDeQuartoVazio() {
        Quarto quarto = new Quarto(
            1L, "106", "1", TipoQuarto.ENFERMARIA, 2
        );

        assertThrows(
            IllegalStateException.class,
            quarto::liberar
        );
    }
}

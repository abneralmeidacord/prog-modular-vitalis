package br.com.vitalis.model;

import java.util.List;
import java.util.Map;

public record IndicadoresGerenciais(
        long consultasRealizadasNoPeriodo,
        Map<String, Long> atendimentosPorModalidade,
        long quartosDisponiveis,
        long quartosOcupados,
        List<AtendimentosPorProfissional> atendimentosPorProfissional) {

    public record AtendimentosPorProfissional(long profissionalId, String profissional, long total) {
    }
}

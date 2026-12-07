package br.com.vitalis.service;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

import org.springframework.stereotype.Service;

import br.com.vitalis.entity.Profissional;
import br.com.vitalis.exceptions.AtendimentoIndisponivelException;
import br.com.vitalis.model.PeriodoAgenda;

@Service
public class AgendaService {
    public enum Modalidade {
        CONSULTA, CIRURGIA
    }

    public record Referencia(Modalidade modalidade, long id) {}

    private record Reserva(long pacienteId, long profissionalId, PeriodoAgenda periodo) {}

    private final Map<Referencia, Reserva> reservas = new LinkedHashMap<>();

    /**
     * A gravação e a alteração da reserva são serializadas enquanto o armazenamento é em memória.
     * Use a mesma referência ao reagendar e chame liberar no cancelamento.
     * Com banco de dados, a verificação e a gravação da reserva devem compor a mesma transação.
     */
    public synchronized <T> T reservar(Referencia referencia, long pacienteId, Profissional profissional,
                                        PeriodoAgenda periodo, Supplier<T> gravarAtendimento) {
        if (!profissional.isDisponivel()) {
            throw new AtendimentoIndisponivelException("O profissional selecionado não está disponível.");
        }
        long profissionalId = profissional.getId();
        for (var entrada : reservas.entrySet()) {
            Reserva reserva = entrada.getValue();
            if (entrada.getKey().equals(referencia) || !reserva.periodo().sobrepoe(periodo)) {
                continue;
            }
            if (reserva.profissionalId() == profissionalId) {
                throw new AtendimentoIndisponivelException("O profissional já possui um atendimento neste horário.");
            }
            if (reserva.pacienteId() == pacienteId) {
                throw new AtendimentoIndisponivelException("O paciente já possui um atendimento neste horário.");
            }
        }

        T atendimento = gravarAtendimento.get();
        reservas.put(referencia, new Reserva(pacienteId, profissionalId, periodo));
        return atendimento;
    }

    public synchronized <T> T liberar(Referencia referencia, Supplier<T> atualizarAtendimento) {
        T atendimento = atualizarAtendimento.get();
        reservas.remove(referencia);
        return atendimento;
    }
}

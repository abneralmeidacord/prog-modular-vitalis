package br.com.vitalis.model;

public record CadastroEmergencia(Long pacienteId, Long profissionalId, PrioridadeEmergencia prioridade,
        String observacoes) {
}

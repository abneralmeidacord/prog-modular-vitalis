package br.com.vitalis.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import br.com.vitalis.document.AtendimentoEmergencialDocument;

public interface AtendimentoEmergencialRepository extends MongoRepository<AtendimentoEmergencialDocument, Long> {
    List<AtendimentoEmergencialDocument> findByPacienteIdOrderByIdAsc(long pacienteId);

    List<AtendimentoEmergencialDocument> findAllByOrderByIdAsc();
}

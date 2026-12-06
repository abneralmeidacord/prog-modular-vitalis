package br.com.vitalis.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import br.com.vitalis.document.ProcedimentoCirurgicoDocument;

public interface ProcedimentoCirurgicoRepository extends MongoRepository<ProcedimentoCirurgicoDocument, Long> {
    List<ProcedimentoCirurgicoDocument> findByPacienteIdOrderByIdAsc(long pacienteId);

    List<ProcedimentoCirurgicoDocument> findAllByOrderByIdAsc();
}

package br.com.vitalis.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import br.com.vitalis.document.ConsultaDocument;

public interface ConsultaRepository extends MongoRepository<ConsultaDocument, Long> {
    List<ConsultaDocument> findAllByOrderByIdAsc();

    List<ConsultaDocument> findByPacienteIdOrderByIdAsc(long pacienteId);
}

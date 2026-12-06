package br.com.vitalis.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import br.com.vitalis.document.InternacaoDocument;

public interface InternacaoRepository extends MongoRepository<InternacaoDocument, Long> {
    List<InternacaoDocument> findAllByOrderByIdAsc();

    List<InternacaoDocument> findByPacienteIdOrderByIdAsc(long pacienteId);
}

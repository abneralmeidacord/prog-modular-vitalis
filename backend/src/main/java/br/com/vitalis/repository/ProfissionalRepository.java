package br.com.vitalis.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import br.com.vitalis.document.ProfissionalDocument;

public interface ProfissionalRepository extends MongoRepository<ProfissionalDocument, Long> {
    boolean existsByRegistroNormalizado(String registroNormalizado);

    List<ProfissionalDocument> findAllByOrderByIdAsc();
}

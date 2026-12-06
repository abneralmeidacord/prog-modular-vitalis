package br.com.vitalis.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import br.com.vitalis.document.SalaDocument;

public interface SalaRepository extends MongoRepository<SalaDocument, Long> {
    boolean existsByNumeroNormalizado(String numeroNormalizado);

    List<SalaDocument> findAllByOrderByIdAsc();
}

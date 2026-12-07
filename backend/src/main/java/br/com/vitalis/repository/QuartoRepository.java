package br.com.vitalis.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import br.com.vitalis.document.QuartoDocument;

public interface QuartoRepository extends MongoRepository<QuartoDocument, Long> {
    boolean existsByNumeroNormalizado(String numeroNormalizado);

    List<QuartoDocument> findAllByOrderByIdAsc();
}

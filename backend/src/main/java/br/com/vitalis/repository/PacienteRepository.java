package br.com.vitalis.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import br.com.vitalis.document.PacienteDocument;

public interface PacienteRepository extends MongoRepository<PacienteDocument, Long> {
    boolean existsByCpf(String cpf);

    List<PacienteDocument> findAllByOrderByIdAsc();
}

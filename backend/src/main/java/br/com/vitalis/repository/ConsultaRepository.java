package br.com.vitalis.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import br.com.vitalis.document.ConsultaDocument;

public interface ConsultaRepository extends MongoRepository<ConsultaDocument, Long> {
    List<ConsultaDocument> findAllByOrderByIdAsc();

    List<ConsultaDocument> findByPacienteIdOrderByIdAsc(long pacienteId);

    /** Confere se o profissional já tem, no mesmo horário, outra consulta que ainda ocupa a agenda. */
    boolean existsByProfissionalIdAndDataHoraInicioAndOcupaAgendaTrueAndIdNot(long profissionalId,
            LocalDateTime dataHoraInicio, Long idIgnorado);
}

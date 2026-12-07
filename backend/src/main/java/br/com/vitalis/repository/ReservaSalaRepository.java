package br.com.vitalis.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import br.com.vitalis.document.ReservaSalaDocument;
import br.com.vitalis.entity.ReservaSala;

public interface ReservaSalaRepository extends MongoRepository<ReservaSalaDocument, Long> {
    Optional<ReservaSalaDocument> findByCirurgiaId(long cirurgiaId);

    List<ReservaSalaDocument> findBySalaIdOrderByInicioAsc(long salaId);

    /** Reservas da sala que se sobrepõem ao intervalo: começam antes do fim e terminam depois do início. */
    boolean existsBySalaIdAndStatusAndInicioLessThanAndFimGreaterThan(long salaId, ReservaSala.Status status,
            LocalDateTime fim, LocalDateTime inicio);

    /** Reservas do cirurgião que se sobrepõem ao intervalo. */
    boolean existsByCirurgiaoIdAndStatusAndInicioLessThanAndFimGreaterThan(long cirurgiaoId,
            ReservaSala.Status status, LocalDateTime fim, LocalDateTime inicio);

    /** Todas as reservas ativas que se sobrepõem ao intervalo, para saber quais salas estão ocupadas. */
    List<ReservaSalaDocument> findByStatusAndInicioLessThanAndFimGreaterThan(ReservaSala.Status status,
            LocalDateTime fim, LocalDateTime inicio);
}

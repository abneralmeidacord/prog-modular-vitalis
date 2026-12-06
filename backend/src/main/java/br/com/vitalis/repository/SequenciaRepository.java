package br.com.vitalis.repository;

import org.bson.Document;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gera os IDs numéricos de cada coleção, mantendo os IDs que a API e o frontend já usam.
 * Roda fora da transação da operação: um ID reservado por uma operação rejeitada só deixa um intervalo
 * na numeração, e o contador não vira ponto de disputa entre transações.
 */
@Repository
public class SequenciaRepository {
    public static final String COLECAO = "contadores";

    private final MongoOperations mongo;

    public SequenciaRepository(MongoOperations mongo) {
        this.mongo = mongo;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public long proximoId(String colecao) {
        Document contador = mongo.findAndModify(
                Query.query(Criteria.where("_id").is(colecao)),
                new Update().inc("valor", 1L),
                FindAndModifyOptions.options().returnNew(true).upsert(true),
                Document.class,
                COLECAO);
        return ((Number) contador.get("valor")).longValue();
    }
}

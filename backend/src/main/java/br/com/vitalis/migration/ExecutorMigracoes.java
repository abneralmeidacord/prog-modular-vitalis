package br.com.vitalis.migration;

import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;

/**
 * Aplica as migrações pendentes ao iniciar a aplicação, antes de o servidor aceitar requisições,
 * e confere se o MongoDB aceita transações.
 */
@Component
public class ExecutorMigracoes implements InitializingBean {
    public static final String COLECAO = "migracoes";

    private static final Logger LOG = LoggerFactory.getLogger(ExecutorMigracoes.class);

    private final MongoTemplate mongo;
    private final List<Migracao> migracoes;

    public ExecutorMigracoes(MongoTemplate mongo, List<Migracao> migracoes) {
        this.mongo = mongo;
        this.migracoes = migracoes;
    }

    @Override
    public void afterPropertiesSet() {
        MongoDatabase banco = mongo.getDb();
        exigirSuporteATransacoes(banco);

        MongoCollection<Document> registro = banco.getCollection(COLECAO);
        Set<Integer> aplicadas = new HashSet<>();
        registro.find().forEach(documento -> aplicadas.add(documento.getInteger("_id")));

        migracoes.stream()
                .sorted(Comparator.comparingInt(Migracao::versao))
                .filter(migracao -> !aplicadas.contains(migracao.versao()))
                .forEach(migracao -> {
                    LOG.info("Aplicando migração V{}: {}", migracao.versao(), migracao.descricao());
                    migracao.aplicar(banco);
                    registro.insertOne(new Document("_id", migracao.versao())
                            .append("descricao", migracao.descricao())
                            .append("aplicadaEm", new Date()));
                });
    }

    private static void exigirSuporteATransacoes(MongoDatabase banco) {
        Document status = banco.runCommand(new Document("hello", 1));
        boolean replicaSet = status.containsKey("setName");
        boolean roteador = "isdbgrid".equals(status.getString("msg"));
        if (!replicaSet && !roteador) {
            throw new IllegalStateException("O MongoDB precisa rodar como replica set para as transações do Vitalis. "
                    + "Use o docker-compose.yml do projeto ou um cluster do MongoDB Atlas (veja o README).");
        }
    }
}

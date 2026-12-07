package br.com.vitalis;

import org.bson.Document;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import br.com.vitalis.migration.ExecutorMigracoes;

/**
 * Esvazia o banco de teste uma vez por contexto do Spring, mantendo coleções, índices e o registro de
 * migrações. Só existe no perfil test, que apenas os testes ativam: rodando a aplicação (inclusive pelo
 * VSCode, que pode incluir as classes de teste), ela não é criada. Também só roda em bancos cujo nome
 * termina em _test, para nunca apagar dados reais.
 */
@Component
@Profile("test")
public class LimpezaBancoTeste implements InitializingBean {
    private final MongoTemplate mongo;

    public LimpezaBancoTeste(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public void afterPropertiesSet() {
        String banco = mongo.getDb().getName();
        if (!banco.endsWith("_test")) {
            throw new IllegalStateException("Os testes apagam os dados do banco. Use um banco terminado em _test, "
                    + "não " + banco + ".");
        }
        for (String colecao : mongo.getCollectionNames()) {
            if (!colecao.equals(ExecutorMigracoes.COLECAO) && !colecao.startsWith("system.")) {
                mongo.getCollection(colecao).deleteMany(new Document());
            }
        }
    }
}

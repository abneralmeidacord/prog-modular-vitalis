package br.com.vitalis.config;

import java.util.Collection;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.config.AbstractMongoClientConfiguration;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions.MongoConverterConfigurationAdapter;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;

/**
 * Conexão com o MongoDB. A URI vem da propriedade {@code vitalis.mongodb.uri} (variável de ambiente
 * {@code MONGODB_URI}) e precisa indicar o nome do banco, por exemplo {@code mongodb://localhost:27017/vitalis}.
 */
@Configuration
@EnableMongoRepositories(basePackages = "br.com.vitalis.repository")
public class MongoConfig extends AbstractMongoClientConfiguration {
    private final ConnectionString uri;

    public MongoConfig(@Value("${vitalis.mongodb.uri:}") String uri) {
        if (uri == null || uri.isBlank()) {
            throw new IllegalStateException(
                    "Configure a URI do MongoDB na variável de ambiente MONGODB_URI "
                    + "ou em vitalis.mongodb.uri no application.properties.");
        }
        this.uri = new ConnectionString(uri.strip());
        if (this.uri.getDatabase() == null || this.uri.getDatabase().isBlank()) {
            throw new IllegalStateException(
                    "A URI do MongoDB precisa indicar o banco, por exemplo mongodb://localhost:27017/vitalis.");
        }
    }

    @Override
    protected String getDatabaseName() {
        return uri.getDatabase();
    }

    @Override
    protected void configureClientSettings(MongoClientSettings.Builder builder) {
        builder.applyConnectionString(uri);
    }

    /** Datas e horários gravados como datas BSON em UTC, sem depender do fuso da máquina. */
    @Override
    protected void configureConverters(MongoConverterConfigurationAdapter adapter) {
        adapter.useNativeDriverJavaTimeCodecs();
    }

    /** Os índices são criados pelas migrações versionadas, não pelas anotações. */
    @Override
    protected boolean autoIndexCreation() {
        return false;
    }

    @Override
    protected Collection<String> getMappingBasePackages() {
        return List.of("br.com.vitalis.document");
    }

    /** Habilita {@code @Transactional} nos services. Transações exigem MongoDB em replica set. */
    @Bean
    public MongoTransactionManager transactionManager(MongoDatabaseFactory fabrica) {
        return new MongoTransactionManager(fabrica);
    }
}

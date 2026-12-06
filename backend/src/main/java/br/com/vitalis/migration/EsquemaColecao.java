package br.com.vitalis.migration;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;

import org.bson.Document;
import org.springframework.core.io.ClassPathResource;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.CreateCollectionOptions;
import com.mongodb.client.model.ValidationAction;
import com.mongodb.client.model.ValidationLevel;
import com.mongodb.client.model.ValidationOptions;

/** Cria ou atualiza coleções com o JSON Schema guardado em {@code resources/db/esquema/<versão>}. */
final class EsquemaColecao {
    private EsquemaColecao() {
    }

    static Set<String> colecoesExistentes(MongoDatabase banco) {
        return banco.listCollectionNames().into(new HashSet<>());
    }

    static void aplicar(MongoDatabase banco, Set<String> existentes, String pastaEsquemas, String colecao) {
        Document validador = new Document("$jsonSchema", carregar(pastaEsquemas, colecao));
        if (existentes.contains(colecao)) {
            banco.runCommand(new Document("collMod", colecao)
                    .append("validator", validador)
                    .append("validationLevel", "strict")
                    .append("validationAction", "error"));
            return;
        }
        banco.createCollection(colecao, new CreateCollectionOptions().validationOptions(new ValidationOptions()
                .validator(validador)
                .validationLevel(ValidationLevel.STRICT)
                .validationAction(ValidationAction.ERROR)));
        existentes.add(colecao);
    }

    private static Document carregar(String pastaEsquemas, String colecao) {
        try (InputStream arquivo = new ClassPathResource(pastaEsquemas + colecao + ".json").getInputStream()) {
            return Document.parse(new String(arquivo.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException exception) {
            throw new UncheckedIOException("Esquema da coleção " + colecao + " não encontrado.", exception);
        }
    }
}

package br.com.vitalis.migration;

import com.mongodb.client.MongoDatabase;

/**
 * Uma alteração versionada do esquema do banco. Cada versão é aplicada uma única vez e registrada na
 * coleção {@code migracoes}. Uma migração já aplicada nunca é editada: mudanças entram numa nova versão.
 */
public interface Migracao {
    int versao();

    String descricao();

    void aplicar(MongoDatabase banco);
}

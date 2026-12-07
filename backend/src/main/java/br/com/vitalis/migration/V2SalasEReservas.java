package br.com.vitalis.migration;

import java.util.Set;

import org.springframework.stereotype.Component;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;

import br.com.vitalis.document.AtendimentoEmergencialDocument;
import br.com.vitalis.document.ProcedimentoCirurgicoDocument;
import br.com.vitalis.document.ReservaSalaDocument;
import br.com.vitalis.document.SalaDocument;

/**
 * Cria as salas cirúrgicas e suas reservas, com os índices usados para conferir conflitos de horário,
 * e os índices das listagens de emergências e cirurgias.
 */
@Component
public class V2SalasEReservas implements Migracao {
    private static final String PASTA_ESQUEMAS = "db/esquema/v2/";

    @Override
    public int versao() {
        return 2;
    }

    @Override
    public String descricao() {
        return "Cria salas cirúrgicas, reservas de sala e índices de emergências e cirurgias";
    }

    @Override
    public void aplicar(MongoDatabase banco) {
        Set<String> existentes = EsquemaColecao.colecoesExistentes(banco);
        EsquemaColecao.aplicar(banco, existentes, PASTA_ESQUEMAS, SalaDocument.COLECAO);
        EsquemaColecao.aplicar(banco, existentes, PASTA_ESQUEMAS, ReservaSalaDocument.COLECAO);

        banco.getCollection(SalaDocument.COLECAO).createIndex(Indexes.ascending("numeroNormalizado"),
                new IndexOptions().name("numero_unico").unique(true));

        banco.getCollection(ReservaSalaDocument.COLECAO).createIndex(Indexes.ascending("cirurgiaId"),
                new IndexOptions().name("uma_reserva_por_cirurgia").unique(true));
        banco.getCollection(ReservaSalaDocument.COLECAO).createIndex(
                Indexes.ascending("salaId", "status", "inicio"), new IndexOptions().name("agenda_da_sala"));
        banco.getCollection(ReservaSalaDocument.COLECAO).createIndex(
                Indexes.ascending("cirurgiaoId", "status", "inicio"), new IndexOptions().name("agenda_do_cirurgiao"));

        banco.getCollection(AtendimentoEmergencialDocument.COLECAO).createIndex(Indexes.ascending("status"),
                new IndexOptions().name("emergencias_por_status"));
        banco.getCollection(ProcedimentoCirurgicoDocument.COLECAO).createIndex(Indexes.ascending("status"),
                new IndexOptions().name("cirurgias_por_status"));
    }
}

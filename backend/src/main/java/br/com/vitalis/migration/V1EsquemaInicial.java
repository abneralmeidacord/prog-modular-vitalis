package br.com.vitalis.migration;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;

import br.com.vitalis.document.AtendimentoEmergencialDocument;
import br.com.vitalis.document.ConsultaDocument;
import br.com.vitalis.document.InternacaoDocument;
import br.com.vitalis.document.PacienteDocument;
import br.com.vitalis.document.ProcedimentoCirurgicoDocument;
import br.com.vitalis.document.ProfissionalDocument;
import br.com.vitalis.document.QuartoDocument;
import br.com.vitalis.repository.SequenciaRepository;

/**
 * Cria as coleções com a validação de esquema de {@code resources/db/esquema/v1} e os índices que
 * garantem as regras de unicidade, de lotação do paciente e de agenda também no banco.
 */
@Component
public class V1EsquemaInicial implements Migracao {
    private static final String PASTA_ESQUEMAS = "db/esquema/v1/";

    private static final List<String> COLECOES_VALIDADAS = List.of(
            PacienteDocument.COLECAO,
            ProfissionalDocument.COLECAO,
            QuartoDocument.COLECAO,
            InternacaoDocument.COLECAO,
            ConsultaDocument.COLECAO,
            AtendimentoEmergencialDocument.COLECAO,
            ProcedimentoCirurgicoDocument.COLECAO);

    @Override
    public int versao() {
        return 1;
    }

    @Override
    public String descricao() {
        return "Cria as coleções com validação de esquema e os índices iniciais";
    }

    @Override
    public void aplicar(MongoDatabase banco) {
        Set<String> existentes = EsquemaColecao.colecoesExistentes(banco);
        for (String colecao : COLECOES_VALIDADAS) {
            EsquemaColecao.aplicar(banco, existentes, PASTA_ESQUEMAS, colecao);
        }
        if (!existentes.contains(SequenciaRepository.COLECAO)) {
            banco.createCollection(SequenciaRepository.COLECAO);
        }

        banco.getCollection(PacienteDocument.COLECAO).createIndex(Indexes.ascending("cpf"),
                new IndexOptions().name("cpf_unico").unique(true));
        banco.getCollection(ProfissionalDocument.COLECAO).createIndex(Indexes.ascending("registroNormalizado"),
                new IndexOptions().name("registro_unico").unique(true));
        banco.getCollection(QuartoDocument.COLECAO).createIndex(Indexes.ascending("numeroNormalizado"),
                new IndexOptions().name("numero_unico").unique(true));

        banco.getCollection(InternacaoDocument.COLECAO).createIndex(Indexes.ascending("pacienteId"),
                new IndexOptions().name("uma_internacao_ativa_por_paciente").unique(true)
                        .partialFilterExpression(Filters.eq("ativa", true)));
        banco.getCollection(InternacaoDocument.COLECAO).createIndex(Indexes.ascending("pacienteId", "_id"),
                new IndexOptions().name("internacoes_por_paciente"));
        banco.getCollection(InternacaoDocument.COLECAO).createIndex(Indexes.ascending("quartoId"),
                new IndexOptions().name("internacoes_por_quarto"));

        banco.getCollection(ConsultaDocument.COLECAO).createIndex(
                Indexes.ascending("profissionalId", "dataHoraInicio"),
                new IndexOptions().name("um_horario_por_profissional").unique(true)
                        .partialFilterExpression(Filters.eq("ocupaAgenda", true)));
        banco.getCollection(ConsultaDocument.COLECAO).createIndex(Indexes.ascending("pacienteId", "_id"),
                new IndexOptions().name("consultas_por_paciente"));

        banco.getCollection(AtendimentoEmergencialDocument.COLECAO).createIndex(Indexes.ascending("pacienteId", "_id"),
                new IndexOptions().name("emergencias_por_paciente"));
        banco.getCollection(ProcedimentoCirurgicoDocument.COLECAO).createIndex(Indexes.ascending("pacienteId", "_id"),
                new IndexOptions().name("cirurgias_por_paciente"));
    }
}

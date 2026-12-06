package br.com.vitalis.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.vitalis.document.AtendimentoEmergencialDocument;
import br.com.vitalis.document.ConsultaDocument;
import br.com.vitalis.document.InternacaoDocument;
import br.com.vitalis.document.ProcedimentoCirurgicoDocument;
import br.com.vitalis.entity.Consulta;
import br.com.vitalis.entity.Quarto;
import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.mapper.MapeadorDominio;
import br.com.vitalis.model.IndicadoresGerenciais;
import br.com.vitalis.model.StatusAtendimento;
import br.com.vitalis.repository.AtendimentoEmergencialRepository;
import br.com.vitalis.repository.ConsultaRepository;
import br.com.vitalis.repository.InternacaoRepository;
import br.com.vitalis.repository.ProcedimentoCirurgicoRepository;

@Service
@Transactional(readOnly = true)
public class IndicadoresService {
    private final ConsultaRepository consultas;
    private final AtendimentoEmergencialRepository emergencias;
    private final ProcedimentoCirurgicoRepository cirurgias;
    private final InternacaoRepository internacoes;
    private final QuartoService quartoService;
    private final ProfissionalService profissionalService;
    private final MapeadorDominio mapeador;

    public IndicadoresService(ConsultaRepository consultas, AtendimentoEmergencialRepository emergencias,
                              ProcedimentoCirurgicoRepository cirurgias, InternacaoRepository internacoes,
                              QuartoService quartoService, ProfissionalService profissionalService,
                              MapeadorDominio mapeador) {
        this.consultas = consultas;
        this.emergencias = emergencias;
        this.cirurgias = cirurgias;
        this.internacoes = internacoes;
        this.quartoService = quartoService;
        this.profissionalService = profissionalService;
        this.mapeador = mapeador;
    }

    public IndicadoresGerenciais calcular(LocalDate inicio, LocalDate fim) {
        if (inicio == null || fim == null || fim.isBefore(inicio)) {
            throw new DadosInvalidosException("Informe um período válido, com início anterior ou igual ao fim.");
        }

        List<ConsultaDocument> documentosConsulta = consultas.findAllByOrderByIdAsc();
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        LocalDateTime inicioPeriodo = inicio.atStartOfDay();
        LocalDateTime fimPeriodo = fim.plusDays(1).atStartOfDay();
        Predicate<Consulta> realizadaNoPeriodo = consulta -> consulta.getStatus() == StatusAtendimento.CONCLUIDO
                && !consulta.getDataHoraInicio().isBefore(inicioPeriodo)
                && consulta.getDataHoraInicio().isBefore(fimPeriodo);

        long realizadas = documentosConsulta.stream()
                .map(leitura::consulta)
                .filter(realizadaNoPeriodo)
                .count();

        List<AtendimentoEmergencialDocument> documentosEmergencia = emergencias.findAllByOrderByIdAsc();
        List<ProcedimentoCirurgicoDocument> documentosCirurgia = cirurgias.findAllByOrderByIdAsc();
        List<InternacaoDocument> documentosInternacao = internacoes.findAllByOrderByIdAsc();

        Map<String, Long> porModalidade = new LinkedHashMap<>();
        porModalidade.put("CONSULTA", (long) documentosConsulta.size());
        porModalidade.put("EMERGENCIA", (long) documentosEmergencia.size());
        porModalidade.put("CIRURGIA", (long) documentosCirurgia.size());
        porModalidade.put("INTERNACAO", (long) documentosInternacao.size());

        List<Quarto> quartos = quartoService.listar();
        long disponiveis = quartos.stream().filter(Quarto::isDisponivel).count();
        long ocupados = quartos.stream().filter(quarto -> quarto.getOcupados() > 0).count();

        Stream<Long> idsProfissionais = Stream.concat(
                documentosConsulta.stream().map(ConsultaDocument::getProfissionalId),
                Stream.concat(
                        documentosEmergencia.stream().map(AtendimentoEmergencialDocument::getProfissionalId),
                        Stream.concat(
                                documentosCirurgia.stream().map(ProcedimentoCirurgicoDocument::getCirurgiaoId),
                                documentosInternacao.stream().map(InternacaoDocument::getProfissionalId))));
        Map<Long, Long> totaisPorProfissional = agrupar(idsProfissionais, Function.identity());
        Map<Long, String> nomesProfissionais = profissionalService.listar(null).stream()
                .collect(Collectors.toMap(profissional -> profissional.getId(), profissional -> profissional.getNome()));
        List<IndicadoresGerenciais.AtendimentosPorProfissional> porProfissional = totaisPorProfissional.entrySet()
                .stream()
                .sorted(Map.Entry.comparingByKey())
                .map(item -> new IndicadoresGerenciais.AtendimentosPorProfissional(item.getKey(),
                        nomesProfissionais.getOrDefault(item.getKey(), "Profissional #" + item.getKey()),
                        item.getValue()))
                .toList();

        return new IndicadoresGerenciais(realizadas, porModalidade, disponiveis, ocupados, porProfissional);
    }

    static <T, K> Map<K, Long> agrupar(Stream<T> valores, Function<T, K> chave) {
        return valores.collect(Collectors.groupingBy(chave, LinkedHashMap::new, Collectors.counting()));
    }
}

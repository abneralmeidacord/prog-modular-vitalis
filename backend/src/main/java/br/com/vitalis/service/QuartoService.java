package br.com.vitalis.service;

import java.util.List;
import java.util.function.Predicate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.vitalis.document.QuartoDocument;
import br.com.vitalis.entity.Quarto;
import br.com.vitalis.mapper.MapeadorDominio;
import br.com.vitalis.model.CadastroQuarto;
import br.com.vitalis.repository.QuartoRepository;
import br.com.vitalis.repository.SequenciaRepository;

@Service
@Transactional
public class QuartoService {

    private final QuartoRepository quartos;
    private final SequenciaRepository sequencias;
    private final MapeadorDominio mapeador;

    public QuartoService(QuartoRepository quartos, SequenciaRepository sequencias, MapeadorDominio mapeador) {
        this.quartos = quartos;
        this.sequencias = sequencias;
        this.mapeador = mapeador;
    }

    public Quarto cadastrar(CadastroQuarto dados) {
        if (dados == null) {
            throw new IllegalArgumentException(
                "Informe os dados do quarto.");
        }

        if (quartos.existsByNumeroNormalizado(QuartoDocument.normalizarNumero(dados.numero()))) {
            throw new IllegalArgumentException(
                "Já existe um quarto com esse número.");
        }

        // Valida os dados antes de reservar um ID para o quarto.
        new Quarto(null, dados.numero(), dados.andar(), dados.tipo(), dados.capacidade());

        Quarto quarto = new Quarto(
            sequencias.proximoId(QuartoDocument.COLECAO),
            dados.numero(),
            dados.andar(),
            dados.tipo(),
            dados.capacidade()
        );

        quartos.save(QuartoDocument.de(quarto));
        return quarto;
    }

    @Transactional(readOnly = true)
    public List<Quarto> listar() {
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        return quartos.findAllByOrderByIdAsc().stream()
            .map(leitura::quarto)
            .toList();
    }

    @Transactional(readOnly = true)
    public Quarto buscar(Long id) {
        return mapeador.leitura().quarto(id);
    }

    @Transactional(readOnly = true)
    public List<Quarto> listarDisponiveis() {
        Predicate<Quarto> temVaga = Quarto::isDisponivel;

        return listar().stream()
            .filter(temVaga)
            .toList();
    }

    public void ocupar(Long id) {
        Quarto quarto = buscar(id);
        quarto.ocupar();
        quartos.save(QuartoDocument.de(quarto));
    }

    public void liberar(Long id) {
        Quarto quarto = buscar(id);
        quarto.liberar();
        quartos.save(QuartoDocument.de(quarto));
    }
}

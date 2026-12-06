package br.com.vitalis.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.vitalis.document.ReservaSalaDocument;
import br.com.vitalis.document.SalaDocument;
import br.com.vitalis.entity.ReservaSala;
import br.com.vitalis.entity.Sala;
import br.com.vitalis.exceptions.ConflitoException;
import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.mapper.MapeadorDominio;
import br.com.vitalis.model.CadastroSala;
import br.com.vitalis.model.Validacao;
import br.com.vitalis.repository.ReservaSalaRepository;
import br.com.vitalis.repository.SalaRepository;
import br.com.vitalis.repository.SequenciaRepository;

@Service
@Transactional
public class SalaService {
    private final SalaRepository salas;
    private final ReservaSalaRepository reservas;
    private final SequenciaRepository sequencias;
    private final MapeadorDominio mapeador;

    public SalaService(SalaRepository salas, ReservaSalaRepository reservas, SequenciaRepository sequencias,
                       MapeadorDominio mapeador) {
        this.salas = salas;
        this.reservas = reservas;
        this.sequencias = sequencias;
        this.mapeador = mapeador;
    }

    public Sala cadastrar(CadastroSala cadastro) {
        Validacao.obrigatorio(cadastro, "Dados da sala");
        Sala validada = new Sala(null, cadastro.numero(), cadastro.andar());
        if (salas.existsByNumeroNormalizado(SalaDocument.normalizarNumero(validada.getNumero()))) {
            throw new ConflitoException("Já existe uma sala com o número " + validada.getNumero() + ".");
        }
        Sala sala = new Sala(sequencias.proximoId(SalaDocument.COLECAO), cadastro.numero(), cadastro.andar());
        salas.save(SalaDocument.de(sala));
        return sala;
    }

    @Transactional(readOnly = true)
    public List<Sala> listar() {
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        return salas.findAllByOrderByIdAsc().stream().map(leitura::sala).toList();
    }

    @Transactional(readOnly = true)
    public Sala buscar(long id) {
        return mapeador.leitura().sala(id);
    }

    /** Salas sem reserva ativa que se sobreponha ao intervalo informado. */
    @Transactional(readOnly = true)
    public List<Sala> listarDisponiveis(LocalDateTime inicio, LocalDateTime fim) {
        validarIntervalo(inicio, fim);
        Set<Long> ocupadas = reservas
                .findByStatusAndInicioLessThanAndFimGreaterThan(ReservaSala.Status.ATIVA, fim, inicio).stream()
                .map(ReservaSalaDocument::getSalaId)
                .collect(Collectors.toSet());
        return listar().stream().filter(sala -> !ocupadas.contains(sala.getId())).toList();
    }

    @Transactional(readOnly = true)
    public List<ReservaSala> listarReservas(long id, Boolean ativas) {
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        leitura.sala(id);
        return reservas.findBySalaIdOrderByInicioAsc(id).stream()
                .map(leitura::reserva)
                .filter(reserva -> ativas == null || reserva.estaAtiva() == ativas)
                .toList();
    }

    private static void validarIntervalo(LocalDateTime inicio, LocalDateTime fim) {
        Validacao.obrigatorio(inicio, "Início");
        Validacao.obrigatorio(fim, "Fim");
        if (!fim.isAfter(inicio)) {
            throw new DadosInvalidosException("O fim do intervalo precisa ser depois do início.");
        }
    }
}

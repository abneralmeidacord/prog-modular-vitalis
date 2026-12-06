package br.com.vitalis.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.vitalis.document.ProfissionalDocument;
import br.com.vitalis.entity.Cirurgiao;
import br.com.vitalis.entity.ClinicoGeral;
import br.com.vitalis.entity.Especialista;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.exceptions.RegistroDuplicadoException;
import br.com.vitalis.mapper.MapeadorDominio;
import br.com.vitalis.model.CadastroProfissional;
import br.com.vitalis.model.Validacao;
import br.com.vitalis.repository.ProfissionalRepository;
import br.com.vitalis.repository.SequenciaRepository;

@Service
@Transactional
public class ProfissionalService {
    private final ProfissionalRepository profissionais;
    private final SequenciaRepository sequencias;
    private final MapeadorDominio mapeador;

    public ProfissionalService(ProfissionalRepository profissionais, SequenciaRepository sequencias,
                               MapeadorDominio mapeador) {
        this.profissionais = profissionais;
        this.sequencias = sequencias;
        this.mapeador = mapeador;
    }

    public Profissional cadastrar(CadastroProfissional cadastro) {
        if (cadastro.categoria() == null) {
            throw new DadosInvalidosException("Categoria é obrigatória.");
        }
        Profissional validado = criar(0, cadastro);
        if (profissionais.existsByRegistroNormalizado(
                ProfissionalDocument.normalizarRegistro(validado.getRegistro()))) {
            throw new RegistroDuplicadoException(validado.getRegistro());
        }
        Profissional profissional = criar(sequencias.proximoId(ProfissionalDocument.COLECAO), cadastro);
        profissionais.save(ProfissionalDocument.de(profissional));
        return profissional;
    }

    @Transactional(readOnly = true)
    public List<Profissional> listar(String area) {
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        List<Profissional> todos = profissionais.findAllByOrderByIdAsc().stream()
                .map(leitura::profissional)
                .toList();
        if (area == null) {
            return todos;
        }
        String areaBuscada = Validacao.textoObrigatorio(area, "Área");
        return todos.stream()
                .filter(Profissional::isDisponivel)
                .filter(profissional -> profissional.getArea().equalsIgnoreCase(areaBuscada))
                .toList();
    }

    @Transactional(readOnly = true)
    public Profissional buscar(long id) {
        return mapeador.leitura().profissional(id);
    }

    private static Profissional criar(long id, CadastroProfissional cadastro) {
        boolean disponivel = !Boolean.FALSE.equals(cadastro.disponivel());
        return switch (cadastro.categoria()) {
            case CLINICO_GERAL -> new ClinicoGeral(id, cadastro.nome(), cadastro.registro(),
                    cadastro.telefone(), cadastro.email(), disponivel);
            case ESPECIALISTA -> new Especialista(id, cadastro.nome(), cadastro.registro(),
                    cadastro.telefone(), cadastro.email(), disponivel, cadastro.especialidade());
            case CIRURGIAO -> new Cirurgiao(id, cadastro.nome(), cadastro.registro(),
                    cadastro.telefone(), cadastro.email(), disponivel, cadastro.areaCirurgica());
        };
    }
}

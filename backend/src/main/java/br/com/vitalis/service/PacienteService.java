package br.com.vitalis.service;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.vitalis.document.PacienteDocument;
import br.com.vitalis.entity.Internacao;
import br.com.vitalis.entity.Paciente;
import br.com.vitalis.exceptions.ConflitoException;
import br.com.vitalis.mapper.MapeadorDominio;
import br.com.vitalis.model.CadastroPaciente;
import br.com.vitalis.model.ContatoPaciente;
import br.com.vitalis.model.SituacaoPaciente;
import br.com.vitalis.model.Validacao;
import br.com.vitalis.repository.PacienteRepository;
import br.com.vitalis.repository.SequenciaRepository;

@Service
@Transactional
public class PacienteService {
    private final PacienteRepository pacientes;
    private final SequenciaRepository sequencias;
    private final MapeadorDominio mapeador;

    public PacienteService(PacienteRepository pacientes, SequenciaRepository sequencias, MapeadorDominio mapeador) {
        this.pacientes = pacientes;
        this.sequencias = sequencias;
        this.mapeador = mapeador;
    }

    public Paciente cadastrar(CadastroPaciente cadastro) {
        Paciente validado = criar(0, cadastro);
        if (pacientes.existsByCpf(validado.getCpf())) {
            throw new ConflitoException("Já existe um paciente com o CPF " + validado.getCpf() + ".");
        }
        Paciente paciente = criar(sequencias.proximoId(PacienteDocument.COLECAO), cadastro);
        pacientes.save(PacienteDocument.de(paciente));
        return paciente;
    }

    @Transactional(readOnly = true)
    public List<Paciente> listar(String busca) {
        MapeadorDominio.Leitura leitura = mapeador.leitura();
        List<Paciente> todos = pacientes.findAllByOrderByIdAsc().stream().map(leitura::paciente).toList();
        if (busca == null) {
            return todos;
        }
        String termo = Validacao.textoObrigatorio(busca, "Busca").toLowerCase(Locale.ROOT);
        boolean buscaPorCpf = termo.matches("[\\d.\\-\\s]+");
        String digitos = termo.replaceAll("\\D", "");
        return todos.stream()
                .filter(paciente -> buscaPorCpf
                        ? paciente.getCpf().replaceAll("\\D", "").contains(digitos)
                        : paciente.getNome().toLowerCase(Locale.ROOT).contains(termo))
                .toList();
    }

    @Transactional(readOnly = true)
    public Paciente buscar(long id) {
        return mapeador.leitura().paciente(id);
    }

    public Paciente atualizarContato(long id, ContatoPaciente contato) {
        Paciente paciente = buscar(id);
        paciente.atualizarContato(contato.telefone(), contato.email());
        paciente.atualizarEndereco(contato.endereco());
        pacientes.save(PacienteDocument.de(paciente));
        return paciente;
    }

    public Paciente definirSituacao(long id, SituacaoPaciente situacao) {
        Paciente paciente = buscar(id);
        paciente.definirAtivo(Validacao.obrigatorio(situacao.ativo(), "Ativo"));
        pacientes.save(PacienteDocument.de(paciente));
        return paciente;
    }

    @Transactional(readOnly = true)
    public List<Internacao> listarInternacoes(long id) {
        return buscar(id).getHistoricoMedico().getInternacoesRealizadas();
    }

    private static Paciente criar(long id, CadastroPaciente cadastro) {
        return new Paciente(id, cadastro.nome(), cadastro.cpf(), cadastro.dataNascimento(), cadastro.telefone(),
                cadastro.email(), cadastro.endereco(), cadastro.observacoes());
    }
}

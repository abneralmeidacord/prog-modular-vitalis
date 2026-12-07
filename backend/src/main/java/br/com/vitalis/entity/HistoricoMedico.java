package br.com.vitalis.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import br.com.vitalis.exceptions.DadosInvalidosException;
import br.com.vitalis.model.StatusAtendimento;
import br.com.vitalis.model.Validacao;

public class HistoricoMedico {
    private final Paciente paciente;
    private final List<Atendimento> atendimentos = new CopyOnWriteArrayList<>();
    private final List<Consulta> consultas = new CopyOnWriteArrayList<>();

    HistoricoMedico(Paciente paciente) {
        this.paciente = paciente;
    }

    public long getId() {
        return paciente.getId();
    }

    public Paciente getPaciente() {
        return paciente;
    }

    public void adicionarAtendimento(Atendimento atendimento) {
        Validacao.obrigatorio(atendimento, "Atendimento");
        if (atendimento.getPaciente() != paciente) {
            throw new DadosInvalidosException("O atendimento pertence a outro paciente.");
        }
        if (!atendimentos.contains(atendimento)) {
            atendimentos.add(atendimento);
        }
    }

    public List<Atendimento> getAtendimentos() {
        return List.copyOf(atendimentos);
    }

    public void adicionarConsulta(Consulta consulta) {
        Validacao.obrigatorio(consulta, "Consulta");
        if (consulta.getPacienteId() != paciente.getId()) {
            throw new DadosInvalidosException("A consulta pertence a outro paciente.");
        }
        if (consultas.stream().noneMatch(registrada -> registrada == consulta)) {
            consultas.add(consulta);
        }
    }

    public List<Consulta> getConsultas() {
        return List.copyOf(consultas);
    }

    public List<Consulta> getConsultasRealizadas() {
        return consultas.stream()
                .filter(consulta -> consulta.getStatus() == StatusAtendimento.CONCLUIDO)
                .toList();
    }

    public List<Internacao> getInternacoesRealizadas() {
        return atendimentos.stream()
                .filter(Internacao.class::isInstance)
                .map(Internacao.class::cast)
                .toList();
    }

    public Optional<Internacao> getInternacaoAtiva() {
        return getInternacoesRealizadas().stream().filter(Internacao::estaAtiva).findFirst();
    }

    public List<String> getInformacoesRelevantes() {
        List<String> informacoes = new ArrayList<>(atendimentos.stream()
                .flatMap(atendimento -> atendimento.getObservacoes().stream())
                .toList());
        getConsultasRealizadas().stream()
                .map(Consulta::getObservacoes)
                .filter(observacao -> observacao != null && !observacao.isBlank())
                .forEach(informacoes::add);
        return List.copyOf(informacoes);
    }
}

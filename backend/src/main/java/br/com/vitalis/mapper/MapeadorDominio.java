package br.com.vitalis.mapper;

import java.util.HashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

import br.com.vitalis.document.AtendimentoEmergencialDocument;
import br.com.vitalis.document.ConsultaDocument;
import br.com.vitalis.document.InternacaoDocument;
import br.com.vitalis.document.PacienteDocument;
import br.com.vitalis.document.ProcedimentoCirurgicoDocument;
import br.com.vitalis.document.ProfissionalDocument;
import br.com.vitalis.document.QuartoDocument;
import br.com.vitalis.document.ReservaSalaDocument;
import br.com.vitalis.document.SalaDocument;
import br.com.vitalis.entity.AtendimentoEmergencial;
import br.com.vitalis.entity.Cirurgiao;
import br.com.vitalis.entity.ClinicoGeral;
import br.com.vitalis.entity.Consulta;
import br.com.vitalis.entity.ConsultaEspecializada;
import br.com.vitalis.entity.ConsultaRotina;
import br.com.vitalis.entity.Especialista;
import br.com.vitalis.entity.Internacao;
import br.com.vitalis.entity.Paciente;
import br.com.vitalis.entity.ProcedimentoCirurgico;
import br.com.vitalis.entity.Profissional;
import br.com.vitalis.entity.Quarto;
import br.com.vitalis.entity.ReservaSala;
import br.com.vitalis.entity.Sala;
import br.com.vitalis.exceptions.ProfissionalNaoEncontradoException;
import br.com.vitalis.exceptions.QuartoNaoEncontradoException;
import br.com.vitalis.exceptions.RecursoNaoEncontradoException;
import br.com.vitalis.repository.AtendimentoEmergencialRepository;
import br.com.vitalis.repository.ConsultaRepository;
import br.com.vitalis.repository.InternacaoRepository;
import br.com.vitalis.repository.PacienteRepository;
import br.com.vitalis.repository.ProcedimentoCirurgicoRepository;
import br.com.vitalis.repository.ProfissionalRepository;
import br.com.vitalis.repository.QuartoRepository;
import br.com.vitalis.repository.ReservaSalaRepository;
import br.com.vitalis.repository.SalaRepository;

/**
 * Remonta as entidades do domínio a partir dos documentos gravados, mantendo os vínculos entre elas:
 * o paciente volta com o histórico médico completo, e cada internação aponta para o mesmo paciente,
 * profissional e quarto carregados na leitura.
 */
@Component
public class MapeadorDominio {
    private final PacienteRepository pacientes;
    private final ProfissionalRepository profissionais;
    private final ConsultaRepository consultas;
    private final QuartoRepository quartos;
    private final InternacaoRepository internacoes;
    private final AtendimentoEmergencialRepository emergencias;
    private final ProcedimentoCirurgicoRepository cirurgias;
    private final SalaRepository salas;
    private final ReservaSalaRepository reservas;

    public MapeadorDominio(PacienteRepository pacientes, ProfissionalRepository profissionais,
                           ConsultaRepository consultas, QuartoRepository quartos, InternacaoRepository internacoes,
                           AtendimentoEmergencialRepository emergencias, ProcedimentoCirurgicoRepository cirurgias,
                           SalaRepository salas, ReservaSalaRepository reservas) {
        this.pacientes = pacientes;
        this.profissionais = profissionais;
        this.consultas = consultas;
        this.quartos = quartos;
        this.internacoes = internacoes;
        this.emergencias = emergencias;
        this.cirurgias = cirurgias;
        this.salas = salas;
        this.reservas = reservas;
    }

    /** Abre uma leitura: dentro dela, cada registro é carregado uma única vez e reaproveitado. */
    public Leitura leitura() {
        return new Leitura();
    }

    public final class Leitura {
        private final Map<Long, Paciente> pacientesCarregados = new HashMap<>();
        private final Map<Long, Profissional> profissionaisCarregados = new HashMap<>();
        private final Map<Long, Quarto> quartosCarregados = new HashMap<>();
        private final Map<Long, Internacao> internacoesCarregadas = new HashMap<>();
        private final Map<Long, AtendimentoEmergencial> emergenciasCarregadas = new HashMap<>();
        private final Map<Long, ProcedimentoCirurgico> cirurgiasCarregadas = new HashMap<>();
        private final Map<Long, Sala> salasCarregadas = new HashMap<>();

        private Leitura() {
        }

        public Paciente paciente(long id) {
            Paciente carregado = pacientesCarregados.get(id);
            if (carregado != null) {
                return carregado;
            }
            PacienteDocument documento = pacientes.findById(id)
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente " + id + " não encontrado."));
            return paciente(documento);
        }

        public Paciente paciente(PacienteDocument documento) {
            Paciente carregado = pacientesCarregados.get(documento.getId());
            if (carregado != null) {
                return carregado;
            }
            Paciente paciente = documento.paraEntidade();
            pacientesCarregados.put(paciente.getId(), paciente);
            carregarHistorico(paciente);
            return paciente;
        }

        public Profissional profissional(long id) {
            Profissional carregado = profissionaisCarregados.get(id);
            if (carregado != null) {
                return carregado;
            }
            ProfissionalDocument documento = profissionais.findById(id)
                    .orElseThrow(() -> new ProfissionalNaoEncontradoException(id));
            return profissional(documento);
        }

        public Profissional profissional(ProfissionalDocument documento) {
            return profissionaisCarregados.computeIfAbsent(documento.getId(), id -> documento.paraEntidade());
        }

        public Quarto quarto(Long id) {
            if (id == null) {
                throw new QuartoNaoEncontradoException("Quarto não encontrado.");
            }
            Quarto carregado = quartosCarregados.get(id);
            if (carregado != null) {
                return carregado;
            }
            QuartoDocument documento = quartos.findById(id)
                    .orElseThrow(() -> new QuartoNaoEncontradoException("Quarto não encontrado."));
            return quarto(documento);
        }

        public Quarto quarto(QuartoDocument documento) {
            return quartosCarregados.computeIfAbsent(documento.getId(), id -> documento.paraEntidade());
        }

        /** A internação volta dentro do histórico do seu paciente, como no cadastro original. */
        public Internacao internacao(InternacaoDocument documento) {
            paciente(documento.getPacienteId());
            Internacao internacao = internacoesCarregadas.get(documento.getId());
            if (internacao == null) {
                throw new IllegalStateException("Internação " + documento.getId()
                        + " não foi encontrada no histórico do paciente " + documento.getPacienteId() + ".");
            }
            return internacao;
        }

        /** A emergência volta dentro do histórico do seu paciente. */
        public AtendimentoEmergencial emergencia(AtendimentoEmergencialDocument documento) {
            paciente(documento.getPacienteId());
            return doHistorico(emergenciasCarregadas, documento.getId(), "Emergência", documento.getPacienteId());
        }

        /** A cirurgia volta dentro do histórico do seu paciente, com a reserva da sala. */
        public ProcedimentoCirurgico cirurgia(ProcedimentoCirurgicoDocument documento) {
            paciente(documento.getPacienteId());
            return doHistorico(cirurgiasCarregadas, documento.getId(), "Cirurgia", documento.getPacienteId());
        }

        public Sala sala(Long id) {
            if (id == null) {
                throw new RecursoNaoEncontradoException("Sala não encontrada.");
            }
            Sala carregada = salasCarregadas.get(id);
            if (carregada != null) {
                return carregada;
            }
            SalaDocument documento = salas.findById(id)
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Sala " + id + " não encontrada."));
            return sala(documento);
        }

        public Sala sala(SalaDocument documento) {
            return salasCarregadas.computeIfAbsent(documento.getId(), id -> documento.paraEntidade());
        }

        public ReservaSala reserva(ReservaSalaDocument documento) {
            return ReservaSala.restaurar(documento.getId(), sala(documento.getSalaId()), documento.getCirurgiaId(),
                    documento.getCirurgiaoId(), documento.getInicio(), documento.getFim(), documento.getStatus());
        }

        public Consulta consulta(ConsultaDocument documento) {
            Profissional profissional = profissional(documento.getProfissionalId());
            Consulta consulta = switch (documento.getTipo()) {
                case ROTINA -> new ConsultaRotina(documento.getPacienteId(), (ClinicoGeral) profissional,
                        documento.getData(), documento.getHorario(), documento.getMotivo());
                case ESPECIALIZADA -> new ConsultaEspecializada(documento.getPacienteId(),
                        (Especialista) profissional, documento.getData(), documento.getHorario(),
                        documento.getMotivo(), documento.getEspecialidade());
            };
            return Consulta.restaurar(consulta, documento.getStatus(), documento.getObservacoes());
        }

        private <T> T doHistorico(Map<Long, T> carregados, long id, String tipo, long pacienteId) {
            T atendimento = carregados.get(id);
            if (atendimento == null) {
                throw new IllegalStateException(tipo + " " + id + " não foi encontrada no histórico do paciente "
                        + pacienteId + ".");
            }
            return atendimento;
        }

        private void carregarHistorico(Paciente paciente) {
            for (ConsultaDocument documento : consultas.findByPacienteIdOrderByIdAsc(paciente.getId())) {
                paciente.getHistoricoMedico().adicionarConsulta(consulta(documento));
            }
            for (InternacaoDocument documento : internacoes.findByPacienteIdOrderByIdAsc(paciente.getId())) {
                Internacao internacao = Internacao.restaurar(documento.getId(), paciente,
                        profissional(documento.getProfissionalId()), quarto(documento.getQuartoId()),
                        documento.getDataEntrada(), documento.getDataPrevistaAlta(),
                        documento.getDataEfetivaAlta(), documento.getObservacoes());
                internacoesCarregadas.put(internacao.getId(), internacao);
            }
            for (AtendimentoEmergencialDocument documento : emergencias.findByPacienteIdOrderByIdAsc(paciente.getId())) {
                AtendimentoEmergencial emergencia = AtendimentoEmergencial.restaurar(documento.getId(), paciente,
                        profissional(documento.getProfissionalId()), documento.getPrioridade(),
                        documento.getStatus(), documento.getDataHoraInicio(), documento.getObservacoes());
                paciente.getHistoricoMedico().adicionarAtendimento(emergencia);
                emergenciasCarregadas.put(emergencia.getId(), emergencia);
            }
            for (ProcedimentoCirurgicoDocument documento : cirurgias.findByPacienteIdOrderByIdAsc(paciente.getId())) {
                ProcedimentoCirurgico procedimento = ProcedimentoCirurgico.restaurar(documento.getId(), paciente,
                        (Cirurgiao) profissional(documento.getCirurgiaoId()), documento.getDescricao(),
                        documento.getTipo(), documento.getDataHoraPrevista(), documento.getDataHoraEfetiva(),
                        documento.getStatus(), documento.getObservacoesPreOperatorias(),
                        documento.getObservacoesPosOperatorias(), documento.getObservacoes());
                reservas.findByCirurgiaId(procedimento.getId())
                        .ifPresent(reserva -> procedimento.vincularReservaSala(reserva(reserva)));
                paciente.getHistoricoMedico().adicionarAtendimento(procedimento);
                cirurgiasCarregadas.put(procedimento.getId(), procedimento);
            }
        }
    }
}

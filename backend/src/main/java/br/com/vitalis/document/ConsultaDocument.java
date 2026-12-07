package br.com.vitalis.document;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import br.com.vitalis.entity.Consulta;
import br.com.vitalis.entity.ConsultaEspecializada;
import br.com.vitalis.model.StatusAtendimento;
import br.com.vitalis.model.TipoConsulta;

@Document(collection = ConsultaDocument.COLECAO)
public class ConsultaDocument {
    public static final String COLECAO = "consultas";

    @Id
    private Long id;
    private TipoConsulta tipo;
    private long pacienteId;
    private long profissionalId;
    private LocalDate data;
    private LocalTime horario;
    /** Data e horário juntos, usados para conferir conflitos na agenda do profissional e do paciente. */
    private LocalDateTime dataHoraInicio;
    private String motivo;
    private String especialidade;
    private StatusAtendimento status;
    private String observacoes;
    /** Falso para consultas canceladas ou sem comparecimento, que liberam o horário na agenda. */
    private boolean ocupaAgenda;

    protected ConsultaDocument() {
    }

    public static ConsultaDocument de(long id, Consulta consulta) {
        ConsultaDocument documento = new ConsultaDocument();
        documento.id = id;
        documento.pacienteId = consulta.getPacienteId();
        documento.profissionalId = consulta.getProfissional().getId();
        documento.data = consulta.getData();
        documento.horario = consulta.getHorario();
        documento.dataHoraInicio = consulta.getDataHoraInicio();
        documento.motivo = consulta.getMotivo();
        documento.status = consulta.getStatus();
        documento.observacoes = consulta.getObservacoes();
        documento.ocupaAgenda = ocupaAgenda(consulta.getStatus());
        if (consulta instanceof ConsultaEspecializada especializada) {
            documento.tipo = TipoConsulta.ESPECIALIZADA;
            documento.especialidade = especializada.getEspecialidade();
        } else {
            documento.tipo = TipoConsulta.ROTINA;
        }
        return documento;
    }

    public static boolean ocupaAgenda(StatusAtendimento status) {
        return status != StatusAtendimento.CANCELADO && status != StatusAtendimento.NAO_COMPARECEU;
    }

    public Long getId() {
        return id;
    }

    public TipoConsulta getTipo() {
        return tipo;
    }

    public long getPacienteId() {
        return pacienteId;
    }

    public long getProfissionalId() {
        return profissionalId;
    }

    public LocalDate getData() {
        return data;
    }

    public LocalTime getHorario() {
        return horario;
    }

    public String getMotivo() {
        return motivo;
    }

    public String getEspecialidade() {
        return especialidade;
    }

    public StatusAtendimento getStatus() {
        return status;
    }

    public String getObservacoes() {
        return observacoes;
    }
}

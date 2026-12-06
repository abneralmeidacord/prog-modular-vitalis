package br.com.vitalis.document;

import java.time.LocalDate;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import br.com.vitalis.entity.Paciente;

@Document(collection = PacienteDocument.COLECAO)
public class PacienteDocument {
    public static final String COLECAO = "pacientes";

    @Id
    private Long id;
    private String nome;
    private String cpf;
    private LocalDate dataNascimento;
    private String telefone;
    private String email;
    private String endereco;
    private String observacoes;
    private boolean ativo;

    protected PacienteDocument() {
    }

    public static PacienteDocument de(Paciente paciente) {
        PacienteDocument documento = new PacienteDocument();
        documento.id = paciente.getId();
        documento.nome = paciente.getNome();
        documento.cpf = paciente.getCpf();
        documento.dataNascimento = paciente.getDataNascimento();
        documento.telefone = paciente.getTelefone();
        documento.email = paciente.getEmail();
        documento.endereco = paciente.getEndereco();
        documento.observacoes = paciente.getObservacoes();
        documento.ativo = paciente.isAtivo();
        return documento;
    }

    public Paciente paraEntidade() {
        return Paciente.restaurar(id, nome, cpf, dataNascimento, telefone, email, endereco, observacoes, ativo);
    }

    public Long getId() {
        return id;
    }

    public String getCpf() {
        return cpf;
    }
}

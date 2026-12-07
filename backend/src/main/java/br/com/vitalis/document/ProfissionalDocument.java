package br.com.vitalis.document;

import java.util.Locale;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import br.com.vitalis.entity.Cirurgiao;
import br.com.vitalis.entity.ClinicoGeral;
import br.com.vitalis.entity.Especialista;
import br.com.vitalis.entity.Profissional;

@Document(collection = ProfissionalDocument.COLECAO)
public class ProfissionalDocument {
    public static final String COLECAO = "profissionais";

    @Id
    private Long id;
    private Profissional.Categoria categoria;
    private String nome;
    private String registro;
    private String registroNormalizado;
    private String telefone;
    private String email;
    private boolean disponivel;
    private String especialidade;
    private String areaCirurgica;

    protected ProfissionalDocument() {
    }

    public static ProfissionalDocument de(Profissional profissional) {
        ProfissionalDocument documento = new ProfissionalDocument();
        documento.id = profissional.getId();
        documento.categoria = profissional.getCategoria();
        documento.nome = profissional.getNome();
        documento.registro = profissional.getRegistro();
        documento.registroNormalizado = normalizarRegistro(profissional.getRegistro());
        documento.telefone = profissional.getTelefone();
        documento.email = profissional.getEmail();
        documento.disponivel = profissional.isDisponivel();
        if (profissional instanceof Especialista especialista) {
            documento.especialidade = especialista.getEspecialidade();
        }
        if (profissional instanceof Cirurgiao cirurgiao) {
            documento.areaCirurgica = cirurgiao.getAreaCirurgica();
        }
        return documento;
    }

    /** Usado no índice único: o registro não se repete, ignorando maiúsculas e espaços nas pontas. */
    public static String normalizarRegistro(String registro) {
        return registro == null ? "" : registro.strip().toLowerCase(Locale.ROOT);
    }

    public Profissional paraEntidade() {
        return switch (categoria) {
            case CLINICO_GERAL -> new ClinicoGeral(id, nome, registro, telefone, email, disponivel);
            case ESPECIALISTA -> new Especialista(id, nome, registro, telefone, email, disponivel, especialidade);
            case CIRURGIAO -> new Cirurgiao(id, nome, registro, telefone, email, disponivel, areaCirurgica);
        };
    }

    public Long getId() {
        return id;
    }
}

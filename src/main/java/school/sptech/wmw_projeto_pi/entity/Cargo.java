package school.sptech.wmw_projeto_pi.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "cargo")
public class Cargo {

    public static final String NOME_ADMINISTRADOR = "Administrador";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, unique = true, length = 45)
    private String nome;

    @Column(length = 255)
    private String descricao;

    public Cargo() {
    }

    public Cargo(Integer id, String nome, String descricao) {
        this.id = id;
        this.nome = nome;
        this.descricao = descricao;
    }

    public boolean isAdministrador() {
        return nome != null && NOME_ADMINISTRADOR.equalsIgnoreCase(nome.trim());
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }
}
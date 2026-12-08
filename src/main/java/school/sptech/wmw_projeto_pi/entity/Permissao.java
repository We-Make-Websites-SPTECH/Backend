package school.sptech.wmw_projeto_pi.entity;

import jakarta.persistence.*;

@Entity
@Table(
        name = "permissao",
        uniqueConstraints = @UniqueConstraint(name = "uq_permissao_codigo", columnNames = "codigo")
)
public class Permissao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, length = 60)
    private String codigo;

    @Column(nullable = false, length = 255)
    private String descricao;

    public Permissao() {
    }

    public Permissao(Integer id, String codigo, String descricao) {
        this.id = id;
        this.codigo = codigo;
        this.descricao = descricao;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }
}

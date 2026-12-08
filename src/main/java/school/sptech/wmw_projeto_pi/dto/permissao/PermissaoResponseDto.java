package school.sptech.wmw_projeto_pi.dto.permissao;

public class PermissaoResponseDto {

    private Integer id;
    private String codigo;
    private String descricao;

    public PermissaoResponseDto() {
    }

    public PermissaoResponseDto(Integer id, String codigo, String descricao) {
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

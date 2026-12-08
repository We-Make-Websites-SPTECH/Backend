package school.sptech.wmw_projeto_pi.dto.cargo;

import school.sptech.wmw_projeto_pi.dto.permissao.PermissaoResponseDto;

import java.util.List;

public class CargoResponseDto {

    private Integer id;
    private String nome;
    private String descricao;
    private Boolean fixo;
    private List<PermissaoResponseDto> permissoes;

    public CargoResponseDto() {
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

    public Boolean getFixo() {
        return fixo;
    }

    public void setFixo(Boolean fixo) {
        this.fixo = fixo;
    }

    public List<PermissaoResponseDto> getPermissoes() {
        return permissoes;
    }

    public void setPermissoes(List<PermissaoResponseDto> permissoes) {
        this.permissoes = permissoes;
    }
}

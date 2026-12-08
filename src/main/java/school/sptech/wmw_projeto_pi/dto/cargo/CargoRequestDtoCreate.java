package school.sptech.wmw_projeto_pi.dto.cargo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public class CargoRequestDtoCreate {

    @NotBlank(message = "O nome do cargo é obrigatório.")
    @Size(max = 45, message = "O nome do cargo deve ter no máximo 45 caracteres.")
    private String nome;

    @Size(max = 255, message = "A descrição deve ter no máximo 255 caracteres.")
    private String descricao;

    private List<Integer> permissaoIds;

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

    public List<Integer> getPermissaoIds() {
        return permissaoIds;
    }

    public void setPermissaoIds(List<Integer> permissaoIds) {
        this.permissaoIds = permissaoIds;
    }
}

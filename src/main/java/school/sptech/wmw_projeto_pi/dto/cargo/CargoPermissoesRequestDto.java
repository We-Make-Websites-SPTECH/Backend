package school.sptech.wmw_projeto_pi.dto.cargo;

import jakarta.validation.constraints.NotNull;

import java.util.List;

public class CargoPermissoesRequestDto {

    @NotNull(message = "A lista de permissões é obrigatória.")
    private List<Integer> permissaoIds;

    public List<Integer> getPermissaoIds() {
        return permissaoIds;
    }

    public void setPermissaoIds(List<Integer> permissaoIds) {
        this.permissaoIds = permissaoIds;
    }
}

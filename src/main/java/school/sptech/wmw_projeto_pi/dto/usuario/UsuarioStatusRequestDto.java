package school.sptech.wmw_projeto_pi.dto.usuario;

import jakarta.validation.constraints.NotNull;

public class UsuarioStatusRequestDto {

    @NotNull(message = "Informe se o usuário está ativo.")
    private Boolean ativo;

    public Boolean getAtivo() {
        return ativo;
    }

    public void setAtivo(Boolean ativo) {
        this.ativo = ativo;
    }
}

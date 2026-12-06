package school.sptech.wmw_projeto_pi.dto.alerta;

import jakarta.validation.constraints.NotNull;

public class AlertaStatusRequestDto {

    //serve pro PATCH /alertas/{insumoId}/status para pausar ou reativar o alerta sem apagar a quantidadeMinima configurada.

    @NotNull(message = "O campo ativo é obrigatório.")
    private Boolean ativo;

    private Integer cargoId;

    public AlertaStatusRequestDto() {
    }

    public Boolean getAtivo() {
        return ativo;
    }

    public void setAtivo(Boolean ativo) {
        this.ativo = ativo;
    }

    public Integer getCargoId() {
        return cargoId;
    }

    public void setCargoId(Integer cargoId) {
        this.cargoId = cargoId;
    }
}
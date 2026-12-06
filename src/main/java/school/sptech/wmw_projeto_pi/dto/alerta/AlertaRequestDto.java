package school.sptech.wmw_projeto_pi.dto.alerta;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public class AlertaRequestDto {

    @NotNull(message = "A quantidade mínima é obrigatória.")
    @DecimalMin(value = "0.0", inclusive = true, message = "A quantidade mínima não pode ser negativa.")
    private BigDecimal quantidadeMinima;

    private Integer cargoId;

    public AlertaRequestDto() {
    }

    public BigDecimal getQuantidadeMinima() {
        return quantidadeMinima;
    }

    public void setQuantidadeMinima(BigDecimal quantidadeMinima) {
        this.quantidadeMinima = quantidadeMinima;
    }

    public Integer getCargoId() {
        return cargoId;
    }

    public void setCargoId(Integer cargoId) {
        this.cargoId = cargoId;
    }
}
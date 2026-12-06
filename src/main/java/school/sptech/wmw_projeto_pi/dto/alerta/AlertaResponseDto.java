package school.sptech.wmw_projeto_pi.dto.alerta;

import school.sptech.wmw_projeto_pi.enums.UnidadeMedidaEnum;
import java.math.BigDecimal;

public class AlertaResponseDto {

    private Integer id;
    private Integer cargoId;
    private String cargoNome;
    private Integer insumoId;
    private String insumoNome;
    private UnidadeMedidaEnum unidadeMedida;
    private BigDecimal saldoAtual;
    private BigDecimal quantidadeMinima;
    private Boolean ativo;
    private Boolean abaixoDoLimite;

    public AlertaResponseDto() {
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public Integer getCargoId() {
        return cargoId;
    }

    public void setCargoId(Integer cargoId) {
        this.cargoId = cargoId;
    }

    public String getCargoNome() {
        return cargoNome;
    }

    public void setCargoNome(String cargoNome) {
        this.cargoNome = cargoNome;
    }

    public Integer getInsumoId() {
        return insumoId;
    }

    public void setInsumoId(Integer insumoId) {
        this.insumoId = insumoId;
    }

    public String getInsumoNome() {
        return insumoNome;
    }

    public void setInsumoNome(String insumoNome) {
        this.insumoNome = insumoNome;
    }

    public UnidadeMedidaEnum getUnidadeMedida() {
        return unidadeMedida;
    }

    public void setUnidadeMedida(UnidadeMedidaEnum unidadeMedida) {
        this.unidadeMedida = unidadeMedida;
    }

    public BigDecimal getSaldoAtual() {
        return saldoAtual;
    }

    public void setSaldoAtual(BigDecimal saldoAtual) {
        this.saldoAtual = saldoAtual;
    }

    public BigDecimal getQuantidadeMinima() {
        return quantidadeMinima;
    }

    public void setQuantidadeMinima(BigDecimal quantidadeMinima) {
        this.quantidadeMinima = quantidadeMinima;
    }

    public Boolean getAtivo() {
        return ativo;
    }

    public void setAtivo(Boolean ativo) {
        this.ativo = ativo;
    }

    public Boolean getAbaixoDoLimite() {
        return abaixoDoLimite;
    }

    public void setAbaixoDoLimite(Boolean abaixoDoLimite) {
        this.abaixoDoLimite = abaixoDoLimite;
    }
}
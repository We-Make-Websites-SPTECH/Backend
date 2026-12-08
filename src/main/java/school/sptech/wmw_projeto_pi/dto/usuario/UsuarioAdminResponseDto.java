package school.sptech.wmw_projeto_pi.dto.usuario;

import school.sptech.wmw_projeto_pi.dto.cargo.CargoResumoResponseDto;

import java.time.LocalDateTime;
import java.util.List;

public class UsuarioAdminResponseDto {

    private Integer id;
    private String nome;
    private String email;
    private Boolean ativo;
    private List<CargoResumoResponseDto> cargos;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public UsuarioAdminResponseDto() {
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

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Boolean getAtivo() {
        return ativo;
    }

    public void setAtivo(Boolean ativo) {
        this.ativo = ativo;
    }

    public List<CargoResumoResponseDto> getCargos() {
        return cargos;
    }

    public void setCargos(List<CargoResumoResponseDto> cargos) {
        this.cargos = cargos;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}

package school.sptech.wmw_projeto_pi.dto.usuario;

import school.sptech.wmw_projeto_pi.dto.cargo.CargoResumoResponseDto;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.entity.UsuarioCargo;
import school.sptech.wmw_projeto_pi.mapper.CargoMapper;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class UsuarioResponseDTO {
    private Integer id;
    private String nome;
    private String email;
    private Boolean ativo;
    private List<CargoResumoResponseDto> cargos = List.of();

    public UsuarioResponseDTO(Integer id, String nome, String email, Boolean ativo) {
        this.id = id;
        this.nome = nome;
        this.email = email;
        this.ativo = ativo;
    }

    public UsuarioResponseDTO() {
    }

    public static UsuarioResponseDTO fromEntity(Usuario usuario) {
        return new UsuarioResponseDTO(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getAtivo()
        );
    }

    public static UsuarioResponseDTO fromEntity(Usuario usuario, List<UsuarioCargo> vinculos) {
        UsuarioResponseDTO dto = fromEntity(usuario);

        Map<Integer, CargoResumoResponseDto> cargos = new LinkedHashMap<>();
        if (vinculos != null) {
            for (UsuarioCargo vinculo : vinculos) {
                cargos.putIfAbsent(
                        vinculo.getCargo().getId(),
                        CargoMapper.toResumoResponseDto(vinculo.getCargo())
                );
            }
        }

        dto.setCargos(cargos.values().stream()
                .sorted(Comparator.comparing(CargoResumoResponseDto::getNome, String.CASE_INSENSITIVE_ORDER))
                .toList());

        return dto;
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
}

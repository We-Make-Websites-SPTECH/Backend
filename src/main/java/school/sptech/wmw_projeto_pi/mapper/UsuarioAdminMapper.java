package school.sptech.wmw_projeto_pi.mapper;

import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioAdminResponseDto;
import school.sptech.wmw_projeto_pi.entity.Cargo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.entity.UsuarioCargo;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class UsuarioAdminMapper {

    public static UsuarioAdminResponseDto toResponseDto(Usuario usuario, List<UsuarioCargo> vinculos) {
        if (usuario == null) {
            return null;
        }

        UsuarioAdminResponseDto dto = new UsuarioAdminResponseDto();
        dto.setId(usuario.getId());
        dto.setNome(usuario.getNome());
        dto.setEmail(usuario.getEmail());
        dto.setAtivo(usuario.getAtivo());
        dto.setCreatedAt(usuario.getCreatedAt());
        dto.setUpdatedAt(usuario.getUpdatedAt());

        Map<Integer, Cargo> cargos = new LinkedHashMap<>();
        if (vinculos != null) {
            for (UsuarioCargo vinculo : vinculos) {
                Cargo cargo = vinculo.getCargo();
                cargos.putIfAbsent(cargo.getId(), cargo);
            }
        }

        dto.setCargos(cargos.values().stream()
                .sorted(Comparator.comparing(cargo -> cargo.getNome().toLowerCase()))
                .map(CargoMapper::toResumoResponseDto)
                .toList());

        return dto;
    }
}

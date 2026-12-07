package school.sptech.wmw_projeto_pi.mapper;

import school.sptech.wmw_projeto_pi.dto.permissao.PermissaoResponseDto;
import school.sptech.wmw_projeto_pi.entity.Permissao;

import java.util.List;

public class PermissaoMapper {

    public static PermissaoResponseDto toResponseDto(Permissao permissao) {
        if (permissao == null) {
            return null;
        }

        return new PermissaoResponseDto(
                permissao.getId(),
                permissao.getCodigo(),
                permissao.getDescricao()
        );
    }

    public static List<PermissaoResponseDto> toResponseDto(List<Permissao> permissoes) {
        return permissoes.stream()
                .map(PermissaoMapper::toResponseDto)
                .toList();
    }
}

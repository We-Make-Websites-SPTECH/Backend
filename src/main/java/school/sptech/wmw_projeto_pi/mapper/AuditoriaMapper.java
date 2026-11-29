package school.sptech.wmw_projeto_pi.mapper;

import school.sptech.wmw_projeto_pi.dto.auditoria.AuditoriaResponseDto;
import school.sptech.wmw_projeto_pi.entity.Auditoria;

import java.util.ArrayList;
import java.util.List;

public class AuditoriaMapper {

    public static AuditoriaResponseDto toResponseDto(Auditoria auditoriaEntity) {

        if (auditoriaEntity == null) {
            return null;
        }

        AuditoriaResponseDto auditoriaResponseDto = new AuditoriaResponseDto();

        auditoriaResponseDto.setId(auditoriaEntity.getId());
        auditoriaResponseDto.setDataHora(auditoriaEntity.getDataHora());
        auditoriaResponseDto.setUsuarioId(auditoriaEntity.getUsuarioId());
        auditoriaResponseDto.setUsuarioNome(auditoriaEntity.getUsuarioNome());
        auditoriaResponseDto.setAcao(auditoriaEntity.getAcao());
        auditoriaResponseDto.setCategoria(auditoriaEntity.getCategoria());
        auditoriaResponseDto.setDescricao(auditoriaEntity.getDescricao());
        auditoriaResponseDto.setResultado(auditoriaEntity.getResultado());

        return auditoriaResponseDto;
    }

    public static List<AuditoriaResponseDto> toResponseDto(List<Auditoria> auditoriasEntity) {

        List<AuditoriaResponseDto> auditoriasResponseDto = new ArrayList<>();

        for (Auditoria auditoria : auditoriasEntity) {
            auditoriasResponseDto.add(toResponseDto(auditoria));
        }

        return auditoriasResponseDto;
    }
}

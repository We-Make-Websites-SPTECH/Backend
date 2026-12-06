package school.sptech.wmw_projeto_pi.mapper;

import school.sptech.wmw_projeto_pi.dto.alerta.AlertaResponseDto;
import school.sptech.wmw_projeto_pi.entity.AlertaEstoqueBaixo;
import school.sptech.wmw_projeto_pi.entity.Cargo;
import school.sptech.wmw_projeto_pi.entity.Insumo;

import java.util.List;

public class AlertaEstoqueBaixoMapper {

    public static AlertaResponseDto toResponseDto(AlertaEstoqueBaixo alerta) {
        if (alerta == null) {
            return null;
        }

        Cargo cargo = alerta.getCargo();
        Insumo insumo = alerta.getInsumo();

        AlertaResponseDto dto = new AlertaResponseDto();
        dto.setId(alerta.getId());
        dto.setCargoId(cargo.getId());
        dto.setCargoNome(cargo.getNome());
        dto.setInsumoId(insumo.getId());
        dto.setInsumoNome(insumo.getNome());
        dto.setUnidadeMedida(insumo.getUnidadeMedida());
        dto.setSaldoAtual(insumo.getQuantidadeAtual());
        dto.setQuantidadeMinima(alerta.getQuantidadeMinima());
        dto.setAtivo(alerta.getAtivo());
        dto.setAbaixoDoLimite(isAbaixoDoLimite(alerta));

        return dto;
    }

    public static List<AlertaResponseDto> toResponseDto(List<AlertaEstoqueBaixo> alertas) {
        return alertas.stream()
                .map(AlertaEstoqueBaixoMapper::toResponseDto)
                .toList();
    }

    public static boolean isAbaixoDoLimite(AlertaEstoqueBaixo alerta) {
        Insumo insumo = alerta.getInsumo();
        return Boolean.TRUE.equals(insumo.getAtivo())
                && Boolean.TRUE.equals(alerta.getAtivo())
                && insumo.getQuantidadeAtual().compareTo(alerta.getQuantidadeMinima()) < 0;
    }
}
package school.sptech.wmw_projeto_pi.mapper;

import school.sptech.wmw_projeto_pi.dto.cargo.CargoResumoResponseDto;
import school.sptech.wmw_projeto_pi.dto.cargo.CargoResponseDto;
import school.sptech.wmw_projeto_pi.dto.interno.CargoComPermissoesDto;
import school.sptech.wmw_projeto_pi.entity.Cargo;

import java.util.List;

public class CargoMapper {

    public static CargoResponseDto toResponseDto(CargoComPermissoesDto cargoComPermissoes) {
        if (cargoComPermissoes == null) {
            return null;
        }

        Cargo cargo = cargoComPermissoes.cargo();

        CargoResponseDto dto = new CargoResponseDto();
        dto.setId(cargo.getId());
        dto.setNome(cargo.getNome());
        dto.setDescricao(cargo.getDescricao());
        dto.setFixo(cargo.isAdministrador());
        dto.setPermissoes(PermissaoMapper.toResponseDto(cargoComPermissoes.permissoes()));

        return dto;
    }

    public static List<CargoResponseDto> toResponseDto(List<CargoComPermissoesDto> cargos) {
        return cargos.stream()
                .map(CargoMapper::toResponseDto)
                .toList();
    }

    public static CargoResumoResponseDto toResumoResponseDto(Cargo cargo) {
        if (cargo == null) {
            return null;
        }

        return new CargoResumoResponseDto(cargo.getId(), cargo.getNome());
    }
}

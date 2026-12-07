package school.sptech.wmw_projeto_pi.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import school.sptech.wmw_projeto_pi.dto.cargo.CargoPermissoesRequestDto;
import school.sptech.wmw_projeto_pi.dto.cargo.CargoRequestDtoCreate;
import school.sptech.wmw_projeto_pi.dto.cargo.CargoRequestDtoUpdate;
import school.sptech.wmw_projeto_pi.dto.cargo.CargoResponseDto;
import school.sptech.wmw_projeto_pi.dto.interno.CargoComPermissoesDto;
import school.sptech.wmw_projeto_pi.mapper.CargoMapper;
import school.sptech.wmw_projeto_pi.service.CargoService;

import java.util.List;

@RestController
@RequestMapping("/cargos")
@CrossOrigin(origins = "http://localhost:5173")
public class CargoController {

    private final CargoService cargoService;

    public CargoController(CargoService cargoService) {
        this.cargoService = cargoService;
    }

    @GetMapping
    public ResponseEntity<List<CargoResponseDto>> listar(
            @RequestHeader("Usuario-Id") Integer idUsuario) {
        return ResponseEntity.ok(CargoMapper.toResponseDto(
                cargoService.listarComPermissoes(idUsuario)
        ));
    }

    @GetMapping("/{id}")
    public ResponseEntity<CargoResponseDto> buscarPorId(
            @PathVariable Integer id,
            @RequestHeader("Usuario-Id") Integer idUsuario) {
        return ResponseEntity.ok(CargoMapper.toResponseDto(
                cargoService.buscarComPermissoes(id, idUsuario)
        ));
    }

    @PostMapping
    public ResponseEntity<CargoResponseDto> criar(
            @Valid @RequestBody CargoRequestDtoCreate dto,
            @RequestHeader("Usuario-Id") Integer idUsuario) {
        CargoComPermissoesDto cargo = cargoService.criar(dto, idUsuario);
        return ResponseEntity.status(HttpStatus.CREATED).body(CargoMapper.toResponseDto(cargo));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CargoResponseDto> atualizar(
            @PathVariable Integer id,
            @Valid @RequestBody CargoRequestDtoUpdate dto,
            @RequestHeader("Usuario-Id") Integer idUsuario) {
        CargoComPermissoesDto cargo = cargoService.atualizar(id, dto, idUsuario);
        return ResponseEntity.ok(CargoMapper.toResponseDto(cargo));
    }

    @PutMapping("/{id}/permissoes")
    public ResponseEntity<CargoResponseDto> substituirPermissoes(
            @PathVariable Integer id,
            @Valid @RequestBody CargoPermissoesRequestDto dto,
            @RequestHeader("Usuario-Id") Integer idUsuario) {
        CargoComPermissoesDto cargo = cargoService.substituirPermissoes(id, dto, idUsuario);
        return ResponseEntity.ok(CargoMapper.toResponseDto(cargo));
    }
}

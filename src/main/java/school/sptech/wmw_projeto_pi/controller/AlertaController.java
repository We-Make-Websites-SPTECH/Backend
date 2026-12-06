package school.sptech.wmw_projeto_pi.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import school.sptech.wmw_projeto_pi.dto.alerta.AlertaRequestDto;
import school.sptech.wmw_projeto_pi.dto.alerta.AlertaResponseDto;
import school.sptech.wmw_projeto_pi.dto.alerta.AlertaStatusRequestDto;
import school.sptech.wmw_projeto_pi.entity.AlertaEstoqueBaixo;
import school.sptech.wmw_projeto_pi.mapper.AlertaEstoqueBaixoMapper;
import school.sptech.wmw_projeto_pi.service.AlertaEstoqueBaixoService;

import java.util.List;

@RestController
@RequestMapping("/alertas")
@CrossOrigin(origins = "http://localhost:5173")
public class AlertaController {

    private final AlertaEstoqueBaixoService alertaService;

    public AlertaController(AlertaEstoqueBaixoService alertaService) {
        this.alertaService = alertaService;
    }

    @GetMapping
    public ResponseEntity<List<AlertaResponseDto>> listarAlertas(
            @RequestHeader("Usuario-Id") Integer idUsuario,
            @RequestParam(required = false) Boolean apenasAbaixoDoLimite) {
        List<AlertaEstoqueBaixo> alertas = alertaService.listarAlertas(idUsuario, apenasAbaixoDoLimite);
        return ResponseEntity.ok(AlertaEstoqueBaixoMapper.toResponseDto(alertas));
    }

    @PutMapping("/{insumoId}")
    public ResponseEntity<AlertaResponseDto> configurarLimite(
            @PathVariable Integer insumoId,
            @Valid @RequestBody AlertaRequestDto dto,
            @RequestHeader("Usuario-Id") Integer idUsuario) {
        AlertaEstoqueBaixo alerta = alertaService.configurarLimite(idUsuario, insumoId, dto);
        return ResponseEntity.ok(AlertaEstoqueBaixoMapper.toResponseDto(alerta));
    }

    @PatchMapping("/{insumoId}/status")
    public ResponseEntity<AlertaResponseDto> alterarStatus(
            @PathVariable Integer insumoId,
            @Valid @RequestBody AlertaStatusRequestDto dto,
            @RequestHeader("Usuario-Id") Integer idUsuario) {
        AlertaEstoqueBaixo alerta = alertaService.alterarStatus(
                idUsuario,
                insumoId,
                dto.getCargoId(),
                dto.getAtivo()
        );
        return ResponseEntity.ok(AlertaEstoqueBaixoMapper.toResponseDto(alerta));
    }
}
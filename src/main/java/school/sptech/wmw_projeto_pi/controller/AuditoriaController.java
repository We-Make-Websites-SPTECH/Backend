package school.sptech.wmw_projeto_pi.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import school.sptech.wmw_projeto_pi.dto.auditoria.AuditoriaDetalheResponseDto;
import school.sptech.wmw_projeto_pi.dto.auditoria.AuditoriaResponseDto;
import school.sptech.wmw_projeto_pi.entity.Auditoria;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.mapper.AuditoriaMapper;
import school.sptech.wmw_projeto_pi.service.AuditoriaService;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/auditoria")
@CrossOrigin(origins = "http://localhost:5173")
public class AuditoriaController {

    public AuditoriaController(AuditoriaService auditoriaService) {
        this.auditoriaService = auditoriaService;
    }

    private final AuditoriaService auditoriaService;

    @GetMapping
    public ResponseEntity<List<AuditoriaResponseDto>> get(
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) LocalDate data,
            @RequestParam(required = false) CategoriaAuditoriaEnum categoria,
            @RequestParam(required = false) Integer usuarioId
    ) {
        List<Auditoria> auditorias = auditoriaService.buscarComFiltros(busca, data, categoria, usuarioId);
        List<AuditoriaResponseDto> response = AuditoriaMapper.toResponseDto(auditorias);
        return ResponseEntity.status(200).body(response);
    }

    @GetMapping("/{id}")
    public ResponseEntity<AuditoriaDetalheResponseDto> getById(@PathVariable Long id) {
        Auditoria auditoria = auditoriaService.buscarPorId(id);
        return ResponseEntity.status(200).body(AuditoriaMapper.toDetalheResponseDto(auditoria));
    }
}

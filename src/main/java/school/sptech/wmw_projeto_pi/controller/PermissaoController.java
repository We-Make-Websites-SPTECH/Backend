package school.sptech.wmw_projeto_pi.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import school.sptech.wmw_projeto_pi.dto.permissao.PermissaoResponseDto;
import school.sptech.wmw_projeto_pi.mapper.PermissaoMapper;
import school.sptech.wmw_projeto_pi.service.PermissaoService;

import java.util.List;

@RestController
@RequestMapping("/permissoes")
@CrossOrigin(origins = "http://localhost:5173")
public class PermissaoController {

    private final PermissaoService permissaoService;

    public PermissaoController(PermissaoService permissaoService) {
        this.permissaoService = permissaoService;
    }

    @GetMapping
    public ResponseEntity<List<PermissaoResponseDto>> listar(
            @RequestHeader("Usuario-Id") Integer idUsuario) {
        return ResponseEntity.ok(PermissaoMapper.toResponseDto(
                permissaoService.listarTodas(idUsuario)
        ));
    }
}

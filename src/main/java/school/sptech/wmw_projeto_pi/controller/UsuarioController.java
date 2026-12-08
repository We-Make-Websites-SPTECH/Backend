package school.sptech.wmw_projeto_pi.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import school.sptech.wmw_projeto_pi.dto.permissao.PermissaoResponseDto;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioAdminResponseDto;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioRequestDtoCreate;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioRequestDtoUpdate;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioStatusRequestDto;
import school.sptech.wmw_projeto_pi.mapper.PermissaoMapper;
import school.sptech.wmw_projeto_pi.service.UsuarioService;

import java.util.List;

@RestController
@RequestMapping("/usuarios")
@CrossOrigin(origins = "http://localhost:5173")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @GetMapping
    public ResponseEntity<List<UsuarioAdminResponseDto>> listar(
            @RequestHeader("Usuario-Id") Integer idUsuario,
            @RequestParam(defaultValue = "") String busca,
            @RequestParam(required = false) Boolean ativo,
            @RequestParam(required = false) Integer cargoId) {
        return ResponseEntity.ok(usuarioService.listar(idUsuario, busca, ativo, cargoId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UsuarioAdminResponseDto> buscarPorId(
            @PathVariable Integer id,
            @RequestHeader("Usuario-Id") Integer idUsuario) {
        return ResponseEntity.ok(usuarioService.buscarPorId(id, idUsuario));
    }

    @PostMapping
    public ResponseEntity<UsuarioAdminResponseDto> criar(
            @Valid @RequestBody UsuarioRequestDtoCreate dto,
            @RequestHeader("Usuario-Id") Integer idUsuario) {
        return ResponseEntity.status(HttpStatus.CREATED).body(usuarioService.criar(dto, idUsuario));
    }

    @PutMapping("/{id}")
    public ResponseEntity<UsuarioAdminResponseDto> atualizar(
            @PathVariable Integer id,
            @Valid @RequestBody UsuarioRequestDtoUpdate dto,
            @RequestHeader("Usuario-Id") Integer idUsuario) {
        return ResponseEntity.ok(usuarioService.atualizar(id, dto, idUsuario));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<UsuarioAdminResponseDto> alterarStatus(
            @PathVariable Integer id,
            @Valid @RequestBody UsuarioStatusRequestDto dto,
            @RequestHeader("Usuario-Id") Integer idUsuario) {
        return ResponseEntity.ok(usuarioService.alterarStatus(id, dto.getAtivo(), idUsuario));
    }

    @GetMapping("/{id}/permissoes")
    public ResponseEntity<List<PermissaoResponseDto>> listarPermissoes(
            @PathVariable Integer id,
            @RequestHeader("Usuario-Id") Integer idUsuario) {
        return ResponseEntity.ok(PermissaoMapper.toResponseDto(
                usuarioService.listarPermissoes(id, idUsuario)
        ));
    }
}

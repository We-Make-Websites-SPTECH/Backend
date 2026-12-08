package school.sptech.wmw_projeto_pi.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioCadastroDTO;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioLoginDTO;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioResponseDTO;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.entity.UsuarioCargo;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.exception.CredenciaisInvalidasException;
import school.sptech.wmw_projeto_pi.repository.UsuarioCargoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

@Service
public class AuthService {
    private final UsuarioRepository usuarioRepository;
    private final UsuarioCargoRepository usuarioCargoRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditoriaService auditoriaService;

    public AuthService(UsuarioRepository usuarioRepository, UsuarioCargoRepository usuarioCargoRepository,
                       PasswordEncoder passwordEncoder, AuditoriaService auditoriaService) {
        this.usuarioRepository = usuarioRepository;
        this.usuarioCargoRepository = usuarioCargoRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditoriaService = auditoriaService;
    }

    @Transactional
    public UsuarioResponseDTO cadastrar(UsuarioCadastroDTO dto) {
        String email = dto.getEmail()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (usuarioRepository.existsByEmail(email)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Este e-mail já está cadastrado."
            );
        }


        Usuario usuario = new Usuario();
        usuario.setNome(dto.getNome().trim());
        usuario.setEmail(email);
        usuario.setSenha(passwordEncoder.encode(dto.getSenha()));
        usuario.setAtivo(true);

        Usuario usuarioSalvo = usuarioRepository.save(usuario);

        usuarioSalvo.setCreatedBy(usuarioSalvo);
        usuarioSalvo.setUpdatedBy(usuarioSalvo);
        usuarioSalvo = usuarioRepository.save(usuarioSalvo);

        Map<String, Object> dadosNovos = new LinkedHashMap<>();
        dadosNovos.put("nome", usuarioSalvo.getNome());
        dadosNovos.put("email", usuarioSalvo.getEmail());
        dadosNovos.put("ativo", usuarioSalvo.getAtivo());

        auditoriaService.registrar(
                usuarioSalvo,
                CategoriaAuditoriaEnum.USUARIO_PERMISSAO,
                AcaoAuditoriaEnum.CRIAR,
                "usuario",
                usuarioSalvo.getId(),
                "Cadastro do usuário " + usuarioSalvo.getNome()
                        + " (" + usuarioSalvo.getEmail() + ")",
                null,
                dadosNovos,
                null
        );

        return UsuarioResponseDTO.fromEntity(usuarioSalvo, List.of());
    }

    public UsuarioResponseDTO login(UsuarioLoginDTO dto) {
        String email = dto.getEmail().trim().toLowerCase(Locale.ROOT);
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(CredenciaisInvalidasException::new);

        if (!Boolean.TRUE.equals(usuario.getAtivo())
                || usuario.getSenha() == null
                || !senhaCorresponde(dto.getSenha(), usuario.getSenha())) {
            throw new CredenciaisInvalidasException();
        }

        List<UsuarioCargo> vinculos = usuarioCargoRepository.findByUsuarioId(usuario.getId());
        return UsuarioResponseDTO.fromEntity(usuario, vinculos);
    }

    private boolean senhaCorresponde(String senha, String hash) {
        try {
            return passwordEncoder.matches(senha, hash);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}

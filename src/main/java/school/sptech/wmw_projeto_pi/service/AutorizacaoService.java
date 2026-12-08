package school.sptech.wmw_projeto_pi.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.entity.Cargo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.entity.UsuarioCargo;
import school.sptech.wmw_projeto_pi.exception.UsuarioInexistenteOuInativoException;
import school.sptech.wmw_projeto_pi.repository.UsuarioCargoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

import java.util.List;

@Service
public class AutorizacaoService {

    private final UsuarioRepository usuarioRepository;
    private final UsuarioCargoRepository usuarioCargoRepository;

    public AutorizacaoService(UsuarioRepository usuarioRepository,
                              UsuarioCargoRepository usuarioCargoRepository) {
        this.usuarioRepository = usuarioRepository;
        this.usuarioCargoRepository = usuarioCargoRepository;
    }

    public Usuario exigirUsuarioAtivo(Integer usuarioId) {
        if (usuarioId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Header Usuario-Id é obrigatório.");
        }

        return usuarioRepository.findById(usuarioId)
                .filter(usuario -> Boolean.TRUE.equals(usuario.getAtivo()))
                .orElseThrow(UsuarioInexistenteOuInativoException::new);
    }

    public Usuario exigirAdministrador(Integer usuarioId) {
        Usuario usuario = exigirUsuarioAtivo(usuarioId);

        if (!usuarioTemCargoAdministrador(usuario.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Apenas o Administrador pode acessar este recurso."
            );
        }

        return usuario;
    }

    public boolean usuarioTemCargoAdministrador(Integer usuarioId) {
        return buscarCargosDoUsuario(usuarioId).stream()
                .anyMatch(Cargo::isAdministrador);
    }

    public List<Cargo> buscarCargosDoUsuario(Integer usuarioId) {
        return usuarioCargoRepository.findByUsuarioId(usuarioId).stream()
                .map(UsuarioCargo::getCargo)
                .toList();
    }
}

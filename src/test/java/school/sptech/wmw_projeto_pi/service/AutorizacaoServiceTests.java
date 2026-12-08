package school.sptech.wmw_projeto_pi.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.entity.Cargo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.entity.UsuarioCargo;
import school.sptech.wmw_projeto_pi.exception.UsuarioInexistenteOuInativoException;
import school.sptech.wmw_projeto_pi.repository.UsuarioCargoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AutorizacaoServiceTests {

    @Test
    void permiteUsuarioComCargoAdministrador() {
        UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
        UsuarioCargoRepository usuarioCargoRepository = mock(UsuarioCargoRepository.class);
        AutorizacaoService service = new AutorizacaoService(usuarioRepository, usuarioCargoRepository);

        Usuario usuario = usuario(1, true);
        Cargo cargo = new Cargo(1, Cargo.NOME_ADMINISTRADOR, "Administração");
        UsuarioCargo vinculo = new UsuarioCargo();
        vinculo.setUsuario(usuario);
        vinculo.setCargo(cargo);

        when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
        when(usuarioCargoRepository.findByUsuarioId(1)).thenReturn(List.of(vinculo));

        assertEquals(usuario, service.exigirAdministrador(1));
    }

    @Test
    void bloqueiaUsuarioSemCargoAdministrador() {
        UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
        UsuarioCargoRepository usuarioCargoRepository = mock(UsuarioCargoRepository.class);
        AutorizacaoService service = new AutorizacaoService(usuarioRepository, usuarioCargoRepository);

        Usuario usuario = usuario(2, true);
        Cargo cargo = new Cargo(2, "Funcionário", "Operação");
        UsuarioCargo vinculo = new UsuarioCargo();
        vinculo.setUsuario(usuario);
        vinculo.setCargo(cargo);

        when(usuarioRepository.findById(2)).thenReturn(Optional.of(usuario));
        when(usuarioCargoRepository.findByUsuarioId(2)).thenReturn(List.of(vinculo));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.exigirAdministrador(2)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void bloqueiaUsuarioInativo() {
        UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
        UsuarioCargoRepository usuarioCargoRepository = mock(UsuarioCargoRepository.class);
        AutorizacaoService service = new AutorizacaoService(usuarioRepository, usuarioCargoRepository);

        when(usuarioRepository.findById(3)).thenReturn(Optional.of(usuario(3, false)));

        assertThrows(UsuarioInexistenteOuInativoException.class, () -> service.exigirAdministrador(3));
    }

    private Usuario usuario(Integer id, boolean ativo) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setNome("Usuário " + id);
        usuario.setEmail("usuario" + id + "@exemplo.com");
        usuario.setSenha("hash");
        usuario.setAtivo(ativo);
        return usuario;
    }
}

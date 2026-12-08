package school.sptech.wmw_projeto_pi.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.config.PasswordConfig;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioAdminResponseDto;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioRequestDtoCreate;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioRequestDtoUpdate;
import school.sptech.wmw_projeto_pi.entity.Cargo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.entity.UsuarioCargo;
import school.sptech.wmw_projeto_pi.repository.CargoRepository;
import school.sptech.wmw_projeto_pi.repository.PermissaoCargoRepository;
import school.sptech.wmw_projeto_pi.repository.PermissaoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioCargoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

class UsuarioServiceTests {

    private UsuarioRepository usuarioRepository;
    private UsuarioCargoRepository usuarioCargoRepository;
    private CargoRepository cargoRepository;
    private AutorizacaoService autorizacaoService;
    private PasswordEncoder passwordEncoder;
    private UsuarioService service;
    private Usuario administrador;

    @BeforeEach
    void preparar() {
        usuarioRepository = mock(UsuarioRepository.class);
        usuarioCargoRepository = mock(UsuarioCargoRepository.class);
        cargoRepository = mock(CargoRepository.class);
        autorizacaoService = mock(AutorizacaoService.class);
        passwordEncoder = new PasswordConfig().passwordEncoder();
        service = new UsuarioService(
                usuarioRepository,
                usuarioCargoRepository,
                cargoRepository,
                mock(PermissaoRepository.class),
                mock(PermissaoCargoRepository.class),
                autorizacaoService,
                passwordEncoder,
                mock(AuditoriaService.class)
        );

        administrador = usuario(1, true);
        administrador.setNome("Administrador");
        when(autorizacaoService.exigirAdministrador(1)).thenReturn(administrador);
    }

    @Test
    void criaUsuarioComEmailNormalizadoSenhaComHashECargo() {
        Cargo funcionario = new Cargo(2, "Funcionário", "Operação");
        when(usuarioRepository.existsByEmailIgnoreCase("novo@exemplo.com")).thenReturn(false);
        when(cargoRepository.findAllById(List.of(2))).thenReturn(List.of(funcionario));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario usuario = invocation.getArgument(0);
            usuario.setId(10);
            return usuario;
        });
        when(usuarioCargoRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        UsuarioRequestDtoCreate dto = new UsuarioRequestDtoCreate();
        dto.setNome(" Novo Usuário ");
        dto.setEmail(" NOVO@EXEMPLO.COM ");
        dto.setSenha("SenhaForte123");
        dto.setCargoIds(List.of(2));

        UsuarioAdminResponseDto resultado = service.criar(dto, 1);

        assertEquals("novo@exemplo.com", resultado.getEmail());
        assertEquals("Novo Usuário", resultado.getNome());
        assertTrue(resultado.getAtivo());
        assertEquals(1, resultado.getCargos().size());
        assertEquals("Funcionário", resultado.getCargos().get(0).getNome());

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());
        assertTrue(passwordEncoder.matches("SenhaForte123", captor.getValue().getSenha()));
    }

    @Test
    void impedeDesativarOProprioUsuario() {
        when(usuarioRepository.findById(1)).thenReturn(Optional.of(administrador));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.alterarStatus(1, false, 1)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void impedeDesativarUltimoAdministradorAtivo() {
        Usuario alvo = usuario(2, true);
        Cargo cargoAdmin = new Cargo(1, Cargo.NOME_ADMINISTRADOR, "Administração");
        UsuarioCargo vinculo = new UsuarioCargo();
        vinculo.setUsuario(alvo);
        vinculo.setCargo(cargoAdmin);

        when(usuarioRepository.findById(2)).thenReturn(Optional.of(alvo));
        when(usuarioCargoRepository.findByUsuarioId(2)).thenReturn(List.of(vinculo));
        when(usuarioRepository.contarUsuariosAtivosPorCargo(Cargo.NOME_ADMINISTRADOR)).thenReturn(1L);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.alterarStatus(2, false, 1)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void impedeRemoverCargoDoUltimoAdministradorAtivo() {
        Usuario alvo = usuario(2, true);
        Cargo cargoAdmin = new Cargo(1, Cargo.NOME_ADMINISTRADOR, "Administração");
        Cargo funcionario = new Cargo(2, "Funcionário", "Operação");
        UsuarioCargo vinculo = new UsuarioCargo();
        vinculo.setUsuario(alvo);
        vinculo.setCargo(cargoAdmin);

        when(usuarioRepository.findById(2)).thenReturn(Optional.of(alvo));
        when(usuarioCargoRepository.findByUsuarioId(2)).thenReturn(List.of(vinculo));
        when(cargoRepository.findAllById(List.of(2))).thenReturn(List.of(funcionario));
        when(usuarioRepository.contarUsuariosAtivosPorCargo(Cargo.NOME_ADMINISTRADOR)).thenReturn(1L);

        UsuarioRequestDtoUpdate dto = new UsuarioRequestDtoUpdate();
        dto.setNome("Usuário 2");
        dto.setEmail("usuario2@exemplo.com");
        dto.setCargoIds(List.of(2));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.atualizar(2, dto, 1)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void atualizaSenhaComHashCompativelEPreservaQuandoVazia() {
        Usuario alvo = usuario(2, true);
        Cargo funcionario = new Cargo(2, "Funcionário", "Operação");
        when(usuarioRepository.findById(2)).thenReturn(Optional.of(alvo));
        when(cargoRepository.findAllById(List.of(2))).thenReturn(List.of(funcionario));
        when(usuarioCargoRepository.findByUsuarioId(2)).thenReturn(List.of());
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(usuarioCargoRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        UsuarioRequestDtoUpdate dto = new UsuarioRequestDtoUpdate();
        dto.setNome(alvo.getNome());
        dto.setEmail(alvo.getEmail());
        dto.setCargoIds(List.of(2));
        dto.setSenha("NovaSenha123!");

        service.atualizar(2, dto, 1);
        assertTrue(passwordEncoder.matches("NovaSenha123!", alvo.getSenha()));
        String hashNovo = alvo.getSenha();
        dto.setSenha("");
        service.atualizar(2, dto, 1);
        assertEquals(hashNovo, alvo.getSenha());
        verify(autorizacaoService, times(2)).exigirAdministrador(1);
    }

    private Usuario usuario(Integer id, boolean ativo) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setNome("Usuário " + id);
        usuario.setEmail("usuario" + id + "@exemplo.com");
        usuario.setSenha(passwordEncoder == null ? "hash" : passwordEncoder.encode("SenhaForte123"));
        usuario.setAtivo(ativo);
        return usuario;
    }
}

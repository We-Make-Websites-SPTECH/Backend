package school.sptech.wmw_projeto_pi.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import school.sptech.wmw_projeto_pi.config.PasswordConfig;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioCadastroDTO;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioLoginDTO;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioResponseDTO;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.exception.CredenciaisInvalidasException;
import school.sptech.wmw_projeto_pi.repository.UsuarioCargoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTests {

    private final UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
    private final PasswordEncoder passwordEncoder = new PasswordConfig().passwordEncoder();
    private final AuditoriaService auditoriaService = mock(AuditoriaService.class);
    private final UsuarioCargoRepository usuarioCargoRepository = mock(UsuarioCargoRepository.class);
    private final AuthService service = new AuthService(
            usuarioRepository,
            usuarioCargoRepository,
            passwordEncoder,
            auditoriaService,
            mock(EmailService.class)
    );

    @Test
    void deveCadastrarUsuarioComEmailNormalizadoESenhaComHash() {
        UsuarioCadastroDTO dto = new UsuarioCadastroDTO();
        dto.setNome(" Teste ");
        dto.setEmail(" TESTE@EXAMPLE.COM ");
        dto.setSenha("SenhaTeste123!");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario usuario = invocation.getArgument(0);
            usuario.setId(1);
            return usuario;
        });

        UsuarioResponseDTO resposta = service.cadastrar(dto);

        assertThat(resposta.getEmail()).isEqualTo("teste@example.com");
        assertThat(resposta.getNome()).isEqualTo("Teste");
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository, times(2)).save(captor.capture());
        Usuario usuario = captor.getValue();
        assertThat(usuario.getSenha()).isNotEqualTo(dto.getSenha());
        assertThat(passwordEncoder.matches(dto.getSenha(), usuario.getSenha())).isTrue();
        assertThat(usuario.getAtivo()).isTrue();
        assertThat(usuario.getCreatedBy()).isSameAs(usuario);
        assertThat(usuario.getUpdatedBy()).isSameAs(usuario);
        verify(auditoriaService).registrar(
                same(usuario),
                eq(CategoriaAuditoriaEnum.USUARIO_PERMISSAO),
                eq(AcaoAuditoriaEnum.CRIAR),
                eq("usuario"),
                eq(1),
                anyString(),
                isNull(),
                eq(Map.of("nome", "Teste", "email", "teste@example.com", "ativo", true)),
                isNull()
        );
    }

    @Test
    void devePermitirLoginComEmailNormalizadoESenhaCorreta() {
        Usuario usuario = usuario(true);
        when(usuarioRepository.findByEmail("teste@example.com")).thenReturn(Optional.of(usuario));
        UsuarioLoginDTO dto = login(" TESTE@EXAMPLE.COM ", "SenhaTeste123!");

        UsuarioResponseDTO resposta = service.login(dto);

        assertThat(resposta.getId()).isEqualTo(usuario.getId());
        verify(usuarioRepository).findByEmail("teste@example.com");
    }

    @Test
    void deveRejeitarLoginComSenhaIncorreta() {
        when(usuarioRepository.findByEmail("teste@example.com")).thenReturn(Optional.of(usuario(true)));
        UsuarioLoginDTO dto = login("teste@example.com", "senha incorreta");

        assertThatExceptionOfType(CredenciaisInvalidasException.class).isThrownBy(() -> service.login(dto));
    }

    @Test
    void deveRejeitarLoginDeUsuarioInativo() {
        when(usuarioRepository.findByEmail("teste@example.com")).thenReturn(Optional.of(usuario(false)));
        UsuarioLoginDTO dto = login("teste@example.com", "SenhaTeste123!");

        assertThatExceptionOfType(CredenciaisInvalidasException.class).isThrownBy(() -> service.login(dto));
    }

    @Test
    void deveRejeitarLoginComHashInvalido() {
        Usuario usuario = usuario(true);
        usuario.setSenha("SenhaTeste123!");
        when(usuarioRepository.findByEmail("teste@example.com")).thenReturn(Optional.of(usuario));
        UsuarioLoginDTO dto = login("teste@example.com", "SenhaTeste123!");

        assertThatExceptionOfType(CredenciaisInvalidasException.class).isThrownBy(() -> service.login(dto));
    }

    @Test
    void deveRejeitarLoginDeUsuarioInexistente() {
        when(usuarioRepository.findByEmail("ausente@example.com")).thenReturn(Optional.empty());
        UsuarioLoginDTO dto = login("ausente@example.com", "SenhaTeste123!");

        assertThatExceptionOfType(CredenciaisInvalidasException.class).isThrownBy(() -> service.login(dto));
    }

    @Test
    void devePreservarUsuarioInativo() {
        Usuario usuario = new Usuario(1, "Teste", "teste@example.com", "hash", false);

        assertThat(usuario.getAtivo()).isFalse();
    }

    private Usuario usuario(boolean ativo) {
        Usuario usuario = new Usuario();
        usuario.setId(1);
        usuario.setNome("Teste");
        usuario.setEmail("teste@example.com");
        usuario.setSenha(passwordEncoder.encode("SenhaTeste123!"));
        usuario.setAtivo(ativo);
        return usuario;
    }

    private UsuarioLoginDTO login(String email, String senha) {
        UsuarioLoginDTO dto = new UsuarioLoginDTO();
        dto.setEmail(email);
        dto.setSenha(senha);
        return dto;
    }
}

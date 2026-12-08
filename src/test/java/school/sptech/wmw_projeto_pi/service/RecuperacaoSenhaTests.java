package school.sptech.wmw_projeto_pi.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.dto.usuario.SolicitacaoRecuperacaoSenhaDTO;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioCargoRepository;

import java.time.Clock;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class RecuperacaoSenhaTests {

    private final UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
    private final EmailService emailService = mock(EmailService.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final Clock clock = mock(Clock.class);
    private final AuthService service = new AuthService(
            usuarioRepository,
            mock(UsuarioCargoRepository.class),
            passwordEncoder,
            mock(AuditoriaService.class),
            emailService,
            clock
    );

    @Test
    void deveNormalizarEmailENotificaSemAlterarSenha() {
        Usuario usuario = new Usuario(1, "Teste", "teste@example.com", "hash-original", true);
        when(usuarioRepository.findByEmail("teste@example.com")).thenReturn(Optional.of(usuario));
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao(" TESTE@EXAMPLE.COM ");

        service.solicitarRedefinicao(dto);

        verify(emailService).notificarSolicitacaoRedefinicao(usuario);
        verify(usuarioRepository).findByEmail("teste@example.com");
        verifyNoMoreInteractions(usuarioRepository);
        verifyNoInteractions(passwordEncoder);
        assertThat(usuario.getSenha()).isEqualTo("hash-original");
    }

    @Test
    void deveIgnorarSolicitacaoDeUsuarioInativo() {
        Usuario usuario = new Usuario(1, "Teste", "teste@example.com", "hash", false);
        when(usuarioRepository.findByEmail("teste@example.com")).thenReturn(Optional.of(usuario));
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao("teste@example.com");

        assertThatCode(() -> service.solicitarRedefinicao(dto)).doesNotThrowAnyException();

        verifyNoInteractions(emailService);
    }

    @Test
    void deveIgnorarSolicitacaoDeUsuarioInexistente() {
        when(usuarioRepository.findByEmail("ausente@example.com")).thenReturn(Optional.empty());
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao("ausente@example.com");

        assertThatCode(() -> service.solicitarRedefinicao(dto)).doesNotThrowAnyException();

        verifyNoInteractions(emailService);
    }

    @Test
    void deveLimitarRepeticaoNormalizadaAntesDe60Segundos() {
        Usuario usuario = new Usuario(1, "Teste", "teste@example.com", "hash", true);
        when(usuarioRepository.findByEmail("teste@example.com")).thenReturn(Optional.of(usuario));
        service.solicitarRedefinicao(solicitacao("teste@example.com"));
        when(clock.millis()).thenReturn(59_999L);
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao(" TESTE@EXAMPLE.COM ");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.solicitarRedefinicao(dto)
        );

        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        verify(emailService).notificarSolicitacaoRedefinicao(usuario);
    }

    @Test
    void devePermitirNovaSolicitacaoDepoisDe60Segundos() {
        Usuario usuario = new Usuario(1, "Teste", "teste@example.com", "hash", true);
        when(usuarioRepository.findByEmail("teste@example.com")).thenReturn(Optional.of(usuario));
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao("teste@example.com");
        service.solicitarRedefinicao(dto);
        when(clock.millis()).thenReturn(60_000L);

        service.solicitarRedefinicao(dto);

        verify(emailService, times(2)).notificarSolicitacaoRedefinicao(usuario);
    }

    @Test
    void deveLimitarTambemEmailAusenteSemEnviar() {
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao("ausente@example.com");
        service.solicitarRedefinicao(dto);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.solicitarRedefinicao(dto)
        );

        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        verifyNoInteractions(emailService);
    }

    @Test
    void devePropagarFalhaDeEnvioSemAlterarUsuario() {
        Usuario usuario = new Usuario(1, "Teste", "teste@example.com", "hash", true);
        when(usuarioRepository.findByEmail("teste@example.com")).thenReturn(Optional.of(usuario));
        doThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE))
                .when(emailService).notificarSolicitacaoRedefinicao(usuario);
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao("teste@example.com");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.solicitarRedefinicao(dto)
        );

        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        verify(usuarioRepository, never()).save(any());
        assertThat(usuario.getSenha()).isEqualTo("hash");
    }

    @Test
    void deveLimitarMemoriaELiberaEntradasExpiradas() {
        for (int indice = 0; indice < 1000; indice++) {
            service.solicitarRedefinicao(solicitacao("usuario" + indice + "@example.com"));
        }
        SolicitacaoRecuperacaoSenhaDTO dto = solicitacao("outro@example.com");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.solicitarRedefinicao(dto)
        );

        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        when(clock.millis()).thenReturn(60_000L);
        assertThatCode(() -> service.solicitarRedefinicao(dto)).doesNotThrowAnyException();
    }

    private SolicitacaoRecuperacaoSenhaDTO solicitacao(String email) {
        SolicitacaoRecuperacaoSenhaDTO dto = new SolicitacaoRecuperacaoSenhaDTO();
        dto.setEmail(email);
        return dto;
    }
}

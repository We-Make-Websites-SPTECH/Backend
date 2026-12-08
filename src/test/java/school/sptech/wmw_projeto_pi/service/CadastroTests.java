package school.sptech.wmw_projeto_pi.service;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.config.PasswordConfig;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioCadastroDTO;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioResponseDTO;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.repository.UsuarioCargoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CadastroTests {

    private final UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
    private final PasswordEncoder passwordEncoder = new PasswordConfig().passwordEncoder();
    private final AuthService service = new AuthService(usuarioRepository, mock(UsuarioCargoRepository.class), passwordEncoder, mock(AuditoriaService.class), mock(EmailService.class));

    @Test
    void deveRetornarConflitoParaEmailDuplicadoSemSalvar() {
        when(usuarioRepository.existsByEmail("teste@example.com")).thenReturn(true);
        UsuarioCadastroDTO dto = cadastro("SenhaTeste123!");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.cadastrar(dto)
        );

        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void deveRejeitarSenhaAcimaDe72BytesMesmoComMenosDe64Caracteres() {
        UsuarioCadastroDTO dto = cadastro("é".repeat(37));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.cadastrar(dto)
        );

        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void deveAceitar72BytesEGravarBcrypt() {
        UsuarioCadastroDTO dto = cadastro("é".repeat(36));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UsuarioResponseDTO resposta = service.cadastrar(dto);

        assertThat(resposta.getEmail()).isEqualTo("teste@example.com");
        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository, times(2)).save(captor.capture());
        assertThat(captor.getValue().getSenha()).startsWith("{bcrypt}");
        assertThat(captor.getValue().getAtivo()).isTrue();
        assertThat(passwordEncoder.matches(dto.getSenha(), captor.getValue().getSenha())).isTrue();
    }

    @Test
    void devePreservarVerificacaoDosHashesAntigos() {
        Pbkdf2PasswordEncoder encoderAntigo = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        String hash = "{pbkdf2@SpringSecurity_v5_8}" + encoderAntigo.encode("SenhaAntiga123!");

        assertThat(passwordEncoder.matches("SenhaAntiga123!", hash)).isTrue();
        assertThat(passwordEncoder.matches("senha incorreta", hash)).isFalse();
    }

    @Test
    void deveValidarNomeEmailESenha() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            UsuarioCadastroDTO valido = cadastro("SenhaTeste123!");
            UsuarioCadastroDTO invalido = cadastro("curta");
            invalido.setNome(" ");
            invalido.setEmail("invalido");

            List<String> campos = validator.validate(invalido).stream()
                    .map(violacao -> violacao.getPropertyPath().toString())
                    .toList();

            assertThat(validator.validate(valido)).isEmpty();
            assertThat(campos).contains("nome", "email", "senha");
        }
    }

    @Test
    void deveRejeitarNomeAcimaDe45Caracteres() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            UsuarioCadastroDTO dto = cadastro("SenhaTeste123!");
            dto.setNome("a".repeat(46));

            assertThat(validator.validate(dto)).isNotEmpty();
        }
    }

    private UsuarioCadastroDTO cadastro(String senha) {
        UsuarioCadastroDTO dto = new UsuarioCadastroDTO();
        dto.setNome(" Teste ");
        dto.setEmail("TESTE@example.com");
        dto.setSenha(senha);
        return dto;
    }
}

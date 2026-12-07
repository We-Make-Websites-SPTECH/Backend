package school.sptech.wmw_projeto_pi;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import school.sptech.wmw_projeto_pi.config.PasswordConfig;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioCadastroDTO;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;
import school.sptech.wmw_projeto_pi.service.AuthService;
import school.sptech.wmw_projeto_pi.service.AuditoriaService;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class CadastroTests {
    private UsuarioCadastroDTO dto(String senha) {
        var dto = new UsuarioCadastroDTO();
        dto.setNome(" Teste ");
        dto.setEmail("TESTE@example.com");
        dto.setSenha(senha);
        return dto;
    }

    @Test
    void emailDuplicadoRetornaConflitoSemSalvar() {
        var repository = mock(UsuarioRepository.class);
        when(repository.existsByEmail("teste@example.com")).thenReturn(true);
        var service = new AuthService(repository, new PasswordConfig().passwordEncoder(), mock(AuditoriaService.class));
        var erro = assertThrows(ResponseStatusException.class,
                () -> service.cadastrar(dto("SenhaTeste123!")));
        assertEquals(HttpStatus.CONFLICT, erro.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void rejeitaSenhaAcimaDe72BytesMesmoComMenosDe64Caracteres() {
        var repository = mock(UsuarioRepository.class);
        var service = new AuthService(repository, new PasswordConfig().passwordEncoder(), mock(AuditoriaService.class));
        var erro = assertThrows(ResponseStatusException.class,
                () -> service.cadastrar(dto("\u00e9".repeat(37))));
        assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());
        verify(repository, never()).save(any());
    }

    @Test
    void aceita72BytesEGravaBcrypt() {
        var repository = mock(UsuarioRepository.class);
        when(repository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario usuario = invocation.getArgument(0);
            assertTrue(usuario.getSenha().startsWith("{bcrypt}"));
            assertTrue(Boolean.TRUE.equals(usuario.getAtivo()));
            return usuario;
        });
        var service = new AuthService(repository, new PasswordConfig().passwordEncoder(), mock(AuditoriaService.class));
        assertEquals("teste@example.com", service.cadastrar(dto("\u00e9".repeat(36))).getEmail());
        verify(repository, times(2)).save(any(Usuario.class));
    }

    @Test
    void preservaVerificacaoDosHashesAntigos() {
        var antigo = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
        String hash = "{pbkdf2@SpringSecurity_v5_8}" + antigo.encode("SenhaAntiga123!");
        var encoder = new PasswordConfig().passwordEncoder();
        assertTrue(encoder.matches("SenhaAntiga123!", hash));
        assertFalse(encoder.matches("senha incorreta", hash));
    }

    @Test
    void validaNomeEmailESenha() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertTrue(validator.validate(dto("SenhaTeste123!")).isEmpty());
            var invalido = dto("curta");
            invalido.setNome(" ");
            invalido.setEmail("invalido");
            var campos = validator.validate(invalido).stream()
                    .map(v -> v.getPropertyPath().toString()).toList();
            assertTrue(campos.containsAll(java.util.List.of("nome", "email", "senha")));
            invalido = dto("SenhaTeste123!");
            invalido.setNome("a".repeat(46));
            assertFalse(validator.validate(invalido).isEmpty());
        }
    }
}

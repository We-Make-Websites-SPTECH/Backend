package school.sptech.wmw_projeto_pi.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.exception.UsuarioInexistenteOuInativoException;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class AuditoriaInterceptorTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private AuditoriaInterceptor auditoriaInterceptor;

    @Nested
    @DisplayName("Testes preHandle")
    class PreHandleTest {

        @Test
        @DisplayName("Deve definir o contexto com o usuário do header e limpar no final")
        void deveDefinirContextoComUsuarioDoHeader() {
            // Given
            AuditoriaContexto.limpar();
            HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
            HttpServletResponse response = Mockito.mock(HttpServletResponse.class);
            Usuario usuario = new Usuario(1, "Ana", "ana@exemplo.com", "senha", true);

            // When
            Mockito.when(request.getMethod()).thenReturn("GET");
            Mockito.when(request.getHeader("Usuario-Id")).thenReturn("1");
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));

            boolean continuar = auditoriaInterceptor.preHandle(request, response, null);

            // Then
            Assertions.assertTrue(continuar);
            Assertions.assertEquals(1, AuditoriaContexto.atual().usuarioId());

            auditoriaInterceptor.afterCompletion(request, response, null, null);

            Assertions.assertNull(AuditoriaContexto.atual());
        }

        @Test
        @DisplayName("Deve rejeitar usuário inativo")
        void deveRejeitarUsuarioInativo() {
            // Given
            AuditoriaContexto.limpar();
            HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
            HttpServletResponse response = Mockito.mock(HttpServletResponse.class);
            Usuario usuario = new Usuario(1, "Ana", "ana@exemplo.com", "senha", false);

            // When & Then
            Mockito.when(request.getMethod()).thenReturn("GET");
            Mockito.when(request.getHeader("Usuario-Id")).thenReturn("1");
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));

            Assertions.assertThrows(
                    UsuarioInexistenteOuInativoException.class,
                    () -> auditoriaInterceptor.preHandle(request, response, null)
            );

            Assertions.assertNull(AuditoriaContexto.atual());
        }
    }
}

package school.sptech.wmw_projeto_pi;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.controller.AuthController;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioCadastroDTO;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioResponseDTO;
import school.sptech.wmw_projeto_pi.service.AuthService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthControllerTests {
    private AuthService authService;
    private AuthController controller;
    private UsuarioCadastroDTO cadastro;

    @BeforeEach
    void preparar() {
        authService = mock(AuthService.class);
        controller = new AuthController(authService);
        cadastro = new UsuarioCadastroDTO();
        cadastro.setNome("Teste");
        cadastro.setEmail("teste@example.com");
        cadastro.setSenha("SenhaTeste123!");
    }

    @Test
    void cadastroRetorna201ComRespostaDoService() {
        var usuario = new UsuarioResponseDTO(1, "Teste", "teste@example.com", true);
        when(authService.cadastrar(cadastro)).thenReturn(usuario);

        var resposta = controller.cadastrar(cadastro);

        assertEquals(HttpStatus.CREATED, resposta.getStatusCode());
        assertSame(usuario, resposta.getBody());
        verify(authService).cadastrar(cadastro);
        verifyNoMoreInteractions(authService);
    }

    @Test
    void cadastroPropagaConflitoDeEmailDoService() {
        var erro = new ResponseStatusException(HttpStatus.CONFLICT, "E-mail ja cadastrado.");
        when(authService.cadastrar(cadastro)).thenThrow(erro);

        var recebido = assertThrows(ResponseStatusException.class,
                () -> controller.cadastrar(cadastro));

        assertSame(erro, recebido);
        assertEquals(HttpStatus.CONFLICT, recebido.getStatusCode());
        verify(authService).cadastrar(cadastro);
    }

    @Test
    void cadastroPropagaRejeicaoDeSenhaDoService() {
        var erro = new ResponseStatusException(HttpStatus.BAD_REQUEST, "Senha acima de 72 bytes.");
        when(authService.cadastrar(cadastro)).thenThrow(erro);

        var recebido = assertThrows(ResponseStatusException.class,
                () -> controller.cadastrar(cadastro));

        assertSame(erro, recebido);
        assertEquals(HttpStatus.BAD_REQUEST, recebido.getStatusCode());
        verify(authService).cadastrar(cadastro);
    }
}

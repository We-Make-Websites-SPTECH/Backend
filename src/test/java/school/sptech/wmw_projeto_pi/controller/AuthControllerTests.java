package school.sptech.wmw_projeto_pi.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.dto.usuario.SolicitacaoRecuperacaoSenhaDTO;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioCadastroDTO;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioResponseDTO;
import school.sptech.wmw_projeto_pi.service.AuthService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class AuthControllerTests {

    private final AuthService authService = mock(AuthService.class);
    private final AuthController controller = new AuthController(authService);

    @Test
    void deveRetornar204SemCorpo() {
        SolicitacaoRecuperacaoSenhaDTO solicitacao = new SolicitacaoRecuperacaoSenhaDTO();
        solicitacao.setEmail("teste@example.com");

        ResponseEntity<Void> resposta = controller.solicitarRedefinicao(solicitacao);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(resposta.getBody()).isNull();
        verify(authService).solicitarRedefinicao(solicitacao);
    }

    @Test
    void devePropagarFalhaDeEnvioDoService() {
        SolicitacaoRecuperacaoSenhaDTO solicitacao = new SolicitacaoRecuperacaoSenhaDTO();
        solicitacao.setEmail("teste@example.com");

        ResponseStatusException erro = new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
        doThrow(erro).when(authService).solicitarRedefinicao(solicitacao);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> controller.solicitarRedefinicao(solicitacao)
        );

        assertThat(exception).isSameAs(erro);
        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void deveRetornar201ComRespostaDoService() {
        UsuarioCadastroDTO cadastro = cadastro();
        UsuarioResponseDTO usuario = new UsuarioResponseDTO(1, "Teste", "teste@example.com", true);
        when(authService.cadastrar(cadastro)).thenReturn(usuario);

        ResponseEntity<UsuarioResponseDTO> resposta = controller.cadastrar(cadastro);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(resposta.getBody()).isSameAs(usuario);
        verify(authService).cadastrar(cadastro);
        verifyNoMoreInteractions(authService);
    }

    @Test
    void devePropagarConflitoDeEmailDoService() {
        UsuarioCadastroDTO cadastro = cadastro();
        ResponseStatusException erro = new ResponseStatusException(HttpStatus.CONFLICT, "E-mail ja cadastrado.");
        when(authService.cadastrar(cadastro)).thenThrow(erro);

        ResponseStatusException recebido = assertThrows(ResponseStatusException.class,
                () -> controller.cadastrar(cadastro));

        assertThat(recebido).isSameAs(erro);
        assertThat(recebido.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        verify(authService).cadastrar(cadastro);
    }

    @Test
    void devePropagarRejeicaoDeSenhaDoService() {
        UsuarioCadastroDTO cadastro = cadastro();
        ResponseStatusException erro = new ResponseStatusException(HttpStatus.BAD_REQUEST, "Senha acima de 72 bytes.");
        when(authService.cadastrar(cadastro)).thenThrow(erro);

        ResponseStatusException recebido = assertThrows(ResponseStatusException.class,
                () -> controller.cadastrar(cadastro));

        assertThat(recebido).isSameAs(erro);
        assertThat(recebido.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(authService).cadastrar(cadastro);
    }

    private UsuarioCadastroDTO cadastro() {
        UsuarioCadastroDTO dto = new UsuarioCadastroDTO();
        dto.setNome("Teste");
        dto.setEmail("teste@example.com");
        dto.setSenha("SenhaTeste123!");
        return dto;
    }
}

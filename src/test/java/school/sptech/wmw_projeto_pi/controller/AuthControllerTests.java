package school.sptech.wmw_projeto_pi.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.dto.usuario.SolicitacaoRecuperacaoSenhaDTO;
import school.sptech.wmw_projeto_pi.service.AuthService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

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
}

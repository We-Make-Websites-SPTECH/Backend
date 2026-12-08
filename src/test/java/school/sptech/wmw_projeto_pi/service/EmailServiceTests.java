package school.sptech.wmw_projeto_pi.service;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.entity.Usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class EmailServiceTests {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailService service = new EmailService(mailSender, "conta1@gmail.com", "conta2@gmail.com");

    @Test
    void deveEnviarDadosDoCadastroAoAdministradorSemHash() {
        Usuario usuario = new Usuario(15, "João", "funcionario@example.com", "hash-secreto", true);

        service.notificarSolicitacaoRedefinicao(usuario);

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage mensagem = captor.getValue();
        assertThat(mensagem.getFrom()).isEqualTo("conta1@gmail.com");
        assertThat(mensagem.getTo()).containsExactly("conta2@gmail.com");
        assertThat(mensagem.getSubject()).isEqualTo("Solicitação de redefinição de senha");
        assertThat(mensagem.getText()).contains("João");
        assertThat(mensagem.getText()).contains("funcionario@example.com");
        assertThat(mensagem.getText()).contains("15");
        assertThat(mensagem.getText()).doesNotContain("hash-secreto");
    }

    @Test
    void deveRetornar503SemDetalhesDoProvedor() {
        Usuario usuario = new Usuario(1, "Teste", "teste@example.com", "hash", true);
        doThrow(new MailSendException("detalhes SMTP privados"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.notificarSolicitacaoRedefinicao(usuario)
        );

        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(exception.getReason()).doesNotContain("privados");
        assertThat(exception.getCause()).isNull();
    }

    @Test
    void deveRecusarEnvioSemRemetente() {
        EmailService service = new EmailService(mailSender, "", "admin@example.com");
        Usuario usuario = new Usuario();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.notificarSolicitacaoRedefinicao(usuario)
        );

        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        verifyNoInteractions(mailSender);
    }

    @Test
    void deveRecusarEnvioSemDestinatario() {
        EmailService service = new EmailService(mailSender, "sistema@example.com", "");
        Usuario usuario = new Usuario();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.notificarSolicitacaoRedefinicao(usuario)
        );

        assertThat(exception.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        verifyNoInteractions(mailSender);
    }
}

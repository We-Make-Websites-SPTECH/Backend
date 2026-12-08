package school.sptech.wmw_projeto_pi.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.entity.Usuario;

@Service
public class EmailService {
    private final JavaMailSender mailSender;
    private final String remetente;
    private final String administrador;

    public EmailService(JavaMailSender mailSender,
                        @Value("${app.mail.from}") String remetente,
                        @Value("${app.mail.admin-destino}") String administrador) {
        this.mailSender = mailSender;
        this.remetente = remetente;
        this.administrador = administrador;
    }

    public void notificarSolicitacaoRedefinicao(Usuario usuario) {
        if (remetente.isBlank() || administrador.isBlank()) {
            throw envioIndisponivel();
        }

        SimpleMailMessage mensagem = new SimpleMailMessage();
        mensagem.setFrom(remetente);
        mensagem.setTo(administrador);
        mensagem.setSubject("Solicitação de redefinição de senha");
        mensagem.setText("""
                Um funcionário solicitou a redefinição de senha.

                Nome: %s
                E-mail: %s
                ID do usuário: %s

                Confirme a identidade do funcionário antes de realizar a alteração.
                Para redefinir a senha, acesse a tela de usuários, edite o cadastro
                indicado e informe a nova senha.
                """.formatted(usuario.getNome(), usuario.getEmail(), usuario.getId()));

        try {
            mailSender.send(mensagem);
        } catch (MailException exception) {
            throw envioIndisponivel();
        }
    }

    private ResponseStatusException envioIndisponivel() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Não foi possível enviar a solicitação. Tente novamente mais tarde.");
    }
}

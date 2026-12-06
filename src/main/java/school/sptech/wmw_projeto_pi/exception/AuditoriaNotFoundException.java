package school.sptech.wmw_projeto_pi.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(code = HttpStatus.NOT_FOUND)
public class AuditoriaNotFoundException extends RuntimeException {
    public AuditoriaNotFoundException() {
        this("Registro de auditoria não encontrado.");
    }

    public AuditoriaNotFoundException(String mensagem) {
        super(mensagem);
    }
}

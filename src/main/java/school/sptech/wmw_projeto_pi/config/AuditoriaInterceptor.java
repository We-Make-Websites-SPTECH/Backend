package school.sptech.wmw_projeto_pi.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.exception.UsuarioInexistenteOuInativoException;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

@Component
public class AuditoriaInterceptor implements HandlerInterceptor {
    private final UsuarioRepository usuarioRepository;

    public AuditoriaInterceptor(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        AuditoriaContexto.limpar();

        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String header = request.getHeader("Usuario-Id");
        if (header == null || header.isBlank()) {
            return true;
        }

        Integer usuarioId;
        try {
            usuarioId = Integer.valueOf(header.trim());
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Header Usuario-Id inválido.");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .filter(encontrado -> Boolean.TRUE.equals(encontrado.getAtivo()))
                .orElseThrow(UsuarioInexistenteOuInativoException::new);

        AuditoriaContexto.definir(new AuditoriaContexto.DadosContexto(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail()
        ));

        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception exception) {
        AuditoriaContexto.limpar();
    }
}

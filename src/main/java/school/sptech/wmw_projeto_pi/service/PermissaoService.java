package school.sptech.wmw_projeto_pi.service;

import org.springframework.stereotype.Service;
import school.sptech.wmw_projeto_pi.entity.Permissao;
import school.sptech.wmw_projeto_pi.repository.PermissaoRepository;

import java.util.List;

@Service
public class PermissaoService {

    private final PermissaoRepository permissaoRepository;
    private final AutorizacaoService autorizacaoService;

    public PermissaoService(PermissaoRepository permissaoRepository,
                            AutorizacaoService autorizacaoService) {
        this.permissaoRepository = permissaoRepository;
        this.autorizacaoService = autorizacaoService;
    }

    public List<Permissao> listarTodas(Integer usuarioId) {
        autorizacaoService.exigirAdministrador(usuarioId);
        return permissaoRepository.findAllByOrderByDescricaoAscIdAsc();
    }
}

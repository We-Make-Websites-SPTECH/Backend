package school.sptech.wmw_projeto_pi.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import school.sptech.wmw_projeto_pi.config.AuditoriaContexto;
import school.sptech.wmw_projeto_pi.config.AuditoriaContexto.DadosContexto;
import school.sptech.wmw_projeto_pi.dto.auditoria.AuditoriaResponseDto;
import school.sptech.wmw_projeto_pi.entity.Auditoria;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.ResultadoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.exception.AuditoriaNotFoundException;
import school.sptech.wmw_projeto_pi.repository.AuditoriaRepository;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuditoriaService {
    private static final int TAMANHO_ENTIDADE = 64;
    private static final int TAMANHO_ENTIDADE_ID = 64;
    private static final int TAMANHO_DESCRICAO = 255;
    private static final int TAMANHO_CAMPOS_ALTERADOS = 255;
    private static final int TAMANHO_MOTIVO_FALHA = 255;
    private static final int TAMANHO_NOME_USUARIO = 45;
    private static final int TAMANHO_EMAIL_USUARIO = 255;

    private final AuditoriaRepository auditoriaRepository;
    private final JsonMapper jsonMapper;

    public AuditoriaService(AuditoriaRepository auditoriaRepository, JsonMapper jsonMapper) {
        this.auditoriaRepository = auditoriaRepository;
        this.jsonMapper = jsonMapper;
    }

    public List<Auditoria> buscarComFiltros(
            String busca,
            LocalDate data,
            CategoriaAuditoriaEnum categoria,
            Integer usuarioId
    ) {
        LocalDateTime dataInicio = null;
        LocalDateTime dataFim = null;

        if (data != null) {
            dataInicio = data.atStartOfDay();
            dataFim = data.plusDays(1).atStartOfDay();
        }

        return auditoriaRepository.buscarComFiltros(
                dataInicio,
                dataFim,
                usuarioId,
                categoria,
                busca == null || busca.isBlank() ? null : busca.trim()
        );
    }

    public Auditoria buscarPorId(Long id) {
        if (id == null) {
            throw new AuditoriaNotFoundException();
        }

        return auditoriaRepository.findById(id)
                .orElseThrow(AuditoriaNotFoundException::new);
    }

    /**
     * Evento de sucesso simples: usa o usuário do contexto da requisição, origem API e sem before/after.
     */
    @Transactional
    public void registrar(CategoriaAuditoriaEnum categoria, AcaoAuditoriaEnum acao,
                          String entidade, Object entidadeId, String descricao) {
        DadosContexto contexto = contextoObrigatorio();
        persistir(contexto, categoria, acao, entidade, entidadeId, descricao,
                null, null, null, OrigemAuditoriaEnum.API, ResultadoAuditoriaEnum.SUCESSO, null);
    }

    /**
     * Evento de sucesso completo: usa o usuário do contexto e permite informar origem e before/after.
     */
    @Transactional
    public void registrar(CategoriaAuditoriaEnum categoria, AcaoAuditoriaEnum acao,
                          String entidade, Object entidadeId, String descricao,
                          Object dadosAnteriores, Object dadosNovos, String camposAlterados,
                          OrigemAuditoriaEnum origem) {
        DadosContexto contexto = contextoObrigatorio();
        persistir(contexto, categoria, acao, entidade, entidadeId, descricao,
                dadosAnteriores, dadosNovos, camposAlterados, origem, ResultadoAuditoriaEnum.SUCESSO, null);
    }

    /**
     * Evento de sucesso com ator explícito. Usado no autocadastro, quando ainda não existe header Usuario-Id.
     */
    @Transactional
    public void registrar(Usuario ator, CategoriaAuditoriaEnum categoria, AcaoAuditoriaEnum acao,
                          String entidade, Object entidadeId, String descricao,
                          Object dadosAnteriores, Object dadosNovos, String camposAlterados) {
        if (ator == null) {
            throw new IllegalArgumentException("Ator da auditoria é obrigatório.");
        }
        if (ator.getId() == null) {
            throw new IllegalArgumentException("Ator da auditoria precisa estar persistido.");
        }

        DadosContexto contexto = new DadosContexto(ator.getId(), ator.getNome(), ator.getEmail());
        persistir(contexto, categoria, acao, entidade, entidadeId, descricao,
                dadosAnteriores, dadosNovos, camposAlterados, OrigemAuditoriaEnum.API,
                ResultadoAuditoriaEnum.SUCESSO, null);
    }

    /**
     * Evento de falha: usa o usuário do contexto e abre uma transação separada para sobreviver ao rollback.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarFalha(CategoriaAuditoriaEnum categoria, AcaoAuditoriaEnum acao,
                               String entidade, Object entidadeId, String descricao,
                               String motivoFalha, Object dadosNovos, OrigemAuditoriaEnum origem) {
        DadosContexto contexto = contextoObrigatorio();
        persistir(contexto, categoria, acao, entidade, entidadeId, descricao,
                null, dadosNovos, null, origem, ResultadoAuditoriaEnum.FALHA, motivoFalha);
    }

    private void persistir(DadosContexto contexto,
                           CategoriaAuditoriaEnum categoria, AcaoAuditoriaEnum acao,
                           String entidade, Object entidadeId, String descricao,
                           Object dadosAnteriores, Object dadosNovos, String camposAlterados,
                           OrigemAuditoriaEnum origem, ResultadoAuditoriaEnum resultado,
                           String motivoFalha) {
        if (categoria == null || acao == null) {
            throw new IllegalArgumentException("Categoria e ação da auditoria são obrigatórias.");
        }
        if (descricao == null || descricao.isBlank()) {
            throw new IllegalArgumentException("Descrição da auditoria é obrigatória.");
        }
        if (contexto == null || contexto.usuarioId() == null
                || contexto.usuarioNome() == null || contexto.usuarioEmail() == null) {
            throw new IllegalStateException("Dados do usuário da auditoria estão incompletos.");
        }

        String entidadeIdTexto = entidadeId == null ? null : String.valueOf(entidadeId);

        Auditoria auditoria = new Auditoria();
        auditoria.setDataHora(LocalDateTime.now());
        auditoria.setUsuarioId(contexto.usuarioId());
        auditoria.setUsuarioNome(limitar(contexto.usuarioNome(), TAMANHO_NOME_USUARIO));
        auditoria.setUsuarioEmail(limitar(contexto.usuarioEmail(), TAMANHO_EMAIL_USUARIO));
        auditoria.setCategoria(categoria);
        auditoria.setAcao(acao);
        auditoria.setEntidade(limitar(entidade, TAMANHO_ENTIDADE));
        auditoria.setEntidadeId(limitar(entidadeIdTexto, TAMANHO_ENTIDADE_ID));
        auditoria.setDescricao(limitar(descricao, TAMANHO_DESCRICAO));
        auditoria.setDadosAnteriores(serializar(dadosAnteriores));
        auditoria.setDadosNovos(serializar(dadosNovos));
        auditoria.setCamposAlterados(limitar(camposAlterados, TAMANHO_CAMPOS_ALTERADOS));
        auditoria.setOrigem(origem == null ? OrigemAuditoriaEnum.API : origem);
        auditoria.setResultado(resultado);
        auditoria.setMotivoFalha(limitar(motivoFalha, TAMANHO_MOTIVO_FALHA));

        auditoriaRepository.save(auditoria);
    }

    private DadosContexto contextoObrigatorio() {
        DadosContexto contexto = AuditoriaContexto.atual();
        if (contexto == null) {
            throw new IllegalStateException(
                    "Contexto de auditoria ausente. A requisição precisa do header Usuario-Id ou de um ator explícito.");
        }
        return contexto;
    }

    private String serializar(Object valor) {
        if (valor == null) {
            return null;
        }

        try {
            return jsonMapper.writeValueAsString(valor);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Falha ao serializar os dados de auditoria.", exception);
        }
    }

    private String limitar(String valor, int tamanho) {
        if (valor == null) {
            return null;
        }

        String texto = valor.trim();
        if (texto.length() <= tamanho) {
            return texto;
        }

        return texto.substring(0, tamanho);
    }
}

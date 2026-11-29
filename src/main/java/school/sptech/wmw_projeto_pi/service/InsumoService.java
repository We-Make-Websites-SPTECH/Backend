package school.sptech.wmw_projeto_pi.service;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import school.sptech.wmw_projeto_pi.entity.Insumo;
import school.sptech.wmw_projeto_pi.entity.MovimentacaoEstoque;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.UnidadeMedidaEnum;
import school.sptech.wmw_projeto_pi.exception.AlteracaoUnidadeComMovimentacaoException;
import school.sptech.wmw_projeto_pi.exception.DadosInsumoConflitantesException;
import school.sptech.wmw_projeto_pi.exception.InsumoDesativadoException;
import school.sptech.wmw_projeto_pi.exception.InsumoNotFoundException;
import school.sptech.wmw_projeto_pi.exception.UsuarioInexistenteOuInativoException;
import school.sptech.wmw_projeto_pi.repository.InsumoRepository;
import school.sptech.wmw_projeto_pi.repository.MovimentacaoEstoqueRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
public class InsumoService {
    private final InsumoRepository insumoRepository;
    private final UsuarioRepository usuarioRepository;
    private final MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;
    private final MovimentacaoEstoqueService movimentacaoEstoqueService;
    private final AuditoriaService auditoriaService;

    public InsumoService(InsumoRepository insumoRepository, UsuarioRepository usuarioRepository,
                         MovimentacaoEstoqueRepository movimentacaoEstoqueRepository,
                         MovimentacaoEstoqueService movimentacaoEstoqueService,
                         AuditoriaService auditoriaService) {
        this.insumoRepository = insumoRepository;
        this.usuarioRepository = usuarioRepository;
        this.movimentacaoEstoqueRepository = movimentacaoEstoqueRepository;
        this.movimentacaoEstoqueService = movimentacaoEstoqueService;
        this.auditoriaService = auditoriaService;
    }

    public List<Insumo> getAll(String busca, Boolean ativo) {
        List<Insumo> insumos = insumoRepository.findByNomeContainingIgnoreCaseOrderByNomeAscIdAsc(busca.trim());

        if (ativo == null) {
            return insumos;
        }

        List<Insumo> insumosFiltrados = new ArrayList<>();
        for (Insumo insumo : insumos) {
            if (ativo.equals(insumo.getAtivo())) {
                insumosFiltrados.add(insumo);
            }
        }
        return insumosFiltrados;
    }

    public Insumo getById(Integer id) {
        Optional<Insumo> insumoOptional = insumoRepository.findById(id);
        if (insumoOptional.isEmpty()) {
            throw new InsumoNotFoundException();
        }

        return insumoOptional.get();
    }

    @Transactional
    public Insumo create(Insumo insumo, Integer idUsuario) {
        Usuario usuario = findUser(idUsuario);
        BigDecimal saldoInicial = insumo.getQuantidadeAtual();

        insumo.setNome(insumo.getNome().trim());
        insumo.setQuantidadeAtual(BigDecimal.ZERO);
        insumo.setAtivo(true);
        insumo.setCreatedBy(usuario);

        salvarInsumo(insumo);
        BigDecimal saldoInicialLiquido = EstoqueService.calcularQuantidadeLiquida(saldoInicial, insumo.getPercentualPerda());
        movimentacaoEstoqueService.registrarSaldoInicial(insumo.getId(), usuario, saldoInicialLiquido);

        Map<String, Object> dadosNovos = new LinkedHashMap<>();
        dadosNovos.put("nome", insumo.getNome());
        dadosNovos.put("unidade_medida", unidadeParaTexto(insumo.getUnidadeMedida()));
        dadosNovos.put("percentual_perda", insumo.getPercentualPerda());
        dadosNovos.put("ativo", insumo.getAtivo());
        dadosNovos.put("quantidade_atual", insumo.getQuantidadeAtual());
        dadosNovos.put("saldo_inicial_informado", saldoInicial);

        auditoriaService.registrar(
                CategoriaAuditoriaEnum.CADASTRO_INSUMO,
                AcaoAuditoriaEnum.CRIAR,
                "insumo",
                insumo.getId(),
                "Insumo " + insumo.getNome() + " cadastrado",
                null,
                dadosNovos,
                null,
                OrigemAuditoriaEnum.API
        );

        return insumo;
    }

    @Transactional
    public Insumo update(Integer id, Insumo insumoRequest, Integer idUsuario) {
        Usuario usuario = findUser(idUsuario);
        Insumo insumoExistente = buscarParaAtualizar(id);

        if (!Boolean.TRUE.equals(insumoExistente.getAtivo())) {
            throw new InsumoDesativadoException();
        }

        String nomeAnterior = insumoExistente.getNome();
        UnidadeMedidaEnum unidadeAnterior = insumoExistente.getUnidadeMedida();
        Integer perdaAnterior = insumoExistente.getPercentualPerda();

        String nomeNovo = insumoRequest.getNome().trim();
        UnidadeMedidaEnum unidadeNova = insumoRequest.getUnidadeMedida();
        Integer perdaNova = insumoRequest.getPercentualPerda();

        boolean unidadeAlterada = !Objects.equals(unidadeAnterior, unidadeNova);
        if (unidadeAlterada && movimentacaoEstoqueRepository.existsByInsumoIdAndQuantidadeGreaterThan(id, BigDecimal.ZERO)) {
            throw new AlteracaoUnidadeComMovimentacaoException();
        }

        List<String> camposAlterados = new ArrayList<>();
        if (!Objects.equals(nomeAnterior, nomeNovo)) {
            camposAlterados.add("nome");
        }
        if (unidadeAlterada) {
            camposAlterados.add("unidade_medida");
        }
        if (!Objects.equals(perdaAnterior, perdaNova)) {
            camposAlterados.add("percentual_perda");
        }

        insumoExistente.setNome(nomeNovo);
        insumoExistente.setUnidadeMedida(unidadeNova);
        insumoExistente.setPercentualPerda(perdaNova);
        insumoExistente.setUpdatedBy(usuario);

        salvarInsumo(insumoExistente);

        if (!camposAlterados.isEmpty()) {
            Map<String, Object> dadosAnteriores = new LinkedHashMap<>();
            dadosAnteriores.put("nome", nomeAnterior);
            dadosAnteriores.put("unidade_medida", unidadeParaTexto(unidadeAnterior));
            dadosAnteriores.put("percentual_perda", perdaAnterior);

            Map<String, Object> dadosNovos = new LinkedHashMap<>();
            dadosNovos.put("nome", nomeNovo);
            dadosNovos.put("unidade_medida", unidadeParaTexto(unidadeNova));
            dadosNovos.put("percentual_perda", perdaNova);

            auditoriaService.registrar(
                    CategoriaAuditoriaEnum.CADASTRO_INSUMO,
                    AcaoAuditoriaEnum.ATUALIZAR,
                    "insumo",
                    id,
                    "Insumo " + nomeNovo + " atualizado",
                    dadosAnteriores,
                    dadosNovos,
                    String.join(",", camposAlterados),
                    OrigemAuditoriaEnum.API
            );
        }

        return insumoExistente;
    }

    @Transactional
    public void desativar(Integer id, Integer idUsuario) {
        Usuario usuario = findUser(idUsuario);
        Insumo insumo = buscarParaAtualizar(id);

        if (!Boolean.TRUE.equals(insumo.getAtivo())) {
            return;
        }

        insumo.setAtivo(false);
        insumo.setUpdatedBy(usuario);

        insumoRepository.save(insumo);

        Map<String, Object> dadosAnteriores = new LinkedHashMap<>();
        dadosAnteriores.put("ativo", true);

        Map<String, Object> dadosNovos = new LinkedHashMap<>();
        dadosNovos.put("ativo", false);

        auditoriaService.registrar(
                CategoriaAuditoriaEnum.CADASTRO_INSUMO,
                AcaoAuditoriaEnum.DESATIVAR,
                "insumo",
                id,
                "Insumo " + insumo.getNome() + " desativado",
                dadosAnteriores,
                dadosNovos,
                "ativo",
                OrigemAuditoriaEnum.API
        );
    }

    public List<MovimentacaoEstoque> getMovimentacoes(Integer id) {
        getById(id);

        return movimentacaoEstoqueRepository.findByInsumoIdOrderByDataHoraAscIdAsc(id);
    }

    public Usuario findUser(Integer id) {
        Optional<Usuario> usuarioOptional = usuarioRepository.findById(id);
        if (usuarioOptional.isEmpty()) {
            throw new UsuarioInexistenteOuInativoException();
        }

        Usuario usuario = usuarioOptional.get();
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new UsuarioInexistenteOuInativoException();
        }

        return usuario;
    }

    public void validarUsuario(Integer idUsuario) {
        findUser(idUsuario);
    }

    private Insumo buscarParaAtualizar(Integer id) {
        Optional<Insumo> insumoOptional = insumoRepository.findInsumoById(id);
        if (insumoOptional.isEmpty()) {
            throw new InsumoNotFoundException();
        }

        return insumoOptional.get();
    }

    private void salvarInsumo(Insumo insumo) {
        try {
            insumoRepository.saveAndFlush(insumo);
        } catch (DataIntegrityViolationException exception) {
            throw new DadosInsumoConflitantesException();
        }
    }

    private String unidadeParaTexto(UnidadeMedidaEnum unidadeMedida) {
        if (unidadeMedida == UnidadeMedidaEnum.GRAMA) {
            return "g";
        }
        if (unidadeMedida == UnidadeMedidaEnum.UNIDADE) {
            return "un";
        }

        return null;
    }
}

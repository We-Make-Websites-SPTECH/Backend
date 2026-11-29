package school.sptech.wmw_projeto_pi.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import school.sptech.wmw_projeto_pi.entity.Produto;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.TipoProdutoEnum;
import school.sptech.wmw_projeto_pi.exception.NoContentException;
import school.sptech.wmw_projeto_pi.exception.ProductNotFoundException;
import school.sptech.wmw_projeto_pi.exception.UserNotFoundException;
import school.sptech.wmw_projeto_pi.repository.ProdutoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
public class ProdutoService {
    private final ProdutoRepository produtoRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;

    public ProdutoService(ProdutoRepository produtoRepository, UsuarioRepository usuarioRepository,
                          AuditoriaService auditoriaService) {
        this.produtoRepository = produtoRepository;
        this.usuarioRepository = usuarioRepository;
        this.auditoriaService = auditoriaService;
    }

    public List<Produto> getAll() {
        List<Produto> produtos = produtoRepository.findAll();
        if (produtos.isEmpty()) throw new NoContentException();

        return produtos;
    }

    public Produto getById(Integer id) {
        Optional<Produto> produtoOptional = produtoRepository.findById(id);
        if (produtoOptional.isEmpty()) throw new ProductNotFoundException();

        return produtoOptional.get();
    }

    @Transactional
    public Produto create(Produto produto, Integer idUsuario) {
        Usuario usuario = findUser(idUsuario);
        produto.setAtivo(true);
        produto.setCreatedBy(usuario);
        produto.setUpdatedBy(usuario);

        Produto produtoSalvo = produtoRepository.save(produto);

        Map<String, Object> dadosNovos = new LinkedHashMap<>();
        dadosNovos.put("nome", produtoSalvo.getNome());
        dadosNovos.put("tipo", produtoSalvo.getTipo() == null ? null : produtoSalvo.getTipo().name());
        dadosNovos.put("tamanho", produtoSalvo.getTamanho());
        dadosNovos.put("ativo", produtoSalvo.getAtivo());

        auditoriaService.registrar(
                CategoriaAuditoriaEnum.CADASTRO_PRODUTO,
                AcaoAuditoriaEnum.CRIAR,
                "produto",
                produtoSalvo.getId(),
                "Produto " + produtoSalvo.getNome() + " cadastrado",
                null,
                dadosNovos,
                null,
                OrigemAuditoriaEnum.API
        );

        return produtoSalvo;
    }

    @Transactional
    public Produto update(Integer id, Produto produtoRequest, Integer idUsuario) {
        Produto produtoExistente = getById(id);
        Usuario usuario = findUser(idUsuario);

        String nomeAnterior = produtoExistente.getNome();
        TipoProdutoEnum tipoAnterior = produtoExistente.getTipo();
        Integer tamanhoAnterior = produtoExistente.getTamanho();
        Boolean ativoAnterior = produtoExistente.getAtivo();

        String nomeNovo = produtoRequest.getNome();
        TipoProdutoEnum tipoNovo = produtoRequest.getTipo();
        Integer tamanhoNovo = produtoRequest.getTamanho();
        Boolean ativoNovo = produtoRequest.getAtivo();

        List<String> camposAlterados = new ArrayList<>();
        if (!Objects.equals(nomeAnterior, nomeNovo)) {
            camposAlterados.add("nome");
        }
        if (!Objects.equals(tipoAnterior, tipoNovo)) {
            camposAlterados.add("tipo");
        }
        if (!Objects.equals(tamanhoAnterior, tamanhoNovo)) {
            camposAlterados.add("tamanho");
        }
        if (!Objects.equals(ativoAnterior, ativoNovo)) {
            camposAlterados.add("ativo");
        }

        produtoRequest.setCreatedBy(produtoExistente.getCreatedBy());
        produtoRequest.setCreatedAt(produtoExistente.getCreatedAt());
        produtoRequest.setUpdatedBy(usuario);
        produtoRequest.setId(id);

        Produto produtoSalvo = produtoRepository.save(produtoRequest);

        if (!camposAlterados.isEmpty()) {
            AcaoAuditoriaEnum acao;
            if (camposAlterados.size() == 1 && camposAlterados.contains("ativo")) {
                acao = Boolean.TRUE.equals(ativoNovo)
                        ? AcaoAuditoriaEnum.REATIVAR
                        : AcaoAuditoriaEnum.DESATIVAR;
            } else {
                acao = AcaoAuditoriaEnum.ATUALIZAR;
            }

            Map<String, Object> dadosAnteriores = new LinkedHashMap<>();
            dadosAnteriores.put("nome", nomeAnterior);
            dadosAnteriores.put("tipo", tipoAnterior == null ? null : tipoAnterior.name());
            dadosAnteriores.put("tamanho", tamanhoAnterior);
            dadosAnteriores.put("ativo", ativoAnterior);

            Map<String, Object> dadosNovos = new LinkedHashMap<>();
            dadosNovos.put("nome", nomeNovo);
            dadosNovos.put("tipo", tipoNovo == null ? null : tipoNovo.name());
            dadosNovos.put("tamanho", tamanhoNovo);
            dadosNovos.put("ativo", ativoNovo);

            String descricao = switch (acao) {
                case DESATIVAR -> "Produto " + nomeNovo + " desativado";
                case REATIVAR -> "Produto " + nomeNovo + " reativado";
                default -> "Produto " + nomeNovo + " atualizado";
            };

            auditoriaService.registrar(
                    CategoriaAuditoriaEnum.CADASTRO_PRODUTO,
                    acao,
                    "produto",
                    id,
                    descricao,
                    dadosAnteriores,
                    dadosNovos,
                    String.join(",", camposAlterados),
                    OrigemAuditoriaEnum.API
            );
        }

        return produtoSalvo;
    }

    public Usuario findUser(Integer id) {
        Optional<Usuario> usuarioOptional = usuarioRepository.findById(id);
        if (usuarioOptional.isEmpty()) throw new UserNotFoundException();
        Usuario usuario = usuarioOptional.get();

        return usuario;
    }
}

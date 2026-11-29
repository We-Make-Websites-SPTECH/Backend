package school.sptech.wmw_projeto_pi.service;

import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import school.sptech.wmw_projeto_pi.dto.produtoInsumo.*;
import school.sptech.wmw_projeto_pi.entity.Insumo;
import school.sptech.wmw_projeto_pi.entity.Produto;
import school.sptech.wmw_projeto_pi.entity.ProdutoInsumo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.UnidadeMedidaEnum;
import school.sptech.wmw_projeto_pi.exception.InsumoNotFoundException;
import school.sptech.wmw_projeto_pi.exception.InsumoDesativadoException;
import school.sptech.wmw_projeto_pi.exception.ProductNotFoundException;
import school.sptech.wmw_projeto_pi.exception.ReceitaNotFoundException;
import school.sptech.wmw_projeto_pi.exception.UserNotFoundException;
import school.sptech.wmw_projeto_pi.mapper.ProdutoInsumoMapper;
import school.sptech.wmw_projeto_pi.repository.InsumoRepository;
import school.sptech.wmw_projeto_pi.repository.ProdutoInsumoRepository;
import school.sptech.wmw_projeto_pi.repository.ProdutoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class ProdutoInsumoService {
    private final ProdutoInsumoRepository produtoInsumoRepository;
    private final ProdutoRepository produtoRepository;
    private final UsuarioRepository usuarioRepository;
    private final InsumoRepository insumoRepository;
    private final AuditoriaService auditoriaService;

    public ProdutoInsumoService(ProdutoInsumoRepository produtoInsumoRepository, ProdutoRepository produtoRepository, UsuarioRepository usuarioRepository, InsumoRepository insumoRepository, AuditoriaService auditoriaService) {
        this.produtoInsumoRepository = produtoInsumoRepository;
        this.produtoRepository = produtoRepository;
        this.usuarioRepository = usuarioRepository;
        this.insumoRepository = insumoRepository;
        this.auditoriaService = auditoriaService;
    }

    public List<ReceitaResponseDto> getAllReceitas() {
        List<ProdutoInsumo> listaProdutoInsumo = produtoInsumoRepository.findAll();

        List<ReceitaResponseDto> receitas = new ArrayList<>();
        List<Integer> produtosAdicionados = new ArrayList<>();

        for (ProdutoInsumo pi : listaProdutoInsumo) {
            Integer produtoId = pi.getProduto().getId();

            if (!produtosAdicionados.contains(produtoId)) {
                List<ProdutoInsumo> ingredientesReceita = new ArrayList<>();

                for (ProdutoInsumo ingrediente : listaProdutoInsumo) {
                    if (ingrediente.getProduto().getId().equals(produtoId)) {
                        ingredientesReceita.add(ingrediente);
                    }
                }

                receitas.add(ProdutoInsumoMapper.toReceitaResponseDto(ingredientesReceita));
                produtosAdicionados.add(produtoId);
            }
        }
        return receitas;
    }

    public ReceitaResponseDto getReceitaByProdutoId(Integer produtoId) {
        validarProduto(produtoId);

        List<ProdutoInsumo> ingredientes = produtoInsumoRepository.findByProdutoId(produtoId);

        if (ingredientes.isEmpty()) throw new ReceitaNotFoundException();

        return ProdutoInsumoMapper.toReceitaResponseDto(ingredientes);
    }

    @Transactional
    public ReceitaResponseDto create(ProdutoInsumoRequestDto receitaRequest, Integer idUsuario) {
        validarProduto(receitaRequest.getProdutoId());
        validarUsuario(idUsuario);

        Produto produto = produtoRepository.findById(receitaRequest.getProdutoId())
                .orElseThrow(ProductNotFoundException::new);

        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(UserNotFoundException::new);

        List<ProdutoInsumo> listaProdutoInsumo = new ArrayList<>();

        for (ProdutoInsumoItemRequestDto ingredienteRequest : receitaRequest.getIngredientes()) {
            validarInsumo(ingredienteRequest.getInsumoId());

            Insumo insumo = insumoRepository.findById(ingredienteRequest.getInsumoId())
                    .orElseThrow(InsumoNotFoundException::new);

            ProdutoInsumo entity = ProdutoInsumoMapper.toEntity(
                    produto,
                    insumo,
                    ingredienteRequest.getQuantidade(),
                    usuario
            );

            listaProdutoInsumo.add(entity);
        }

        List<ProdutoInsumo> receitasSalvas = produtoInsumoRepository.saveAll(listaProdutoInsumo);

        List<Map<String, Object>> ingredientes = new ArrayList<>();
        for (ProdutoInsumo pi : receitasSalvas) {
            ingredientes.add(ingredienteParaMap(pi));
        }

        Map<String, Object> dadosNovos = new LinkedHashMap<>();
        dadosNovos.put("ingredientes", ingredientes);

        auditoriaService.registrar(
                CategoriaAuditoriaEnum.RECEITA,
                AcaoAuditoriaEnum.CRIAR,
                "receita",
                produto.getId(),
                "Receita do produto " + produto.getNome()
                        + " criada com " + receitasSalvas.size() + " ingrediente(s)",
                null,
                dadosNovos,
                null,
                OrigemAuditoriaEnum.API
        );

        return ProdutoInsumoMapper.toReceitaResponseDto(receitasSalvas);
    }


    @Transactional
    public ReceitaResponseDto updateReceita(Integer produtoId, ProdutoInsumoUpdateRequestDto receitaRequest,Integer idUsuario) {
        validarProduto(produtoId);
        validarUsuario(idUsuario);

        Produto produto = produtoRepository.findById(produtoId)
                .orElseThrow(ProductNotFoundException::new);

        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(UserNotFoundException::new);

        List<ProdutoInsumo> ingredientesAtuais = produtoInsumoRepository.findByProdutoId(produtoId);

        List<ProdutoInsumo> ingredientesParaSalvar = new ArrayList<>();
        List<ProdutoInsumo> ingredientesParaRemover = new ArrayList<>();

        List<ProdutoInsumoItemRequestDto> ingredientesNovos = new ArrayList<>(receitaRequest.getIngredientes());

        for (ProdutoInsumoItemRequestDto ingrediente : ingredientesNovos) {
            validarInsumo(ingrediente.getInsumoId());
        }

        Map<Integer, BigDecimal> quantidadesAnteriores = new LinkedHashMap<>();
        List<Map<String, Object>> ingredientesAnteriores = new ArrayList<>();
        for (ProdutoInsumo atual : ingredientesAtuais) {
            quantidadesAnteriores.put(atual.getInsumo().getId(), atual.getQuantidade());
            ingredientesAnteriores.add(ingredienteParaMap(atual));
        }

        List<Map<String, Object>> adicionados = new ArrayList<>();
        List<Map<String, Object>> alterados = new ArrayList<>();
        List<Map<String, Object>> removidos = new ArrayList<>();

        for (ProdutoInsumo ingredienteAtual : ingredientesAtuais) {
            boolean encontrado = false;

            for (int i = 0; i < ingredientesNovos.size(); i++) {
                ProdutoInsumoItemRequestDto ingredienteRequest = ingredientesNovos.get(i);

                if (ingredienteAtual.getInsumo().getId().equals(ingredienteRequest.getInsumoId())) {
                    BigDecimal quantidadeAnterior = quantidadesAnteriores.get(ingredienteAtual.getInsumo().getId());
                    BigDecimal quantidadeNova = ingredienteRequest.getQuantidade();

                    if (quantidadeAnterior.compareTo(quantidadeNova) != 0) {
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("insumo_id", ingredienteAtual.getInsumo().getId());
                        item.put("insumo_nome", ingredienteAtual.getInsumo().getNome());
                        item.put("unidade_medida", unidadeParaTexto(ingredienteAtual.getInsumo().getUnidadeMedida()));
                        item.put("quantidade_anterior", quantidadeAnterior);
                        item.put("quantidade_nova", quantidadeNova);
                        alterados.add(item);
                    }

                    ingredienteAtual.setQuantidade(quantidadeNova);
                    ingredienteAtual.setUpdatedBy(usuario);

                    ingredientesParaSalvar.add(ingredienteAtual);

                    ingredientesNovos.remove(i);

                    encontrado = true;
                    break;
                }
            }

            if (!encontrado) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("insumo_id", ingredienteAtual.getInsumo().getId());
                item.put("insumo_nome", ingredienteAtual.getInsumo().getNome());
                item.put("unidade_medida", unidadeParaTexto(ingredienteAtual.getInsumo().getUnidadeMedida()));
                item.put("quantidade_anterior", ingredienteAtual.getQuantidade());
                removidos.add(item);

                ingredientesParaRemover.add(ingredienteAtual);
            }
        }

        produtoInsumoRepository.deleteAll(ingredientesParaRemover);

        for (ProdutoInsumoItemRequestDto ingredienteRequest : ingredientesNovos) {
            validarInsumo(ingredienteRequest.getInsumoId());

            Insumo insumo = insumoRepository.findById(ingredienteRequest.getInsumoId())
                    .orElseThrow(InsumoNotFoundException::new);

            ProdutoInsumo novoIngrediente = ProdutoInsumoMapper.toEntity(produto, insumo, ingredienteRequest.getQuantidade(), usuario);
            ingredientesParaSalvar.add(novoIngrediente);

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("insumo_id", insumo.getId());
            item.put("insumo_nome", insumo.getNome());
            item.put("unidade_medida", unidadeParaTexto(insumo.getUnidadeMedida()));
            item.put("quantidade", ingredienteRequest.getQuantidade());
            adicionados.add(item);
        }

        produtoInsumoRepository.saveAll(ingredientesParaSalvar);

        List<ProdutoInsumo> receitaAtualizada = produtoInsumoRepository.findByProdutoId(produtoId);

        if (!adicionados.isEmpty() || !alterados.isEmpty() || !removidos.isEmpty()) {
            List<Map<String, Object>> ingredientesFinais = new ArrayList<>();
            for (ProdutoInsumo pi : receitaAtualizada) {
                ingredientesFinais.add(ingredienteParaMap(pi));
            }

            Map<String, Object> dadosAnteriores = new LinkedHashMap<>();
            dadosAnteriores.put("ingredientes", ingredientesAnteriores);

            Map<String, Object> dadosNovos = new LinkedHashMap<>();
            dadosNovos.put("ingredientes", ingredientesFinais);
            dadosNovos.put("adicionados", adicionados);
            dadosNovos.put("alterados", alterados);
            dadosNovos.put("removidos", removidos);

            auditoriaService.registrar(
                    CategoriaAuditoriaEnum.RECEITA,
                    AcaoAuditoriaEnum.ATUALIZAR,
                    "receita",
                    produtoId,
                    "Receita do produto " + produto.getNome() + " atualizada",
                    dadosAnteriores,
                    dadosNovos,
                    "ingredientes",
                    OrigemAuditoriaEnum.API
            );
        }

        return ProdutoInsumoMapper.toReceitaResponseDto(receitaAtualizada);
    }


    public void validarProduto(Integer produtoId) {
        if (!produtoRepository.existsById(produtoId)) throw new ProductNotFoundException();
    }

    public void validarUsuario(Integer usuarioId) {
        if (!usuarioRepository.existsById(usuarioId)) throw new UserNotFoundException();
    }

    public void validarInsumo(Integer insumoId) {
        Optional<Insumo> insumoOptional = insumoRepository.findInsumoById(insumoId);

        if (insumoOptional.isEmpty()) {
            throw new InsumoNotFoundException();
        }

        Insumo insumo = insumoOptional.get();
        if (!Boolean.TRUE.equals(insumo.getAtivo())) {
            throw new InsumoDesativadoException();
        }
    }

    private Map<String, Object> ingredienteParaMap(ProdutoInsumo produtoInsumo) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("produto_insumo_id", produtoInsumo.getId());
        item.put("insumo_id", produtoInsumo.getInsumo().getId());
        item.put("insumo_nome", produtoInsumo.getInsumo().getNome());
        item.put("unidade_medida", unidadeParaTexto(produtoInsumo.getInsumo().getUnidadeMedida()));
        item.put("quantidade", produtoInsumo.getQuantidade());
        return item;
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

package school.sptech.wmw_projeto_pi.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import school.sptech.wmw_projeto_pi.dto.produtoInsumo.ProdutoInsumoItemRequestDto;
import school.sptech.wmw_projeto_pi.dto.produtoInsumo.ProdutoInsumoRequestDto;
import school.sptech.wmw_projeto_pi.dto.produtoInsumo.ProdutoInsumoUpdateRequestDto;
import school.sptech.wmw_projeto_pi.dto.produtoInsumo.ReceitaResponseDto;
import school.sptech.wmw_projeto_pi.entity.Insumo;
import school.sptech.wmw_projeto_pi.entity.Produto;
import school.sptech.wmw_projeto_pi.entity.ProdutoInsumo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.exception.InsumoDesativadoException;
import school.sptech.wmw_projeto_pi.repository.InsumoRepository;
import school.sptech.wmw_projeto_pi.repository.ProdutoInsumoRepository;
import school.sptech.wmw_projeto_pi.repository.ProdutoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class ProdutoInsumoServiceTest {

    @Mock
    private ProdutoInsumoRepository produtoInsumoRepository;
    @Mock
    private ProdutoRepository produtoRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private InsumoRepository insumoRepository;
    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private ProdutoInsumoService produtoInsumoService;

    @Nested
    @DisplayName("Testes criar receita")
    class CreateTest {

        @Test
        @DisplayName("Deve criar a receita com os ingredientes informados")
        void deveCriarReceitaComIngredientes() {
            // Given
            Produto produto = criarProduto();
            Usuario usuario = criarUsuario();
            Insumo molho = criarInsumo(1, "Molho");
            Insumo mussarela = criarInsumo(2, "Mussarela");

            ProdutoInsumoRequestDto pedido = new ProdutoInsumoRequestDto(1, List.of(
                    new ProdutoInsumoItemRequestDto(1, new BigDecimal("100.000")),
                    new ProdutoInsumoItemRequestDto(2, new BigDecimal("200.000"))
            ));

            // When
            Mockito.when(produtoRepository.existsById(1)).thenReturn(true);
            Mockito.when(usuarioRepository.existsById(1)).thenReturn(true);
            Mockito.when(produtoRepository.findById(1)).thenReturn(Optional.of(produto));
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(1)).thenReturn(Optional.of(molho));
            Mockito.when(insumoRepository.findById(1)).thenReturn(Optional.of(molho));
            Mockito.when(insumoRepository.findInsumoById(2)).thenReturn(Optional.of(mussarela));
            Mockito.when(insumoRepository.findById(2)).thenReturn(Optional.of(mussarela));
            Mockito.when(produtoInsumoRepository.saveAll(Mockito.anyList()))
                    .thenAnswer(invocacao -> invocacao.getArgument(0));

            ReceitaResponseDto resposta = produtoInsumoService.create(pedido, 1);

            // Then
            Assertions.assertEquals(2, resposta.getIngredientes().size());
            Mockito.verify(auditoriaService).registrar(
                    Mockito.eq(CategoriaAuditoriaEnum.RECEITA),
                    Mockito.eq(AcaoAuditoriaEnum.CRIAR),
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(),
                    Mockito.any(), Mockito.any(), Mockito.any(OrigemAuditoriaEnum.class)
            );
        }

        @Test
        @DisplayName("Deve lançar exceção quando um ingrediente está desativado")
        void deveLancarExcecaoQuandoIngredienteDesativado() {
            // Given
            Produto produto = criarProduto();
            Usuario usuario = criarUsuario();
            Insumo mussarela = criarInsumo(2, "Mussarela");
            mussarela.setAtivo(false);

            ProdutoInsumoRequestDto pedido = new ProdutoInsumoRequestDto(1, List.of(
                    new ProdutoInsumoItemRequestDto(2, new BigDecimal("200.000"))
            ));

            // When & Then
            Mockito.when(produtoRepository.existsById(1)).thenReturn(true);
            Mockito.when(usuarioRepository.existsById(1)).thenReturn(true);
            Mockito.when(produtoRepository.findById(1)).thenReturn(Optional.of(produto));
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(2)).thenReturn(Optional.of(mussarela));

            Assertions.assertThrows(
                    InsumoDesativadoException.class,
                    () -> produtoInsumoService.create(pedido, 1)
            );

            Mockito.verify(produtoInsumoRepository, Mockito.never()).saveAll(Mockito.anyList());
        }
    }

    @Nested
    @DisplayName("Testes atualizar receita")
    class UpdateReceitaTest {

        @Test
        @DisplayName("Deve adicionar, alterar e remover ingredientes")
        void deveAdicionarAlterarERemoverIngredientes() {
            // Given
            Produto produto = criarProduto();
            Usuario usuario = criarUsuario();
            Insumo molho = criarInsumo(1, "Molho");
            Insumo cebola = criarInsumo(2, "Cebola");
            Insumo oregano = criarInsumo(3, "Orégano");

            ProdutoInsumo ingredienteMolho = criarIngrediente(produto, molho, "100.000");
            ProdutoInsumo ingredienteCebola = criarIngrediente(produto, cebola, "50.000");
            List<ProdutoInsumo> receitaAtual = List.of(ingredienteMolho, ingredienteCebola);
            List<ProdutoInsumo> receitaFinal = List.of(ingredienteMolho, criarIngrediente(produto, oregano, "30.000"));

            // Pedido: molho muda para 150, cebola sai e orégano entra
            ProdutoInsumoUpdateRequestDto pedido = new ProdutoInsumoUpdateRequestDto(List.of(
                    new ProdutoInsumoItemRequestDto(1, new BigDecimal("150.000")),
                    new ProdutoInsumoItemRequestDto(3, new BigDecimal("30.000"))
            ));

            // When
            Mockito.when(produtoRepository.existsById(1)).thenReturn(true);
            Mockito.when(usuarioRepository.existsById(1)).thenReturn(true);
            Mockito.when(produtoRepository.findById(1)).thenReturn(Optional.of(produto));
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(produtoInsumoRepository.findByProdutoId(1)).thenReturn(receitaAtual, receitaFinal);
            Mockito.when(insumoRepository.findInsumoById(1)).thenReturn(Optional.of(molho));
            Mockito.when(insumoRepository.findInsumoById(3)).thenReturn(Optional.of(oregano));
            Mockito.when(insumoRepository.findById(3)).thenReturn(Optional.of(oregano));

            ReceitaResponseDto resposta = produtoInsumoService.updateReceita(1, pedido, 1);

            // Then
            Assertions.assertEquals(new BigDecimal("150.000"), ingredienteMolho.getQuantidade());
            Assertions.assertEquals(2, resposta.getIngredientes().size());
            Mockito.verify(produtoInsumoRepository).deleteAll(List.of(ingredienteCebola));
            Mockito.verify(auditoriaService).registrar(
                    Mockito.eq(CategoriaAuditoriaEnum.RECEITA),
                    Mockito.eq(AcaoAuditoriaEnum.ATUALIZAR),
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(),
                    Mockito.any(), Mockito.any(), Mockito.any(OrigemAuditoriaEnum.class)
            );
        }
    }

    private Produto criarProduto() {
        Produto produto = new Produto();
        produto.setId(1);
        produto.setNome("Pizza Calabresa");
        produto.setAtivo(true);
        return produto;
    }

    private Usuario criarUsuario() {
        Usuario usuario = new Usuario();
        usuario.setId(1);
        usuario.setNome("Ana");
        usuario.setAtivo(true);
        return usuario;
    }

    private Insumo criarInsumo(Integer id, String nome) {
        Insumo insumo = new Insumo();
        insumo.setId(id);
        insumo.setNome(nome);
        insumo.setAtivo(true);
        return insumo;
    }

    private ProdutoInsumo criarIngrediente(Produto produto, Insumo insumo, String quantidade) {
        ProdutoInsumo ingrediente = new ProdutoInsumo();
        ingrediente.setProduto(produto);
        ingrediente.setInsumo(insumo);
        ingrediente.setQuantidade(new BigDecimal(quantidade));
        return ingrediente;
    }
}

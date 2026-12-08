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
import school.sptech.wmw_projeto_pi.dto.importacao.ConsumoIngredienteRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ConsumoVariacaoRequestDto;
import school.sptech.wmw_projeto_pi.dto.interno.ComponenteConsumoDto;
import school.sptech.wmw_projeto_pi.entity.Insumo;
import school.sptech.wmw_projeto_pi.entity.Produto;
import school.sptech.wmw_projeto_pi.entity.ProdutoInsumo;
import school.sptech.wmw_projeto_pi.exception.ImportacaoInvalidaException;
import school.sptech.wmw_projeto_pi.repository.InsumoRepository;
import school.sptech.wmw_projeto_pi.repository.ProdutoInsumoRepository;

@ExtendWith(MockitoExtension.class)
class ConsumoServiceTest {

    @Mock
    private ProdutoInsumoRepository produtoInsumoRepository;
    @Mock
    private InsumoRepository insumoRepository;

    @InjectMocks
    private ConsumoService consumoService;

    @Nested
    @DisplayName("Testes calcular consumo")
    class CalcularConsumoTest {

        @Test
        @DisplayName("Deve multiplicar a receita pela quantidade vendida")
        void deveMultiplicarReceitaPelaQuantidade() {
            // Given
            Produto produto = criarProduto();
            Insumo molho = criarInsumo(1, "Molho");
            Insumo mussarela = criarInsumo(2, "Mussarela");
            List<ProdutoInsumo> receita = List.of(
                    criarIngrediente(produto, mussarela, "200.000"),
                    criarIngrediente(produto, molho, "100.000")
            );

            // When
            Mockito.when(produtoInsumoRepository.findByProdutoId(1)).thenReturn(receita);

            List<ComponenteConsumoDto> consumo = consumoService.calcularConsumo(produto, 3);

            // Then
            Assertions.assertEquals(2, consumo.size());
            Assertions.assertEquals(1, consumo.get(0).getInsumo().getId());
            Assertions.assertEquals(new BigDecimal("300.000"), consumo.get(0).getQuantidade());
            Assertions.assertEquals(2, consumo.get(1).getInsumo().getId());
            Assertions.assertEquals(new BigDecimal("600.000"), consumo.get(1).getQuantidade());
        }

        @Test
        @DisplayName("Deve lançar exceção quando o produto não tem receita")
        void deveLancarExcecaoQuandoProdutoSemReceita() {
            // Given
            Produto produto = criarProduto();

            // When & Then
            Mockito.when(produtoInsumoRepository.findByProdutoId(1)).thenReturn(List.of());

            Assertions.assertThrows(
                    ImportacaoInvalidaException.class,
                    () -> consumoService.calcularConsumo(produto, 1)
            );
        }

        @Test
        @DisplayName("Deve lançar exceção quando a receita tem insumo desativado")
        void deveLancarExcecaoQuandoReceitaTemInsumoDesativado() {
            // Given
            Produto produto = criarProduto();
            Insumo mussarela = criarInsumo(2, "Mussarela");
            mussarela.setAtivo(false);

            // When & Then
            Mockito.when(produtoInsumoRepository.findByProdutoId(1))
                    .thenReturn(List.of(criarIngrediente(produto, mussarela, "200.000")));

            Assertions.assertThrows(
                    ImportacaoInvalidaException.class,
                    () -> consumoService.calcularConsumo(produto, 1)
            );
        }
    }

    @Nested
    @DisplayName("Testes calcular consumo personalizado")
    class CalcularPersonalizadoTest {

        @Test
        @DisplayName("Deve somar o consumo padrão com o da variação")
        void deveSomarConsumoPadraoComVariacao() {
            // Given
            Produto produto = criarProduto();
            Insumo mussarela = criarInsumo(2, "Mussarela");
            List<ConsumoVariacaoRequestDto> variacoes = List.of(
                    criarVariacao("1", criarItemVariacao(2, "300.000"))
            );

            // When
            Mockito.when(produtoInsumoRepository.findByProdutoId(1))
                    .thenReturn(List.of(criarIngrediente(produto, mussarela, "200.000")));
            Mockito.when(insumoRepository.findById(2)).thenReturn(Optional.of(mussarela));

            List<ComponenteConsumoDto> consumo = consumoService.calcularPersonalizado(produto, 3, variacoes);

            // Then
            // 2 unidades padrão x 200 + 1 unidade personalizada x 300
            Assertions.assertEquals(1, consumo.size());
            Assertions.assertEquals(new BigDecimal("700.000"), consumo.get(0).getQuantidade());
        }

        @Test
        @DisplayName("Deve tirar o ingrediente que não está na variação (pizza sem cebola)")
        void deveRemoverIngredienteForaDaVariacao() {
            // Given
            Produto produto = criarProduto();
            Insumo molho = criarInsumo(1, "Molho");
            Insumo cebola = criarInsumo(3, "Cebola");

            // A variação lista os ingredientes que ficam: só o molho
            List<ConsumoVariacaoRequestDto> variacoes = List.of(
                    criarVariacao("1", criarItemVariacao(1, "100.000"))
            );

            // When
            Mockito.when(produtoInsumoRepository.findByProdutoId(1)).thenReturn(List.of(
                    criarIngrediente(produto, molho, "100.000"),
                    criarIngrediente(produto, cebola, "50.000")
            ));
            Mockito.when(insumoRepository.findById(1)).thenReturn(Optional.of(molho));

            List<ComponenteConsumoDto> consumo = consumoService.calcularPersonalizado(produto, 2, variacoes);

            // Then
            Assertions.assertEquals(2, consumo.size());
            Assertions.assertEquals(1, consumo.get(0).getInsumo().getId());
            Assertions.assertEquals(new BigDecimal("200.000"), consumo.get(0).getQuantidade());
            Assertions.assertEquals(3, consumo.get(1).getInsumo().getId());
            Assertions.assertEquals(new BigDecimal("50.000"), consumo.get(1).getQuantidade());
        }

        @Test
        @DisplayName("Deve lançar exceção quando as variações excedem a quantidade vendida")
        void deveLancarExcecaoQuandoVariacoesExcedemQuantidade() {
            // Given
            Produto produto = criarProduto();
            List<ConsumoVariacaoRequestDto> variacoes = List.of(
                    criarVariacao("3", criarItemVariacao(2, "300.000"))
            );

            // When & Then
            Assertions.assertThrows(
                    ImportacaoInvalidaException.class,
                    () -> consumoService.calcularPersonalizado(produto, 2, variacoes)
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

    private ConsumoIngredienteRequestDto criarItemVariacao(Integer insumoId, String quantidade) {
        ConsumoIngredienteRequestDto item = new ConsumoIngredienteRequestDto();
        item.setInsumoId(insumoId);
        item.setQuantidade(new BigDecimal(quantidade));
        return item;
    }

    private ConsumoVariacaoRequestDto criarVariacao(String unidades, ConsumoIngredienteRequestDto ingrediente) {
        ConsumoVariacaoRequestDto variacao = new ConsumoVariacaoRequestDto();
        variacao.setUnidades(new BigDecimal(unidades));
        variacao.setIngredientes(List.of(ingrediente));
        return variacao;
    }
}

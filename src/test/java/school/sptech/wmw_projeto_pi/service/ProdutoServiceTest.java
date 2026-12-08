package school.sptech.wmw_projeto_pi.service;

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
import school.sptech.wmw_projeto_pi.entity.Produto;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.exception.ProductNotFoundException;
import school.sptech.wmw_projeto_pi.repository.ProdutoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class ProdutoServiceTest {

    @Mock
    private ProdutoRepository produtoRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private ProdutoService produtoService;

    @Nested
    @DisplayName("Testes cadastrar produto")
    class CreateTest {

        @Test
        @DisplayName("Deve cadastrar o produto como ativo")
        void deveCadastrarProdutoAtivo() {
            // Given
            Usuario usuario = new Usuario();
            usuario.setId(1);

            Produto produto = new Produto();
            produto.setId(1);
            produto.setNome("Pizza Calabresa");

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(produtoRepository.save(produto)).thenReturn(produto);

            Produto resultado = produtoService.create(produto, 1);

            // Then
            Assertions.assertTrue(resultado.getAtivo());
            Assertions.assertEquals(usuario, resultado.getCreatedBy());
            Mockito.verify(auditoriaService).registrar(
                    Mockito.eq(CategoriaAuditoriaEnum.CADASTRO_PRODUTO),
                    Mockito.eq(AcaoAuditoriaEnum.CRIAR),
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(),
                    Mockito.any(), Mockito.any(), Mockito.any(OrigemAuditoriaEnum.class)
            );
        }
    }

    @Nested
    @DisplayName("Testes editar produto")
    class UpdateTest {

        @Test
        @DisplayName("Deve lançar exceção ao editar produto inexistente")
        void deveLancarExcecaoAoEditarProdutoInexistente() {
            // Given
            Produto pedido = new Produto();
            pedido.setNome("Pizza Calabresa");

            // When & Then
            Mockito.when(produtoRepository.findById(99)).thenReturn(Optional.empty());

            Assertions.assertThrows(
                    ProductNotFoundException.class,
                    () -> produtoService.update(99, pedido, 1)
            );

            Mockito.verify(produtoRepository, Mockito.never()).save(Mockito.any());
        }

        @Test
        @DisplayName("Deve auditar como desativação quando só o ativo muda")
        void deveAuditarDesativacaoQuandoSoAtivoMuda() {
            // Given
            Usuario usuario = new Usuario();
            usuario.setId(1);
            Produto existente = criarProduto("Pizza Calabresa", true);
            Produto pedido = criarProduto("Pizza Calabresa", false);

            // When
            Mockito.when(produtoRepository.findById(1)).thenReturn(Optional.of(existente));
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(produtoRepository.save(pedido)).thenReturn(pedido);

            Produto resultado = produtoService.update(1, pedido, 1);

            // Then
            Assertions.assertFalse(resultado.getAtivo());
            Mockito.verify(auditoriaService).registrar(
                    Mockito.eq(CategoriaAuditoriaEnum.CADASTRO_PRODUTO),
                    Mockito.eq(AcaoAuditoriaEnum.DESATIVAR),
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(),
                    Mockito.any(), Mockito.eq("ativo"), Mockito.any(OrigemAuditoriaEnum.class)
            );
        }

        @Test
        @DisplayName("Deve auditar como atualização quando o nome muda")
        void deveAuditarAtualizacaoQuandoNomeMuda() {
            // Given
            Usuario usuario = new Usuario();
            usuario.setId(1);
            Produto existente = criarProduto("Pizza Calabresa", true);
            Produto pedido = criarProduto("Pizza Calabresa Especial", true);

            // When
            Mockito.when(produtoRepository.findById(1)).thenReturn(Optional.of(existente));
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(produtoRepository.save(pedido)).thenReturn(pedido);

            Produto resultado = produtoService.update(1, pedido, 1);

            // Then
            Assertions.assertEquals("Pizza Calabresa Especial", resultado.getNome());
            Assertions.assertEquals(usuario, resultado.getUpdatedBy());
            Mockito.verify(auditoriaService).registrar(
                    Mockito.eq(CategoriaAuditoriaEnum.CADASTRO_PRODUTO),
                    Mockito.eq(AcaoAuditoriaEnum.ATUALIZAR),
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(),
                    Mockito.any(), Mockito.eq("nome"), Mockito.any(OrigemAuditoriaEnum.class)
            );
        }
    }

    private Produto criarProduto(String nome, Boolean ativo) {
        Produto produto = new Produto();
        produto.setNome(nome);
        produto.setAtivo(ativo);
        return produto;
    }
}

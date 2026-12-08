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
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.dto.importacao.ConsumoPersonalizacaoRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ConsumoVariacaoRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoConfirmacaoRequestDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoLinhaResponseDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoResultadoResponseDto;
import school.sptech.wmw_projeto_pi.dto.importacao.ImportacaoSelecaoRequestDto;
import school.sptech.wmw_projeto_pi.dto.interno.ComponenteConsumoDto;
import school.sptech.wmw_projeto_pi.entity.Importacao;
import school.sptech.wmw_projeto_pi.entity.ImportacaoLinha;
import school.sptech.wmw_projeto_pi.entity.ImportacaoLinhaConsumo;
import school.sptech.wmw_projeto_pi.entity.Insumo;
import school.sptech.wmw_projeto_pi.entity.Produto;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.StatusImportacaoEnum;
import school.sptech.wmw_projeto_pi.enums.StatusImportacaoLinhaEnum;
import school.sptech.wmw_projeto_pi.enums.UnidadeMedidaEnum;
import school.sptech.wmw_projeto_pi.repository.ImportacaoLinhaConsumoRepository;
import school.sptech.wmw_projeto_pi.repository.ImportacaoLinhaRepository;
import school.sptech.wmw_projeto_pi.repository.ImportacaoRepository;
import school.sptech.wmw_projeto_pi.repository.ProdutoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class ProcessamentoConsumoServiceTest {

    @Mock
    private ImportacaoRepository importacaoRepository;
    @Mock
    private ImportacaoLinhaRepository importacaoLinhaRepository;
    @Mock
    private ImportacaoLinhaConsumoRepository importacaoLinhaConsumoRepository;
    @Mock
    private ProdutoRepository produtoRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private ConsumoService consumoService;
    @Mock
    private EstoqueService estoqueService;
    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private ProcessamentoConsumoService processamentoConsumoService;

    @Nested
    @DisplayName("Testes confirmar linha")
    class ConfirmarLinhaTest {

        @Test
        @DisplayName("Deve confirmar a linha e descontar cada ingrediente")
        void deveConfirmarLinhaEDescontarCadaIngrediente() {
            // Given
            Importacao registro = criarRegistro(StatusImportacaoEnum.PROCESSANDO);
            ImportacaoLinha linha = criarLinha(10L, registro, StatusImportacaoLinhaEnum.PENDENTE);
            ImportacaoLinhaConsumo molho = criarConsumo(1L, linha, criarInsumo(1, "Molho"), "200.000");
            ImportacaoLinhaConsumo mussarela = criarConsumo(2L, linha, criarInsumo(2, "Mussarela"), "400.000");

            // When
            Mockito.when(importacaoLinhaRepository.findById(10L)).thenReturn(Optional.of(linha));
            Mockito.when(importacaoLinhaConsumoRepository.findByLinhaIdOrderByInsumoIdAsc(10L))
                    .thenReturn(List.of(molho, mussarela));

            processamentoConsumoService.confirmarLinha(1L, 10L, 1);

            // Then
            Mockito.verify(estoqueService).registrarSaidaPorConsumo(molho, 1);
            Mockito.verify(estoqueService).registrarSaidaPorConsumo(mussarela, 1);
            Assertions.assertEquals(StatusImportacaoLinhaEnum.PROCESSADA, linha.getStatus());
            Assertions.assertNotNull(linha.getProcessadoEm());
            Mockito.verify(importacaoLinhaRepository).save(linha);
        }

        @Test
        @DisplayName("Não deve processar linha que pertence a outro registro")
        void naoDeveProcessarLinhaDeOutroRegistro() {
            // Given
            Importacao registro = criarRegistro(StatusImportacaoEnum.PROCESSANDO);
            ImportacaoLinha linha = criarLinha(10L, registro, StatusImportacaoLinhaEnum.PENDENTE);

            // When & Then
            Mockito.when(importacaoLinhaRepository.findById(10L)).thenReturn(Optional.of(linha));

            // A linha 10 é do registro 1, mas a chamada informa o registro 2
            ResponseStatusException exception = Assertions.assertThrows(
                    ResponseStatusException.class,
                    () -> processamentoConsumoService.confirmarLinha(2L, 10L, 1)
            );

            Assertions.assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
            Mockito.verifyNoInteractions(estoqueService);
        }

        @Test
        @DisplayName("Não deve descontar de novo uma linha já processada")
        void naoDeveDescontarNovamenteLinhaJaProcessada() {
            // Given
            Importacao registro = criarRegistro(StatusImportacaoEnum.PROCESSANDO);
            ImportacaoLinha linha = criarLinha(10L, registro, StatusImportacaoLinhaEnum.PROCESSADA);

            // When
            Mockito.when(importacaoLinhaRepository.findById(10L)).thenReturn(Optional.of(linha));

            ImportacaoResultadoResponseDto resultado = processamentoConsumoService.confirmarLinha(1L, 10L, 1);

            // Then
            Assertions.assertTrue(resultado.isJaProcessada());
            Mockito.verifyNoInteractions(estoqueService);
        }

        @Test
        @DisplayName("Deve lançar conflito quando o produto foi desativado depois da prévia")
        void deveLancarConflitoQuandoProdutoFoiDesativado() {
            // Given
            Importacao registro = criarRegistro(StatusImportacaoEnum.PROCESSANDO);
            ImportacaoLinha linha = criarLinha(10L, registro, StatusImportacaoLinhaEnum.PENDENTE);
            linha.getProduto().setAtivo(false);

            // When & Then
            Mockito.when(importacaoLinhaRepository.findById(10L)).thenReturn(Optional.of(linha));

            ResponseStatusException exception = Assertions.assertThrows(
                    ResponseStatusException.class,
                    () -> processamentoConsumoService.confirmarLinha(1L, 10L, 1)
            );

            Assertions.assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
            Mockito.verifyNoInteractions(estoqueService);
        }
    }

    @Nested
    @DisplayName("Testes personalizar linha")
    class PersonalizarTest {

        @Test
        @DisplayName("Deve recalcular o consumo da linha da prévia")
        void devePersonalizarLinhaDaPrevia() {
            // Given
            Usuario usuario = new Usuario();
            usuario.setId(1);

            Importacao registro = criarRegistro(StatusImportacaoEnum.PREVIA);
            ImportacaoLinha linha = criarLinha(10L, registro, StatusImportacaoLinhaEnum.PENDENTE);
            Insumo mussarela = criarInsumo(2, "Mussarela");

            List<ImportacaoLinhaConsumo> consumoAntigo =
                    List.of(criarConsumo(1L, linha, mussarela, "400.000"));
            List<ImportacaoLinhaConsumo> consumoNovo =
                    List.of(criarConsumo(2L, linha, mussarela, "700.000"));

            List<ConsumoVariacaoRequestDto> variacoes = List.of(new ConsumoVariacaoRequestDto());
            ConsumoPersonalizacaoRequestDto pedido = new ConsumoPersonalizacaoRequestDto();
            pedido.setVariacoes(variacoes);

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(importacaoRepository.findById(1L)).thenReturn(Optional.of(registro));
            Mockito.when(importacaoLinhaRepository.findById(10L)).thenReturn(Optional.of(linha));
            Mockito.when(consumoService.calcularPersonalizado(linha.getProduto(), 2, variacoes))
                    .thenReturn(List.of(new ComponenteConsumoDto(mussarela, new BigDecimal("700.000"))));
            Mockito.when(importacaoLinhaConsumoRepository.findByLinhaIdOrderByInsumoIdAsc(10L))
                    .thenReturn(consumoAntigo, consumoNovo);

            ImportacaoLinhaResponseDto resultado = processamentoConsumoService.personalizar(1L, 10L, pedido, 1);

            // Then
            Mockito.verify(importacaoLinhaConsumoRepository).deleteAll(consumoAntigo);
            Assertions.assertEquals(1, resultado.getConsumo().size());
            Assertions.assertEquals(new BigDecimal("700.000"), resultado.getConsumo().get(0).getPrevisto());
        }

        @Test
        @DisplayName("Deve lançar conflito ao personalizar registro que já saiu da prévia")
        void deveLancarConflitoAoPersonalizarRegistroForaDaPrevia() {
            // Given
            Usuario usuario = new Usuario();
            usuario.setId(1);
            Importacao registro = criarRegistro(StatusImportacaoEnum.CONCLUIDO);
            ConsumoPersonalizacaoRequestDto pedido = new ConsumoPersonalizacaoRequestDto();

            // When & Then
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(importacaoRepository.findById(1L)).thenReturn(Optional.of(registro));

            ResponseStatusException exception = Assertions.assertThrows(
                    ResponseStatusException.class,
                    () -> processamentoConsumoService.personalizar(1L, 10L, pedido, 1)
            );

            Assertions.assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
            Mockito.verifyNoInteractions(consumoService);
            Mockito.verifyNoInteractions(importacaoLinhaConsumoRepository);
        }
    }

    @Nested
    @DisplayName("Testes iniciar confirmação")
    class IniciarConfirmacaoTest {

        @Test
        @DisplayName("Deve rejeitar confirmação que não inclui todas as linhas válidas")
        void deveRejeitarConfirmacaoSemTodasAsLinhasValidas() {
            // Given
            Usuario usuario = new Usuario();
            usuario.setId(1);

            Importacao registro = criarRegistro(StatusImportacaoEnum.PREVIA);
            ImportacaoLinha linha10 = criarLinha(10L, registro, StatusImportacaoLinhaEnum.PENDENTE);
            ImportacaoLinha linha11 = criarLinha(11L, registro, StatusImportacaoLinhaEnum.PENDENTE);

            ImportacaoConfirmacaoRequestDto pedido = new ImportacaoConfirmacaoRequestDto();
            pedido.setLinhas(List.of(new ImportacaoSelecaoRequestDto(10L)));

            // When & Then
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(importacaoRepository.findById(1L)).thenReturn(Optional.of(registro));
            Mockito.when(importacaoLinhaRepository.findByImportacaoIdOrderByNumeroLinhaAsc(1L))
                    .thenReturn(List.of(linha10, linha11));

            ResponseStatusException exception = Assertions.assertThrows(
                    ResponseStatusException.class,
                    () -> processamentoConsumoService.iniciarConfirmacao(1L, pedido, 1)
            );

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
            Assertions.assertEquals(StatusImportacaoEnum.PREVIA, registro.getStatus());
            Mockito.verify(importacaoRepository, Mockito.never()).save(Mockito.any());
        }
    }

    @Nested
    @DisplayName("Testes concluir registro")
    class ConcluirRegistroTest {

        @Test
        @DisplayName("Deve concluir o registro e auditar a confirmação")
        void deveConcluirRegistroEAuditarConfirmacao() {
            // Given
            Importacao registro = criarRegistro(StatusImportacaoEnum.PROCESSANDO);

            // When
            Mockito.when(importacaoRepository.findById(1L)).thenReturn(Optional.of(registro));
            Mockito.when(importacaoLinhaRepository.countByImportacaoIdAndStatus(1L, StatusImportacaoLinhaEnum.PENDENTE))
                    .thenReturn(0L);
            Mockito.when(importacaoLinhaRepository.countByImportacaoIdAndStatus(1L, StatusImportacaoLinhaEnum.PROCESSADA))
                    .thenReturn(2L);
            Mockito.when(importacaoLinhaRepository.countByImportacaoIdAndStatus(1L, StatusImportacaoLinhaEnum.INVALIDA))
                    .thenReturn(0L);

            processamentoConsumoService.concluirRegistro(1L);

            // Then
            Assertions.assertEquals(StatusImportacaoEnum.CONCLUIDO, registro.getStatus());
            Mockito.verify(importacaoRepository).save(registro);
            Mockito.verify(auditoriaService).registrar(
                    Mockito.eq(CategoriaAuditoriaEnum.IMPORTACAO),
                    Mockito.eq(AcaoAuditoriaEnum.CONFIRMAR),
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(),
                    Mockito.any(), Mockito.any(), Mockito.any(OrigemAuditoriaEnum.class)
            );
        }
    }

    @Nested
    @DisplayName("Testes preparar linha do TXT")
    class PrepararLinhaTxtTest {

        @Test
        @DisplayName("Deve invalidar a linha quando o nome não corresponde ao produto")
        void deveInvalidarLinhaQuandoNomeNaoCorrespondeAoProduto() {
            // Given
            Produto produto = criarProduto();
            ImportacaoLinha linha = new ImportacaoLinha();

            // When
            Mockito.when(produtoRepository.findById(1)).thenReturn(Optional.of(produto));

            processamentoConsumoService.prepararLinhaTxt(linha, 1, "Pizza Mussarela", 2);

            // Then
            Assertions.assertEquals(StatusImportacaoLinhaEnum.INVALIDA, linha.getStatus());
            Assertions.assertEquals("LINHA_INVALIDA", linha.getErroCodigo());
            Mockito.verifyNoInteractions(consumoService);
        }
    }

    private Importacao criarRegistro(StatusImportacaoEnum status) {
        Importacao registro = new Importacao();
        registro.setId(1L);
        registro.setStatus(status);
        return registro;
    }

    private Produto criarProduto() {
        Produto produto = new Produto();
        produto.setId(1);
        produto.setNome("Pizza Calabresa");
        produto.setAtivo(true);
        return produto;
    }

    private ImportacaoLinha criarLinha(Long id, Importacao registro, StatusImportacaoLinhaEnum status) {
        ImportacaoLinha linha = new ImportacaoLinha();
        linha.setId(id);
        linha.setImportacao(registro);
        linha.setProduto(criarProduto());
        linha.setNomeAtual("Pizza Calabresa");
        linha.setQuantidadeAtual(2);
        linha.setStatus(status);
        return linha;
    }

    private Insumo criarInsumo(Integer id, String nome) {
        Insumo insumo = new Insumo();
        insumo.setId(id);
        insumo.setNome(nome);
        insumo.setUnidadeMedida(UnidadeMedidaEnum.GRAMA);
        insumo.setAtivo(true);
        return insumo;
    }

    private ImportacaoLinhaConsumo criarConsumo(Long id, ImportacaoLinha linha, Insumo insumo, String previsto) {
        ImportacaoLinhaConsumo consumo = new ImportacaoLinhaConsumo();
        consumo.setId(id);
        consumo.setLinha(linha);
        consumo.setInsumo(insumo);
        consumo.setQuantidadePrevista(new BigDecimal(previsto));
        return consumo;
    }
}

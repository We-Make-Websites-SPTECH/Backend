package school.sptech.wmw_projeto_pi.service;

import java.math.BigDecimal;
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
import school.sptech.wmw_projeto_pi.entity.ImportacaoLinhaConsumo;
import school.sptech.wmw_projeto_pi.entity.Insumo;
import school.sptech.wmw_projeto_pi.entity.MovimentacaoEstoque;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.MotivoMovimentacaoEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.TipoMovimentacaoEnum;
import school.sptech.wmw_projeto_pi.enums.UnidadeMedidaEnum;
import school.sptech.wmw_projeto_pi.exception.InsumoDesativadoException;
import school.sptech.wmw_projeto_pi.exception.SaldoInsumoInvalidoException;
import school.sptech.wmw_projeto_pi.repository.InsumoRepository;
import school.sptech.wmw_projeto_pi.repository.MovimentacaoEstoqueRepository;

@ExtendWith(MockitoExtension.class)
class MovimentacaoEstoqueServiceTest {

    @Mock
    private InsumoRepository insumoRepository;
    @Mock
    private MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;
    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private MovimentacaoEstoqueService movimentacaoEstoqueService;

    @Nested
    @DisplayName("Testes registrar movimentação")
    class RegistrarTest {

        @Test
        @DisplayName("Deve baixar o saldo e auditar a quebra")
        void deveBaixarSaldoEAuditarQuebra() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("500.000");

            // When
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(movimentacaoEstoqueRepository.save(Mockito.any(MovimentacaoEstoque.class)))
                    .thenAnswer(invocacao -> invocacao.getArgument(0));

            MovimentacaoEstoque resultado = movimentacaoEstoqueService.registrar(
                    10, usuario, new BigDecimal("-50.000"), MotivoMovimentacaoEnum.QUEBRA, null
            );

            // Then
            Assertions.assertEquals(new BigDecimal("450.000"), insumo.getQuantidadeAtual());
            Assertions.assertEquals(TipoMovimentacaoEnum.SAIDA, resultado.getTipo());
            Assertions.assertEquals(new BigDecimal("50.000"), resultado.getQuantidade());
            Assertions.assertEquals(MotivoMovimentacaoEnum.QUEBRA, resultado.getMotivo());
            Assertions.assertEquals(usuario, resultado.getUsuario());
            Assertions.assertEquals(insumo, resultado.getInsumo());
            Mockito.verify(auditoriaService).registrar(
                    Mockito.eq(CategoriaAuditoriaEnum.ESTOQUE),
                    Mockito.eq(AcaoAuditoriaEnum.QUEBRA),
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(),
                    Mockito.any(), Mockito.any(), Mockito.any(OrigemAuditoriaEnum.class)
            );
        }

        @Test
        @DisplayName("Deve somar ao saldo e auditar a entrada")
        void deveSomarAoSaldoEAuditarEntrada() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("500.000");

            // When
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(movimentacaoEstoqueRepository.save(Mockito.any(MovimentacaoEstoque.class)))
                    .thenAnswer(invocacao -> invocacao.getArgument(0));

            MovimentacaoEstoque resultado = movimentacaoEstoqueService.registrar(
                    10, usuario, new BigDecimal("200.000"), MotivoMovimentacaoEnum.COMPRA, null
            );

            // Then
            Assertions.assertEquals(new BigDecimal("700.000"), insumo.getQuantidadeAtual());
            Assertions.assertEquals(TipoMovimentacaoEnum.ENTRADA, resultado.getTipo());
            Assertions.assertEquals(new BigDecimal("200.000"), resultado.getQuantidade());
            Assertions.assertEquals(MotivoMovimentacaoEnum.COMPRA, resultado.getMotivo());
            Assertions.assertEquals(usuario, resultado.getUsuario());
            Assertions.assertEquals(insumo, resultado.getInsumo());
            Mockito.verify(auditoriaService).registrar(
                    Mockito.eq(CategoriaAuditoriaEnum.ESTOQUE),
                    Mockito.eq(AcaoAuditoriaEnum.ENTRADA),
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(),
                    Mockito.any(), Mockito.any(), Mockito.any(OrigemAuditoriaEnum.class)
            );
        }

        @Test
        @DisplayName("Deve baixar o saldo quando um produto é vendido, sem auditar")
        void deveBaixarSaldoNoConsumoDeProduto() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("500.000");

            ImportacaoLinhaConsumo consumo = new ImportacaoLinhaConsumo();
            consumo.setId(1L);
            consumo.setInsumo(insumo);

            // When
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(movimentacaoEstoqueRepository.save(Mockito.any(MovimentacaoEstoque.class)))
                    .thenAnswer(invocacao -> invocacao.getArgument(0));

            MovimentacaoEstoque resultado = movimentacaoEstoqueService.registrar(
                    10, usuario, new BigDecimal("-50.000"), MotivoMovimentacaoEnum.CONSUMO_PRODUTO, null, consumo
            );

            // Then
            Assertions.assertEquals(new BigDecimal("450.000"), insumo.getQuantidadeAtual());
            Assertions.assertEquals(TipoMovimentacaoEnum.SAIDA, resultado.getTipo());
            Assertions.assertEquals(MotivoMovimentacaoEnum.CONSUMO_PRODUTO, resultado.getMotivo());
            Assertions.assertEquals(new BigDecimal("50.000"), resultado.getQuantidade());
            // A venda não vai para o log de Auditoria, para não gerar um registro por ingrediente de cada pizza
            Mockito.verifyNoInteractions(auditoriaService);
        }

        @Test
        @DisplayName("Deve rejeitar movimentação que deixa o saldo negativo")
        void deveRejeitarSaldoResultanteNegativo() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("100.000");

            // When & Then
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));

            Assertions.assertThrows(
                    SaldoInsumoInvalidoException.class,
                    () -> movimentacaoEstoqueService.registrar(
                            10, usuario, new BigDecimal("-200.000"), MotivoMovimentacaoEnum.QUEBRA, null
                    )
            );

            Mockito.verify(movimentacaoEstoqueRepository, Mockito.never()).save(Mockito.any());
        }

        @Test
        @DisplayName("Deve rejeitar movimentação em insumo desativado")
        void deveRejeitarMovimentacaoEmInsumoDesativado() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("500.000");
            insumo.setAtivo(false);

            // When & Then
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));

            Assertions.assertThrows(
                    InsumoDesativadoException.class,
                    () -> movimentacaoEstoqueService.registrar(
                            10, usuario, new BigDecimal("-50.000"), MotivoMovimentacaoEnum.QUEBRA, null
                    )
            );
        }
    }

    @Nested
    @DisplayName("Testes registrar saldo inicial")
    class RegistrarSaldoInicialTest {

        @Test
        @DisplayName("Deve aceitar saldo inicial zero sem auditar")
        void deveAceitarSaldoInicialZero() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("0.000");

            // When
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(movimentacaoEstoqueRepository.existsByInsumoId(10)).thenReturn(false);
            Mockito.when(movimentacaoEstoqueRepository.save(Mockito.any(MovimentacaoEstoque.class)))
                    .thenAnswer(invocacao -> invocacao.getArgument(0));

            // Then
            Assertions.assertDoesNotThrow(
                    () -> movimentacaoEstoqueService.registrarSaldoInicial(10, usuario, new BigDecimal("0.000"))
            );

            Mockito.verify(movimentacaoEstoqueRepository).save(Mockito.any(MovimentacaoEstoque.class));
            Mockito.verifyNoInteractions(auditoriaService);
        }
    }

    private Usuario criarUsuario() {
        Usuario usuario = new Usuario();
        usuario.setId(1);
        usuario.setNome("Ana");
        usuario.setAtivo(true);
        return usuario;
    }

    private Insumo criarInsumo(String saldo) {
        Insumo insumo = new Insumo();
        insumo.setId(10);
        insumo.setNome("Mussarela");
        insumo.setUnidadeMedida(UnidadeMedidaEnum.GRAMA);
        insumo.setAtivo(true);
        insumo.setQuantidadeAtual(new BigDecimal(saldo));
        insumo.setPercentualPerda(0);
        return insumo;
    }
}

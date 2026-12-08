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
import school.sptech.wmw_projeto_pi.dto.estoque.MovimentacaoEstoqueResponseDto;
import school.sptech.wmw_projeto_pi.entity.ImportacaoLinhaConsumo;
import school.sptech.wmw_projeto_pi.entity.Insumo;
import school.sptech.wmw_projeto_pi.entity.MovimentacaoEstoque;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.MotivoMovimentacaoEnum;
import school.sptech.wmw_projeto_pi.exception.AjusteSemDiferencaException;
import school.sptech.wmw_projeto_pi.exception.EstoqueSemSaldoException;
import school.sptech.wmw_projeto_pi.repository.InsumoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class EstoqueServiceTest {

    @Mock
    private InsumoRepository insumoRepository;
    @Mock
    private MovimentacaoEstoqueService movimentacaoEstoqueService;
    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private EstoqueService estoqueService;

    @Nested
    @DisplayName("Testes registrar entrada")
    class RegistrarEntradaTest {

        @Test
        @DisplayName("Deve aplicar o percentual de perda na entrada")
        void deveAplicarPercentualDePerdaNaEntrada() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("0.000", 10);
            MovimentacaoEstoque movimentacao = criarMovimentacao(insumo, usuario);

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(movimentacaoEstoqueService.registrar(
                    10, usuario, new BigDecimal("900.000"), MotivoMovimentacaoEnum.COMPRA, null, null
            )).thenReturn(movimentacao);

            estoqueService.registrarEntrada(
                    10, new BigDecimal("1000.000"), MotivoMovimentacaoEnum.COMPRA, null, 1
            );

            // Then
            Mockito.verify(movimentacaoEstoqueService).registrar(
                    10, usuario, new BigDecimal("900.000"), MotivoMovimentacaoEnum.COMPRA, null, null
            );
        }
    }

    @Nested
    @DisplayName("Testes registrar saída")
    class RegistrarSaidaTest {

        @Test
        @DisplayName("Deve descontar a quantidade solicitada")
        void deveDescontarQuantidadeSolicitada() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("500.000", 0);
            MovimentacaoEstoque movimentacao = criarMovimentacao(insumo, usuario);

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(movimentacaoEstoqueService.registrar(
                    10, usuario, new BigDecimal("-200.000"), MotivoMovimentacaoEnum.QUEBRA, null, null
            )).thenReturn(movimentacao);

            MovimentacaoEstoqueResponseDto resposta = estoqueService.registrarSaida(
                    10, new BigDecimal("200.000"), MotivoMovimentacaoEnum.QUEBRA, null, 1
            );

            // Then
            Assertions.assertEquals(new BigDecimal("200.000"), resposta.getQuantidadeEfetivada());
            Assertions.assertNull(resposta.getAviso());
        }

        @Test
        @DisplayName("Deve descontar somente o saldo disponível quando a saída excede o estoque")
        void deveDescontarSomenteSaldoDisponivel() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("100.000", 0);
            MovimentacaoEstoque movimentacao = criarMovimentacao(insumo, usuario);

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(movimentacaoEstoqueService.registrar(
                    10, usuario, new BigDecimal("-100.000"), MotivoMovimentacaoEnum.QUEBRA, null, null
            )).thenReturn(movimentacao);

            MovimentacaoEstoqueResponseDto resposta = estoqueService.registrarSaida(
                    10, new BigDecimal("300.000"), MotivoMovimentacaoEnum.QUEBRA, null, 1
            );

            // Then
            Assertions.assertEquals(new BigDecimal("300.000"), resposta.getQuantidadeSolicitada());
            Assertions.assertEquals(new BigDecimal("100.000"), resposta.getQuantidadeEfetivada());
            Assertions.assertNotNull(resposta.getAviso());
        }

        @Test
        @DisplayName("Deve lançar exceção quando o insumo está sem saldo")
        void deveLancarExcecaoQuandoSaldoZerado() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("0.000", 0);

            // When & Then
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));

            Assertions.assertThrows(
                    EstoqueSemSaldoException.class,
                    () -> estoqueService.registrarSaida(
                            10, new BigDecimal("10.000"), MotivoMovimentacaoEnum.QUEBRA, null, 1
                    )
            );

            Mockito.verifyNoInteractions(movimentacaoEstoqueService);
        }
    }

    @Nested
    @DisplayName("Testes ajustar saldo")
    class AjustarSaldoTest {

        @Test
        @DisplayName("Deve registrar ajuste para baixo")
        void deveRegistrarAjusteParaBaixo() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("500.000", 0);
            MovimentacaoEstoque movimentacao = criarMovimentacao(insumo, usuario);

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(movimentacaoEstoqueService.registrar(
                    10, usuario, new BigDecimal("-200.000"), MotivoMovimentacaoEnum.AJUSTE, null, null
            )).thenReturn(movimentacao);

            estoqueService.ajustarSaldo(10, new BigDecimal("300.000"), null, 1);

            // Then
            Mockito.verify(movimentacaoEstoqueService).registrar(
                    10, usuario, new BigDecimal("-200.000"), MotivoMovimentacaoEnum.AJUSTE, null, null
            );
        }

        @Test
        @DisplayName("Deve lançar exceção quando o novo saldo é igual ao atual")
        void deveLancarExcecaoQuandoAjusteSemDiferenca() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("500.000", 0);

            // When & Then
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));

            Assertions.assertThrows(
                    AjusteSemDiferencaException.class,
                    () -> estoqueService.ajustarSaldo(10, new BigDecimal("500.000"), null, 1)
            );
        }
    }

    @Nested
    @DisplayName("Testes registrar saída por consumo")
    class RegistrarSaidaPorConsumoTest {

        @Test
        @DisplayName("Deve descontar o consumo previsto quando há saldo suficiente")
        void deveDescontarConsumoPrevistoComSaldoSuficiente() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("500.000", 0);
            ImportacaoLinhaConsumo consumo = criarConsumo(insumo, "200.000");
            MovimentacaoEstoque movimentacao = criarMovimentacao(insumo, usuario);

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(movimentacaoEstoqueService.registrar(
                    10, usuario, new BigDecimal("-200.000"), MotivoMovimentacaoEnum.CONSUMO_PRODUTO, null, consumo
            )).thenReturn(movimentacao);

            estoqueService.registrarSaidaPorConsumo(consumo, 1);

            // Then
            Assertions.assertEquals(new BigDecimal("200.000"), consumo.getQuantidadeEfetivada());
            Assertions.assertNull(consumo.getAviso());
        }

        @Test
        @DisplayName("Deve descontar parcialmente quando o estoque é insuficiente")
        void deveDescontarParcialmenteQuandoEstoqueInsuficiente() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("200.000", 0);
            ImportacaoLinhaConsumo consumo = criarConsumo(insumo, "500.000");
            MovimentacaoEstoque movimentacao = criarMovimentacao(insumo, usuario);

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(movimentacaoEstoqueService.registrar(
                    10, usuario, new BigDecimal("-200.000"), MotivoMovimentacaoEnum.CONSUMO_PRODUTO, null, consumo
            )).thenReturn(movimentacao);

            estoqueService.registrarSaidaPorConsumo(consumo, 1);

            // Then
            Assertions.assertEquals(new BigDecimal("200.000"), consumo.getQuantidadeEfetivada());
            Assertions.assertNotNull(consumo.getAviso());
        }
    }

    private Usuario criarUsuario() {
        Usuario usuario = new Usuario();
        usuario.setId(1);
        usuario.setNome("Ana");
        usuario.setAtivo(true);
        return usuario;
    }

    private Insumo criarInsumo(String saldo, Integer percentualPerda) {
        Insumo insumo = new Insumo();
        insumo.setId(10);
        insumo.setNome("Mussarela");
        insumo.setAtivo(true);
        insumo.setQuantidadeAtual(new BigDecimal(saldo));
        insumo.setPercentualPerda(percentualPerda);
        return insumo;
    }

    private MovimentacaoEstoque criarMovimentacao(Insumo insumo, Usuario usuario) {
        MovimentacaoEstoque movimentacao = new MovimentacaoEstoque();
        movimentacao.setId(1L);
        movimentacao.setInsumo(insumo);
        movimentacao.setUsuario(usuario);
        return movimentacao;
    }

    private ImportacaoLinhaConsumo criarConsumo(Insumo insumo, String quantidadePrevista) {
        ImportacaoLinhaConsumo consumo = new ImportacaoLinhaConsumo();
        consumo.setId(1L);
        consumo.setInsumo(insumo);
        consumo.setQuantidadePrevista(new BigDecimal(quantidadePrevista));
        return consumo;
    }
}

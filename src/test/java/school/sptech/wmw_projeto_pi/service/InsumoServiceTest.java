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
import org.springframework.dao.DataIntegrityViolationException;
import school.sptech.wmw_projeto_pi.entity.Insumo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.UnidadeMedidaEnum;
import school.sptech.wmw_projeto_pi.exception.AlteracaoUnidadeComMovimentacaoException;
import school.sptech.wmw_projeto_pi.exception.DadosInsumoConflitantesException;
import school.sptech.wmw_projeto_pi.exception.InsumoDesativadoException;
import school.sptech.wmw_projeto_pi.repository.InsumoRepository;
import school.sptech.wmw_projeto_pi.repository.MovimentacaoEstoqueRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class InsumoServiceTest {

    @Mock
    private InsumoRepository insumoRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;
    @Mock
    private MovimentacaoEstoqueService movimentacaoEstoqueService;
    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private InsumoService insumoService;

    @Nested
    @DisplayName("Testes cadastrar insumo")
    class CreateTest {

        @Test
        @DisplayName("Deve cadastrar o insumo com saldo inicial já descontando a perda")
        void deveCadastrarComSaldoInicialDescontandoPerda() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo(" Mussarela ", UnidadeMedidaEnum.GRAMA, 10);
            insumo.setQuantidadeAtual(new BigDecimal("1000.000"));

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));

            Insumo resultado = insumoService.create(insumo, 1);

            // Then
            // 1000 com 10% de perda vira 900
            Mockito.verify(movimentacaoEstoqueService).registrarSaldoInicial(10, usuario, new BigDecimal("900.000"));
            Assertions.assertEquals("Mussarela", resultado.getNome());
            Assertions.assertTrue(resultado.getAtivo());
        }

        @Test
        @DisplayName("Deve lançar conflito quando já existe insumo com o mesmo nome")
        void deveLancarConflitoQuandoNomeDuplicado() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("Mussarela", UnidadeMedidaEnum.GRAMA, 10);
            insumo.setQuantidadeAtual(new BigDecimal("1000.000"));

            // When & Then
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.saveAndFlush(insumo))
                    .thenThrow(new DataIntegrityViolationException("Nome duplicado"));

            Assertions.assertThrows(
                    DadosInsumoConflitantesException.class,
                    () -> insumoService.create(insumo, 1)
            );

            Mockito.verifyNoInteractions(movimentacaoEstoqueService);
        }
    }

    @Nested
    @DisplayName("Testes editar insumo")
    class UpdateTest {

        @Test
        @DisplayName("Deve editar o nome e o percentual de perda")
        void deveEditarNomeEPercentualDePerda() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo existente = criarInsumo("Mussarela", UnidadeMedidaEnum.GRAMA, 10);
            Insumo pedido = criarInsumo(" Mussarela Búfala ", UnidadeMedidaEnum.GRAMA, 15);

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(existente));

            Insumo resultado = insumoService.update(10, pedido, 1);

            // Then
            Assertions.assertEquals("Mussarela Búfala", resultado.getNome());
            Assertions.assertEquals(15, resultado.getPercentualPerda());
            Mockito.verify(auditoriaService).registrar(
                    Mockito.eq(CategoriaAuditoriaEnum.CADASTRO_INSUMO),
                    Mockito.eq(AcaoAuditoriaEnum.ATUALIZAR),
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(),
                    Mockito.any(), Mockito.eq("nome,percentual_perda"), Mockito.any(OrigemAuditoriaEnum.class)
            );
        }

        @Test
        @DisplayName("Deve bloquear a troca de unidade quando o insumo já tem movimentação")
        void deveBloquearTrocaDeUnidadeComMovimentacao() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo existente = criarInsumo("Mussarela", UnidadeMedidaEnum.GRAMA, 10);
            Insumo pedido = criarInsumo("Mussarela", UnidadeMedidaEnum.UNIDADE, 10);

            // When & Then
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(existente));
            Mockito.when(movimentacaoEstoqueRepository.existsByInsumoIdAndQuantidadeGreaterThan(10, BigDecimal.ZERO))
                    .thenReturn(true);

            Assertions.assertThrows(
                    AlteracaoUnidadeComMovimentacaoException.class,
                    () -> insumoService.update(10, pedido, 1)
            );

            Mockito.verify(insumoRepository, Mockito.never()).saveAndFlush(Mockito.any());
        }

        @Test
        @DisplayName("Deve lançar exceção ao editar insumo desativado")
        void deveLancarExcecaoAoEditarInsumoDesativado() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo existente = criarInsumo("Mussarela", UnidadeMedidaEnum.GRAMA, 10);
            existente.setAtivo(false);
            Insumo pedido = criarInsumo("Mussarela Búfala", UnidadeMedidaEnum.GRAMA, 10);

            // When & Then
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(existente));

            Assertions.assertThrows(
                    InsumoDesativadoException.class,
                    () -> insumoService.update(10, pedido, 1)
            );

            Mockito.verify(insumoRepository, Mockito.never()).saveAndFlush(Mockito.any());
            Mockito.verifyNoInteractions(auditoriaService);
        }
    }

    @Nested
    @DisplayName("Testes desativar insumo")
    class DesativarTest {

        @Test
        @DisplayName("Deve desativar o insumo e auditar a desativação")
        void deveDesativarInsumoEAuditar() {
            // Given
            Usuario usuario = criarUsuario();
            Insumo insumo = criarInsumo("Mussarela", UnidadeMedidaEnum.GRAMA, 10);

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
            Mockito.when(insumoRepository.findInsumoById(10)).thenReturn(Optional.of(insumo));

            insumoService.desativar(10, 1);

            // Then
            Assertions.assertFalse(insumo.getAtivo());
            Assertions.assertEquals(usuario, insumo.getUpdatedBy());
            Mockito.verify(insumoRepository).save(insumo);
            Mockito.verify(auditoriaService).registrar(
                    Mockito.eq(CategoriaAuditoriaEnum.CADASTRO_INSUMO),
                    Mockito.eq(AcaoAuditoriaEnum.DESATIVAR),
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(),
                    Mockito.any(), Mockito.any(), Mockito.any(OrigemAuditoriaEnum.class)
            );
        }
    }

    private Usuario criarUsuario() {
        Usuario usuario = new Usuario();
        usuario.setId(1);
        usuario.setNome("Ana");
        usuario.setAtivo(true);
        return usuario;
    }

    private Insumo criarInsumo(String nome, UnidadeMedidaEnum unidade, Integer perda) {
        Insumo insumo = new Insumo();
        insumo.setId(10);
        insumo.setNome(nome);
        insumo.setUnidadeMedida(unidade);
        insumo.setPercentualPerda(perda);
        insumo.setAtivo(true);
        return insumo;
    }
}

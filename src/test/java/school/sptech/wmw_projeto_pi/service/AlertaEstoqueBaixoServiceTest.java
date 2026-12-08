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
import school.sptech.wmw_projeto_pi.dto.alerta.AlertaRequestDto;
import school.sptech.wmw_projeto_pi.entity.AlertaEstoqueBaixo;
import school.sptech.wmw_projeto_pi.entity.Cargo;
import school.sptech.wmw_projeto_pi.entity.Insumo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.entity.UsuarioCargo;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.repository.AlertaEstoqueBaixoRepository;
import school.sptech.wmw_projeto_pi.repository.InsumoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioCargoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

@ExtendWith(MockitoExtension.class)
class AlertaEstoqueBaixoServiceTest {

    @Mock
    private AlertaEstoqueBaixoRepository alertaEstoqueBaixoRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private UsuarioCargoRepository usuarioCargoRepository;
    @Mock
    private InsumoRepository insumoRepository;
    @Mock
    private AuditoriaService auditoriaService;

    @InjectMocks
    private AlertaEstoqueBaixoService alertaEstoqueBaixoService;

    @Nested
    @DisplayName("Testes configurar limite")
    class ConfigurarLimiteTest {

        @Test
        @DisplayName("Deve criar o limite quando ainda não existe alerta")
        void deveCriarLimiteQuandoNaoExiste() {
            // Given
            Insumo insumo = criarInsumo(10, "500.000");
            AlertaRequestDto pedido = new AlertaRequestDto();
            pedido.setQuantidadeMinima(new BigDecimal("100.000"));

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(criarUsuario()));
            Mockito.when(insumoRepository.findById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(usuarioCargoRepository.findByUsuarioId(1))
                    .thenReturn(List.of(criarUsuarioCargo(new Cargo(2, "Funcionário", "Equipe"))));
            Mockito.when(alertaEstoqueBaixoRepository.findByCargoIdAndInsumoId(2, 10)).thenReturn(Optional.empty());
            Mockito.when(alertaEstoqueBaixoRepository.save(Mockito.any(AlertaEstoqueBaixo.class)))
                    .thenAnswer(invocacao -> invocacao.getArgument(0));

            AlertaEstoqueBaixo resultado = alertaEstoqueBaixoService.configurarLimite(1, 10, pedido);

            // Then
            Assertions.assertEquals(new BigDecimal("100.000"), resultado.getQuantidadeMinima());
            Assertions.assertTrue(resultado.getAtivo());
            Assertions.assertEquals(2, resultado.getCargo().getId());
            Mockito.verify(auditoriaService).registrar(
                    Mockito.eq(CategoriaAuditoriaEnum.ALERTAS),
                    Mockito.eq(AcaoAuditoriaEnum.CRIAR),
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(),
                    Mockito.any(), Mockito.any(), Mockito.any(OrigemAuditoriaEnum.class)
            );
        }

        @Test
        @DisplayName("Deve exigir o cargo quando o usuário tem mais de um")
        void deveExigirCargoQuandoUsuarioTemMaisDeUm() {
            // Given
            Insumo insumo = criarInsumo(10, "500.000");
            AlertaRequestDto pedido = new AlertaRequestDto();
            pedido.setQuantidadeMinima(new BigDecimal("100.000"));

            // When & Then
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(criarUsuario()));
            Mockito.when(insumoRepository.findById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(usuarioCargoRepository.findByUsuarioId(1)).thenReturn(List.of(
                    criarUsuarioCargo(new Cargo(1, "Administrador", "Gestão")),
                    criarUsuarioCargo(new Cargo(2, "Funcionário", "Equipe"))
            ));

            ResponseStatusException exception = Assertions.assertThrows(
                    ResponseStatusException.class,
                    () -> alertaEstoqueBaixoService.configurarLimite(1, 10, pedido)
            );

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
            Mockito.verify(alertaEstoqueBaixoRepository, Mockito.never()).save(Mockito.any());
        }

        @Test
        @DisplayName("Deve alterar o limite existente e auditar a atualização")
        void deveAlterarLimiteExistente() {
            // Given
            Cargo cargo = new Cargo(2, "Funcionário", "Equipe");
            Insumo insumo = criarInsumo(10, "500.000");
            AlertaEstoqueBaixo existente = criarAlerta(cargo, insumo);
            AlertaRequestDto pedido = new AlertaRequestDto();
            pedido.setQuantidadeMinima(new BigDecimal("150.000"));

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(criarUsuario()));
            Mockito.when(insumoRepository.findById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(usuarioCargoRepository.findByUsuarioId(1)).thenReturn(List.of(criarUsuarioCargo(cargo)));
            Mockito.when(alertaEstoqueBaixoRepository.findByCargoIdAndInsumoId(2, 10)).thenReturn(Optional.of(existente));
            Mockito.when(alertaEstoqueBaixoRepository.save(existente)).thenReturn(existente);

            AlertaEstoqueBaixo resultado = alertaEstoqueBaixoService.configurarLimite(1, 10, pedido);

            // Then
            Assertions.assertEquals(new BigDecimal("150.000"), resultado.getQuantidadeMinima());
            Mockito.verify(auditoriaService).registrar(
                    Mockito.eq(CategoriaAuditoriaEnum.ALERTAS),
                    Mockito.eq(AcaoAuditoriaEnum.ATUALIZAR),
                    Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any(),
                    Mockito.any(), Mockito.eq("quantidade_minima"), Mockito.any(OrigemAuditoriaEnum.class)
            );
        }

        @Test
        @DisplayName("Não deve auditar quando o limite informado é igual ao atual")
        void naoDeveAuditarQuandoLimiteNaoMuda() {
            // Given
            Cargo cargo = new Cargo(2, "Funcionário", "Equipe");
            Insumo insumo = criarInsumo(10, "500.000");
            AlertaEstoqueBaixo existente = criarAlerta(cargo, insumo);
            AlertaRequestDto pedido = new AlertaRequestDto();
            pedido.setQuantidadeMinima(new BigDecimal("100.000"));

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(criarUsuario()));
            Mockito.when(insumoRepository.findById(10)).thenReturn(Optional.of(insumo));
            Mockito.when(usuarioCargoRepository.findByUsuarioId(1)).thenReturn(List.of(criarUsuarioCargo(cargo)));
            Mockito.when(alertaEstoqueBaixoRepository.findByCargoIdAndInsumoId(2, 10)).thenReturn(Optional.of(existente));
            Mockito.when(alertaEstoqueBaixoRepository.save(existente)).thenReturn(existente);

            alertaEstoqueBaixoService.configurarLimite(1, 10, pedido);

            // Then
            Mockito.verify(alertaEstoqueBaixoRepository).save(existente);
            Mockito.verifyNoInteractions(auditoriaService);
        }
    }

    @Nested
    @DisplayName("Testes listar alertas")
    class ListarAlertasTest {

        @Test
        @DisplayName("Deve listar somente os alertas abaixo do limite")
        void deveListarSomenteAlertasAbaixoDoLimite() {
            // Given
            Cargo cargo = new Cargo(2, "Funcionário", "Equipe");
            AlertaEstoqueBaixo alertaBaixo = criarAlerta(cargo, criarInsumo(10, "50.000"));
            AlertaEstoqueBaixo alertaOk = criarAlerta(cargo, criarInsumo(11, "500.000"));

            // When
            Mockito.when(usuarioRepository.findById(1)).thenReturn(Optional.of(criarUsuario()));
            Mockito.when(usuarioCargoRepository.findByUsuarioId(1)).thenReturn(List.of(criarUsuarioCargo(cargo)));
            Mockito.when(alertaEstoqueBaixoRepository.findByCargoIdIn(List.of(2)))
                    .thenReturn(List.of(alertaBaixo, alertaOk));

            List<AlertaEstoqueBaixo> alertas = alertaEstoqueBaixoService.listarAlertas(1, true);

            // Then
            Assertions.assertEquals(1, alertas.size());
            Assertions.assertEquals(10, alertas.get(0).getInsumo().getId());
        }
    }

    private Usuario criarUsuario() {
        Usuario usuario = new Usuario();
        usuario.setId(1);
        usuario.setNome("Ana");
        usuario.setAtivo(true);
        return usuario;
    }

    private Insumo criarInsumo(Integer id, String saldo) {
        Insumo insumo = new Insumo();
        insumo.setId(id);
        insumo.setNome("Insumo " + id);
        insumo.setQuantidadeAtual(new BigDecimal(saldo));
        insumo.setAtivo(true);
        return insumo;
    }

    private UsuarioCargo criarUsuarioCargo(Cargo cargo) {
        UsuarioCargo usuarioCargo = new UsuarioCargo();
        usuarioCargo.setCargo(cargo);
        return usuarioCargo;
    }

    private AlertaEstoqueBaixo criarAlerta(Cargo cargo, Insumo insumo) {
        AlertaEstoqueBaixo alerta = new AlertaEstoqueBaixo();
        alerta.setCargo(cargo);
        alerta.setInsumo(insumo);
        alerta.setQuantidadeMinima(new BigDecimal("100.000"));
        alerta.setAtivo(true);
        return alerta;
    }
}

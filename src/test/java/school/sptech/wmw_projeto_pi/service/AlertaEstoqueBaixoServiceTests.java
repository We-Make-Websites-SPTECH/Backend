package school.sptech.wmw_projeto_pi.service;

import org.junit.jupiter.api.Test;
import school.sptech.wmw_projeto_pi.dto.alerta.AlertaRequestDto;
import school.sptech.wmw_projeto_pi.entity.AlertaEstoqueBaixo;
import school.sptech.wmw_projeto_pi.entity.Cargo;
import school.sptech.wmw_projeto_pi.entity.Insumo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.entity.UsuarioCargo;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.UnidadeMedidaEnum;
import school.sptech.wmw_projeto_pi.repository.AlertaEstoqueBaixoRepository;
import school.sptech.wmw_projeto_pi.repository.InsumoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioCargoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AlertaEstoqueBaixoServiceTests {

    private final AlertaEstoqueBaixoRepository alertaRepository = mock(AlertaEstoqueBaixoRepository.class);
    private final UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
    private final UsuarioCargoRepository usuarioCargoRepository = mock(UsuarioCargoRepository.class);
    private final InsumoRepository insumoRepository = mock(InsumoRepository.class);
    private final AuditoriaService auditoriaService = mock(AuditoriaService.class);

    private final AlertaEstoqueBaixoService service = new AlertaEstoqueBaixoService(
            alertaRepository,
            usuarioRepository,
            usuarioCargoRepository,
            insumoRepository,
            auditoriaService
    );

    @Test
    void deveAuditarCriacaoDeAlerta() {
        Cargo cargo = cargo(1, "Gerente");
        Insumo insumo = insumo(5, "Mussarela");
        prepararUsuarioComCargo(cargo);

        when(insumoRepository.findById(5)).thenReturn(Optional.of(insumo));
        when(alertaRepository.findByCargoIdAndInsumoId(1, 5)).thenReturn(Optional.empty());
        when(alertaRepository.save(any(AlertaEstoqueBaixo.class))).thenAnswer(invocation -> {
            AlertaEstoqueBaixo alerta = invocation.getArgument(0);
            alerta.setId(7);
            return alerta;
        });

        AlertaRequestDto dto = new AlertaRequestDto();
        dto.setQuantidadeMinima(new BigDecimal("2000.000"));

        AlertaEstoqueBaixo salvo = service.configurarLimite(1, 5, dto);

        assertThat(salvo.getId()).isEqualTo(7);
        assertThat(salvo.getQuantidadeMinima()).isEqualByComparingTo("2000");
        verify(auditoriaService).registrar(
                eq(CategoriaAuditoriaEnum.ALERTAS),
                eq(AcaoAuditoriaEnum.CRIAR),
                eq("alerta_estoque_baixo"),
                eq(7),
                contains("Mussarela"),
                isNull(),
                anyMap(),
                isNull(),
                eq(OrigemAuditoriaEnum.API)
        );
    }

    @Test
    void deveAuditarAlteracaoDeQuantidadeMinima() {
        Cargo cargo = cargo(1, "Gerente");
        Insumo insumo = insumo(5, "Mussarela");
        prepararUsuarioComCargo(cargo);

        AlertaEstoqueBaixo existente = alerta(7, cargo, insumo, "1500.000", true);
        when(insumoRepository.findById(5)).thenReturn(Optional.of(insumo));
        when(alertaRepository.findByCargoIdAndInsumoId(1, 5)).thenReturn(Optional.of(existente));
        when(alertaRepository.save(any(AlertaEstoqueBaixo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AlertaRequestDto dto = new AlertaRequestDto();
        dto.setQuantidadeMinima(new BigDecimal("2000.000"));

        service.configurarLimite(1, 5, dto);

        verify(auditoriaService).registrar(
                eq(CategoriaAuditoriaEnum.ALERTAS),
                eq(AcaoAuditoriaEnum.ATUALIZAR),
                eq("alerta_estoque_baixo"),
                eq(7),
                contains("1500"),
                anyMap(),
                anyMap(),
                eq("quantidade_minima"),
                eq(OrigemAuditoriaEnum.API)
        );
    }

    @Test
    void naoDeveAuditarQuandoQuantidadeNaoMuda() {
        Cargo cargo = cargo(1, "Gerente");
        Insumo insumo = insumo(5, "Mussarela");
        prepararUsuarioComCargo(cargo);

        AlertaEstoqueBaixo existente = alerta(7, cargo, insumo, "2000.000", true);
        when(insumoRepository.findById(5)).thenReturn(Optional.of(insumo));
        when(alertaRepository.findByCargoIdAndInsumoId(1, 5)).thenReturn(Optional.of(existente));
        when(alertaRepository.save(any(AlertaEstoqueBaixo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        AlertaRequestDto dto = new AlertaRequestDto();
        dto.setQuantidadeMinima(new BigDecimal("2000"));

        service.configurarLimite(1, 5, dto);

        verify(auditoriaService, never()).registrar(
                any(CategoriaAuditoriaEnum.class),
                any(AcaoAuditoriaEnum.class),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }

    @Test
    void deveAuditarDesativacaoEReativacaoDoAlerta() {
        Cargo cargo = cargo(1, "Gerente");
        Insumo insumo = insumo(5, "Mussarela");
        prepararUsuarioComCargo(cargo);

        AlertaEstoqueBaixo existente = alerta(7, cargo, insumo, "2000.000", true);
        when(alertaRepository.findByCargoIdAndInsumoId(1, 5)).thenReturn(Optional.of(existente));
        when(alertaRepository.save(any(AlertaEstoqueBaixo.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.alterarStatus(1, 5, 1, false);

        assertThat(existente.getAtivo()).isFalse();
        verify(auditoriaService).registrar(
                eq(CategoriaAuditoriaEnum.ALERTAS),
                eq(AcaoAuditoriaEnum.DESATIVAR),
                eq("alerta_estoque_baixo"),
                eq(7),
                contains("desativado"),
                anyMap(),
                anyMap(),
                eq("ativo"),
                eq(OrigemAuditoriaEnum.API)
        );

        service.alterarStatus(1, 5, 1, true);

        assertThat(existente.getAtivo()).isTrue();
        verify(auditoriaService).registrar(
                eq(CategoriaAuditoriaEnum.ALERTAS),
                eq(AcaoAuditoriaEnum.REATIVAR),
                eq("alerta_estoque_baixo"),
                eq(7),
                contains("reativado"),
                anyMap(),
                anyMap(),
                eq("ativo"),
                eq(OrigemAuditoriaEnum.API)
        );
    }

    private void prepararUsuarioComCargo(Cargo cargo) {
        Usuario usuario = new Usuario(1, "Ana", "ana@example.com", "senha", true);

        UsuarioCargo vinculo = new UsuarioCargo();
        vinculo.setUsuario(usuario);
        vinculo.setCargo(cargo);

        when(usuarioRepository.findById(1)).thenReturn(Optional.of(usuario));
        when(usuarioCargoRepository.findByUsuarioId(1)).thenReturn(List.of(vinculo));
    }

    private Cargo cargo(Integer id, String nome) {
        Cargo cargo = new Cargo();
        cargo.setId(id);
        cargo.setNome(nome);
        return cargo;
    }

    private Insumo insumo(Integer id, String nome) {
        Insumo insumo = new Insumo();
        insumo.setId(id);
        insumo.setNome(nome);
        insumo.setUnidadeMedida(UnidadeMedidaEnum.GRAMA);
        insumo.setQuantidadeAtual(new BigDecimal("1000.000"));
        insumo.setPercentualPerda(0);
        insumo.setAtivo(true);
        return insumo;
    }

    private AlertaEstoqueBaixo alerta(Integer id, Cargo cargo, Insumo insumo,
                                      String quantidadeMinima, Boolean ativo) {
        AlertaEstoqueBaixo alerta = new AlertaEstoqueBaixo();
        alerta.setId(id);
        alerta.setCargo(cargo);
        alerta.setInsumo(insumo);
        alerta.setQuantidadeMinima(new BigDecimal(quantidadeMinima));
        alerta.setAtivo(ativo);
        return alerta;
    }
}

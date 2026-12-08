package school.sptech.wmw_projeto_pi.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.dto.cargo.CargoPermissoesRequestDto;
import school.sptech.wmw_projeto_pi.dto.cargo.CargoRequestDtoCreate;
import school.sptech.wmw_projeto_pi.dto.interno.CargoComPermissoesDto;
import school.sptech.wmw_projeto_pi.entity.Cargo;
import school.sptech.wmw_projeto_pi.entity.Permissao;
import school.sptech.wmw_projeto_pi.entity.PermissaoCargo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.repository.CargoRepository;
import school.sptech.wmw_projeto_pi.repository.PermissaoCargoRepository;
import school.sptech.wmw_projeto_pi.repository.PermissaoRepository;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CargoServiceTests {

    private CargoRepository cargoRepository;
    private PermissaoRepository permissaoRepository;
    private PermissaoCargoRepository permissaoCargoRepository;
    private AutorizacaoService autorizacaoService;
    private CargoService service;
    private Usuario administrador;

    @BeforeEach
    void preparar() {
        cargoRepository = mock(CargoRepository.class);
        permissaoRepository = mock(PermissaoRepository.class);
        permissaoCargoRepository = mock(PermissaoCargoRepository.class);
        autorizacaoService = mock(AutorizacaoService.class);
        service = new CargoService(
                cargoRepository,
                permissaoRepository,
                permissaoCargoRepository,
                autorizacaoService,
                mock(AuditoriaService.class)
        );

        administrador = new Usuario();
        administrador.setId(1);
        administrador.setNome("Administrador");
        administrador.setEmail("admin@exemplo.com");

        when(autorizacaoService.exigirAdministrador(1)).thenReturn(administrador);
    }

    @Test
    void administradorRecebeTodasAsPermissoesNaListagem() {
        Cargo admin = new Cargo(1, Cargo.NOME_ADMINISTRADOR, "Administração");
        Cargo funcionario = new Cargo(2, "Funcionário", "Operação");
        Permissao visualizar = new Permissao(1, "ESTOQUE_VISUALIZAR", "Visualizar estoque");
        Permissao movimentar = new Permissao(2, "ESTOQUE_MOVIMENTAR", "Movimentar estoque");

        when(cargoRepository.findAllByOrderByNomeAscIdAsc()).thenReturn(List.of(admin, funcionario));
        when(permissaoRepository.findAllByOrderByDescricaoAscIdAsc())
                .thenReturn(List.of(visualizar, movimentar));

        PermissaoCargo vinculo = new PermissaoCargo();
        vinculo.setCargo(funcionario);
        vinculo.setPermissao(visualizar);
        when(permissaoCargoRepository.findByCargoIdIn(List.of(1, 2))).thenReturn(List.of(vinculo));

        List<CargoComPermissoesDto> resultado = service.listarComPermissoes(1);

        assertEquals(2, resultado.get(0).permissoes().size());
        assertEquals(1, resultado.get(1).permissoes().size());
    }

    @Test
    void bloqueiaAlteracaoDePermissoesDoAdministrador() {
        Cargo admin = new Cargo(1, Cargo.NOME_ADMINISTRADOR, "Administração");
        when(cargoRepository.findById(1)).thenReturn(Optional.of(admin));

        CargoPermissoesRequestDto dto = new CargoPermissoesRequestDto();
        dto.setPermissaoIds(List.of(1));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.substituirPermissoes(1, dto, 1)
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void bloqueiaCargoComNomeDuplicado() {
        CargoRequestDtoCreate dto = new CargoRequestDtoCreate();
        dto.setNome("Atendente");
        dto.setDescricao("Balcão");

        when(cargoRepository.existsByNomeIgnoreCase("Atendente")).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.criar(dto, 1)
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    }

    @Test
    void criaCargoComPermissoes() {
        CargoRequestDtoCreate dto = new CargoRequestDtoCreate();
        dto.setNome(" Atendente ");
        dto.setDescricao(" Balcão ");
        dto.setPermissaoIds(List.of(1));

        Permissao permissao = new Permissao(1, "ESTOQUE_VISUALIZAR", "Visualizar estoque");
        when(permissaoRepository.findByIdIn(List.of(1))).thenReturn(List.of(permissao));
        when(cargoRepository.save(any(Cargo.class))).thenAnswer(invocation -> {
            Cargo cargo = invocation.getArgument(0);
            cargo.setId(5);
            return cargo;
        });
        when(permissaoCargoRepository.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));

        CargoComPermissoesDto resultado = service.criar(dto, 1);

        assertEquals("Atendente", resultado.cargo().getNome());
        assertEquals("Balcão", resultado.cargo().getDescricao());
        assertEquals(1, resultado.permissoes().size());
        assertEquals(permissao, resultado.permissoes().get(0));
    }
}

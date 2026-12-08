package school.sptech.wmw_projeto_pi.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.dto.cargo.CargoPermissoesRequestDto;
import school.sptech.wmw_projeto_pi.dto.cargo.CargoRequestDtoCreate;
import school.sptech.wmw_projeto_pi.dto.cargo.CargoRequestDtoUpdate;
import school.sptech.wmw_projeto_pi.dto.interno.CargoComPermissoesDto;
import school.sptech.wmw_projeto_pi.entity.Cargo;
import school.sptech.wmw_projeto_pi.entity.Permissao;
import school.sptech.wmw_projeto_pi.entity.PermissaoCargo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.repository.CargoRepository;
import school.sptech.wmw_projeto_pi.repository.PermissaoCargoRepository;
import school.sptech.wmw_projeto_pi.repository.PermissaoRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class CargoService {

    private static final String ENTIDADE_CARGO = "cargo";

    private final CargoRepository cargoRepository;
    private final PermissaoRepository permissaoRepository;
    private final PermissaoCargoRepository permissaoCargoRepository;
    private final AutorizacaoService autorizacaoService;
    private final AuditoriaService auditoriaService;

    public CargoService(CargoRepository cargoRepository,
                        PermissaoRepository permissaoRepository,
                        PermissaoCargoRepository permissaoCargoRepository,
                        AutorizacaoService autorizacaoService,
                        AuditoriaService auditoriaService) {
        this.cargoRepository = cargoRepository;
        this.permissaoRepository = permissaoRepository;
        this.permissaoCargoRepository = permissaoCargoRepository;
        this.autorizacaoService = autorizacaoService;
        this.auditoriaService = auditoriaService;
    }

    public List<CargoComPermissoesDto> listarComPermissoes(Integer usuarioId) {
        autorizacaoService.exigirAdministrador(usuarioId);

        List<Cargo> cargos = cargoRepository.findAllByOrderByNomeAscIdAsc();
        if (cargos.isEmpty()) {
            return List.of();
        }

        List<Permissao> todasPermissoes = permissaoRepository.findAllByOrderByDescricaoAscIdAsc();
        Map<Integer, List<Permissao>> permissoesPorCargo = carregarPermissoesPorCargo(cargos);

        return cargos.stream()
                .map(cargo -> new CargoComPermissoesDto(
                        cargo,
                        cargo.isAdministrador()
                                ? todasPermissoes
                                : permissoesPorCargo.getOrDefault(cargo.getId(), List.of())
                ))
                .toList();
    }

    public CargoComPermissoesDto buscarComPermissoes(Integer id, Integer usuarioId) {
        autorizacaoService.exigirAdministrador(usuarioId);
        Cargo cargo = buscarCargo(id);

        return new CargoComPermissoesDto(cargo, carregarPermissoesDoCargo(cargo));
    }

    @Transactional
    public CargoComPermissoesDto criar(CargoRequestDtoCreate dto, Integer usuarioId) {
        Usuario administrador = autorizacaoService.exigirAdministrador(usuarioId);
        String nome = dto.getNome().trim();

        if (cargoRepository.existsByNomeIgnoreCase(nome)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe um cargo com este nome.");
        }

        List<Permissao> permissoes = resolverPermissoes(dto.getPermissaoIds());

        Cargo cargo = new Cargo();
        cargo.setNome(nome);
        cargo.setDescricao(descricaoNormalizada(dto.getDescricao()));
        Cargo salvo = cargoRepository.save(cargo);

        salvarPermissoes(salvo, permissoes, administrador);

        auditoriaService.registrar(
                CategoriaAuditoriaEnum.USUARIO_PERMISSAO,
                AcaoAuditoriaEnum.CRIAR,
                ENTIDADE_CARGO,
                salvo.getId(),
                "Cargo " + salvo.getNome() + " cadastrado",
                null,
                montarDadosCargo(salvo, permissoes),
                null,
                OrigemAuditoriaEnum.API
        );

        return new CargoComPermissoesDto(salvo, permissoes);
    }

    @Transactional
    public CargoComPermissoesDto atualizar(Integer id, CargoRequestDtoUpdate dto, Integer usuarioId) {
        autorizacaoService.exigirAdministrador(usuarioId);
        Cargo cargo = buscarCargo(id);

        String nomeNovo = dto.getNome().trim();
        String descricaoNova = descricaoNormalizada(dto.getDescricao());

        if (cargo.isAdministrador() && !cargo.getNome().equalsIgnoreCase(nomeNovo)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O cargo Administrador não pode ser renomeado."
            );
        }

        if (cargoRepository.existsByNomeIgnoreCaseAndIdNot(nomeNovo, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Já existe um cargo com este nome.");
        }

        boolean nomeMudou = !cargo.getNome().equals(nomeNovo);
        boolean descricaoMudou = !Objects.equals(cargo.getDescricao(), descricaoNova);

        if (!nomeMudou && !descricaoMudou) {
            return new CargoComPermissoesDto(cargo, carregarPermissoesDoCargo(cargo));
        }

        Map<String, Object> dadosAnteriores = montarDadosCargo(
                cargo,
                carregarPermissoesDoCargo(cargo)
        );

        cargo.setNome(nomeNovo);
        cargo.setDescricao(descricaoNova);
        Cargo salvo = cargoRepository.save(cargo);

        List<Permissao> permissoes = carregarPermissoesDoCargo(salvo);

        auditoriaService.registrar(
                CategoriaAuditoriaEnum.USUARIO_PERMISSAO,
                AcaoAuditoriaEnum.ATUALIZAR,
                ENTIDADE_CARGO,
                salvo.getId(),
                "Cargo " + salvo.getNome() + " atualizado",
                dadosAnteriores,
                montarDadosCargo(salvo, permissoes),
                camposCargoAlterados(nomeMudou, descricaoMudou),
                OrigemAuditoriaEnum.API
        );

        return new CargoComPermissoesDto(salvo, permissoes);
    }

    @Transactional
    public CargoComPermissoesDto substituirPermissoes(Integer id, CargoPermissoesRequestDto dto,
                                                       Integer usuarioId) {
        Usuario administrador = autorizacaoService.exigirAdministrador(usuarioId);
        Cargo cargo = buscarCargo(id);

        if (cargo.isAdministrador()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "As permissões do cargo Administrador são fixas."
            );
        }

        List<Permissao> permissoesAnteriores = carregarPermissoesDoCargo(cargo);
        List<Permissao> permissoesNovas = resolverPermissoes(dto.getPermissaoIds());

        if (mesmasPermissoes(permissoesAnteriores, permissoesNovas)) {
            return new CargoComPermissoesDto(cargo, permissoesAnteriores);
        }

        permissaoCargoRepository.deleteByCargoId(cargo.getId());
        permissaoCargoRepository.flush();
        salvarPermissoes(cargo, permissoesNovas, administrador);

        auditoriaService.registrar(
                CategoriaAuditoriaEnum.USUARIO_PERMISSAO,
                AcaoAuditoriaEnum.ATUALIZAR,
                ENTIDADE_CARGO,
                cargo.getId(),
                "Permissões do cargo " + cargo.getNome() + " atualizadas",
                montarDadosPermissoes(permissoesAnteriores),
                montarDadosPermissoes(permissoesNovas),
                "permissoes",
                OrigemAuditoriaEnum.API
        );

        return new CargoComPermissoesDto(cargo, permissoesNovas);
    }

    private Cargo buscarCargo(Integer id) {
        return cargoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cargo não encontrado."
                ));
    }

    private List<Permissao> resolverPermissoes(List<Integer> permissaoIds) {
        if (permissaoIds == null || permissaoIds.isEmpty()) {
            return List.of();
        }

        List<Integer> ids = new ArrayList<>(new LinkedHashSet<>(
                permissaoIds.stream().filter(Objects::nonNull).toList()
        ));

        if (ids.isEmpty()) {
            return List.of();
        }

        List<Permissao> encontradas = permissaoRepository.findByIdIn(ids);
        if (encontradas.size() != ids.size()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Uma ou mais permissões informadas não existem."
            );
        }

        return encontradas.stream()
                .sorted(Comparator.comparing(Permissao::getDescricao, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private Map<Integer, List<Permissao>> carregarPermissoesPorCargo(List<Cargo> cargos) {
        List<Integer> ids = cargos.stream().map(Cargo::getId).toList();
        List<PermissaoCargo> vinculos = permissaoCargoRepository.findByCargoIdIn(ids);
        Map<Integer, List<Permissao>> resultado = new HashMap<>();

        for (PermissaoCargo vinculo : vinculos) {
            resultado.computeIfAbsent(vinculo.getCargo().getId(), chave -> new ArrayList<>())
                    .add(vinculo.getPermissao());
        }

        resultado.values().forEach(permissoes -> permissoes.sort(
                Comparator.comparing(Permissao::getDescricao, String.CASE_INSENSITIVE_ORDER)
        ));

        return resultado;
    }

    private List<Permissao> carregarPermissoesDoCargo(Cargo cargo) {
        if (cargo.isAdministrador()) {
            return permissaoRepository.findAllByOrderByDescricaoAscIdAsc();
        }

        return permissaoCargoRepository.findByCargoId(cargo.getId()).stream()
                .map(PermissaoCargo::getPermissao)
                .sorted(Comparator.comparing(Permissao::getDescricao, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private void salvarPermissoes(Cargo cargo, List<Permissao> permissoes, Usuario administrador) {
        if (permissoes.isEmpty()) {
            return;
        }

        List<PermissaoCargo> vinculos = permissoes.stream()
                .map(permissao -> {
                    PermissaoCargo vinculo = new PermissaoCargo();
                    vinculo.setCargo(cargo);
                    vinculo.setPermissao(permissao);
                    vinculo.setCreatedBy(administrador);
                    return vinculo;
                })
                .toList();

        permissaoCargoRepository.saveAll(vinculos);
    }

    private Map<String, Object> montarDadosCargo(Cargo cargo, List<Permissao> permissoes) {
        Map<String, Object> dados = new java.util.LinkedHashMap<>();
        dados.put("id", cargo.getId());
        dados.put("nome", cargo.getNome());
        dados.put("descricao", cargo.getDescricao());
        dados.put("fixo", cargo.isAdministrador());
        dados.put("permissoes", montarDadosPermissoes(permissoes));
        return dados;
    }

    private List<String> montarDadosPermissoes(List<Permissao> permissoes) {
        return permissoes.stream()
                .map(Permissao::getCodigo)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }

    private boolean mesmasPermissoes(List<Permissao> anteriores, List<Permissao> novas) {
        Set<Integer> idsAnteriores = anteriores.stream()
                .map(Permissao::getId)
                .collect(java.util.stream.Collectors.toSet());
        Set<Integer> idsNovas = novas.stream()
                .map(Permissao::getId)
                .collect(java.util.stream.Collectors.toSet());
        return idsAnteriores.equals(idsNovas);
    }

    private String camposCargoAlterados(boolean nomeMudou, boolean descricaoMudou) {
        List<String> campos = new ArrayList<>();

        if (nomeMudou) {
            campos.add("nome");
        }
        if (descricaoMudou) {
            campos.add("descricao");
        }

        return campos.isEmpty() ? null : String.join(",", campos);
    }

    private String descricaoNormalizada(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            return null;
        }

        return descricao.trim();
    }
}

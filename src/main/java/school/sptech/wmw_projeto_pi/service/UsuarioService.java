package school.sptech.wmw_projeto_pi.service;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioAdminResponseDto;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioRequestDtoCreate;
import school.sptech.wmw_projeto_pi.dto.usuario.UsuarioRequestDtoUpdate;
import school.sptech.wmw_projeto_pi.entity.Cargo;
import school.sptech.wmw_projeto_pi.entity.Permissao;
import school.sptech.wmw_projeto_pi.entity.PermissaoCargo;
import school.sptech.wmw_projeto_pi.entity.Usuario;
import school.sptech.wmw_projeto_pi.entity.UsuarioCargo;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.exception.UserNotFoundException;
import school.sptech.wmw_projeto_pi.mapper.UsuarioAdminMapper;
import school.sptech.wmw_projeto_pi.repository.CargoRepository;
import school.sptech.wmw_projeto_pi.repository.PermissaoCargoRepository;
import school.sptech.wmw_projeto_pi.repository.PermissaoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioCargoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class UsuarioService {

    private static final String ENTIDADE_USUARIO = "usuario";

    private final UsuarioRepository usuarioRepository;
    private final UsuarioCargoRepository usuarioCargoRepository;
    private final CargoRepository cargoRepository;
    private final PermissaoRepository permissaoRepository;
    private final PermissaoCargoRepository permissaoCargoRepository;
    private final AutorizacaoService autorizacaoService;
    private final PasswordEncoder passwordEncoder;
    private final AuditoriaService auditoriaService;

    public UsuarioService(UsuarioRepository usuarioRepository,
                          UsuarioCargoRepository usuarioCargoRepository,
                          CargoRepository cargoRepository,
                          PermissaoRepository permissaoRepository,
                          PermissaoCargoRepository permissaoCargoRepository,
                          AutorizacaoService autorizacaoService,
                          PasswordEncoder passwordEncoder,
                          AuditoriaService auditoriaService) {
        this.usuarioRepository = usuarioRepository;
        this.usuarioCargoRepository = usuarioCargoRepository;
        this.cargoRepository = cargoRepository;
        this.permissaoRepository = permissaoRepository;
        this.permissaoCargoRepository = permissaoCargoRepository;
        this.autorizacaoService = autorizacaoService;
        this.passwordEncoder = passwordEncoder;
        this.auditoriaService = auditoriaService;
    }

    @Transactional(readOnly = true)
    public List<UsuarioAdminResponseDto> listar(Integer usuarioId, String busca, Boolean ativo, Integer cargoId) {
        autorizacaoService.exigirAdministrador(usuarioId);

        if (cargoId != null && !cargoRepository.existsById(cargoId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cargo não encontrado.");
        }

        String termo = busca == null ? "" : busca.trim();
        List<Usuario> usuarios = usuarioRepository.buscar(termo, ativo);

        if (cargoId != null) {
            Set<Integer> usuariosDoCargo = usuarioCargoRepository.findByCargoId(cargoId).stream()
                    .map(vinculo -> vinculo.getUsuario().getId())
                    .collect(java.util.stream.Collectors.toSet());

            usuarios = usuarios.stream()
                    .filter(usuario -> usuariosDoCargo.contains(usuario.getId()))
                    .toList();
        }

        Map<Integer, List<UsuarioCargo>> vinculosPorUsuario = carregarVinculosPorUsuario(usuarios);

        return usuarios.stream()
                .map(usuario -> UsuarioAdminMapper.toResponseDto(
                        usuario,
                        vinculosPorUsuario.getOrDefault(usuario.getId(), List.of())
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public UsuarioAdminResponseDto buscarPorId(Integer id, Integer usuarioId) {
        autorizacaoService.exigirAdministrador(usuarioId);
        Usuario usuario = buscarUsuario(id);

        return UsuarioAdminMapper.toResponseDto(
                usuario,
                usuarioCargoRepository.findByUsuarioId(id)
        );
    }

    @Transactional
    public UsuarioAdminResponseDto criar(UsuarioRequestDtoCreate dto, Integer usuarioId) {
        Usuario administrador = autorizacaoService.exigirAdministrador(usuarioId);
        String email = normalizarEmail(dto.getEmail());

        if (usuarioRepository.existsByEmailIgnoreCase(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este e-mail já está cadastrado.");
        }

        List<Cargo> cargos = resolverCargos(dto.getCargoIds());

        Usuario usuario = new Usuario();
        usuario.setNome(dto.getNome().trim());
        usuario.setEmail(email);
        usuario.setSenha(passwordEncoder.encode(dto.getSenha()));
        usuario.setAtivo(dto.getAtivo() == null || dto.getAtivo());
        usuario.setCreatedBy(administrador);
        usuario.setUpdatedBy(administrador);

        Usuario salvo = usuarioRepository.save(usuario);
        List<UsuarioCargo> vinculos = salvarVinculos(salvo, cargos, administrador);

        auditoriaService.registrar(
                CategoriaAuditoriaEnum.USUARIO_PERMISSAO,
                AcaoAuditoriaEnum.CRIAR,
                ENTIDADE_USUARIO,
                salvo.getId(),
                "Usuário " + salvo.getNome() + " (" + salvo.getEmail() + ") cadastrado",
                null,
                montarDadosUsuario(salvo, vinculos),
                null,
                OrigemAuditoriaEnum.API
        );

        return UsuarioAdminMapper.toResponseDto(salvo, vinculos);
    }

    @Transactional
    public UsuarioAdminResponseDto atualizar(Integer id, UsuarioRequestDtoUpdate dto, Integer usuarioId) {
        Usuario administrador = autorizacaoService.exigirAdministrador(usuarioId);
        Usuario usuario = buscarUsuario(id);

        String nomeNovo = dto.getNome().trim();
        String emailNovo = normalizarEmail(dto.getEmail());
        if (usuarioRepository.existsByEmailIgnoreCaseAndIdNot(emailNovo, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este e-mail já está cadastrado.");
        }

        List<Cargo> cargosNovos = resolverCargos(dto.getCargoIds());
        List<UsuarioCargo> vinculosAtuais = usuarioCargoRepository.findByUsuarioId(id);

        boolean nomeMudou = !Objects.equals(usuario.getNome(), nomeNovo);
        boolean emailMudou = !Objects.equals(usuario.getEmail(), emailNovo);
        boolean senhaAlterada = dto.getSenha() != null && !dto.getSenha().isBlank();
        boolean cargosMudaram = !mesmosCargos(vinculosAtuais, cargosNovos);
        boolean perfilMudou = nomeMudou || emailMudou || cargosMudaram;

        if (!perfilMudou && !senhaAlterada) {
            return UsuarioAdminMapper.toResponseDto(usuario, vinculosAtuais);
        }

        if (cargosMudaram && perdeAdministrador(usuario, vinculosAtuais, cargosNovos)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Não é possível remover o último Administrador ativo."
            );
        }

        Map<String, Object> dadosAnteriores = perfilMudou
                ? montarDadosUsuario(usuario, vinculosAtuais)
                : null;

        Usuario salvo = usuario;
        if (nomeMudou || emailMudou || senhaAlterada) {
            usuario.setNome(nomeNovo);
            usuario.setEmail(emailNovo);
            if (senhaAlterada) {
                usuario.setSenha(passwordEncoder.encode(dto.getSenha()));
            }
            usuario.setUpdatedBy(administrador);
            usuario.setUpdatedAt(LocalDateTime.now());
            salvo = usuarioRepository.save(usuario);
        }

        List<UsuarioCargo> vinculosNovos = vinculosAtuais;
        if (cargosMudaram) {
            List<UsuarioCargo> vinculosNovosSimulados =
                    montarVinculos(usuario, cargosNovos, administrador);
            usuarioCargoRepository.deleteByUsuarioId(id);
            usuarioCargoRepository.flush();
            vinculosNovos = usuarioCargoRepository.saveAll(vinculosNovosSimulados);
        }

        if (perfilMudou) {
            auditoriaService.registrar(
                    CategoriaAuditoriaEnum.USUARIO_PERMISSAO,
                    AcaoAuditoriaEnum.ATUALIZAR,
                    ENTIDADE_USUARIO,
                    salvo.getId(),
                    "Usuário " + salvo.getNome() + " (" + salvo.getEmail() + ") atualizado",
                    dadosAnteriores,
                    montarDadosUsuario(salvo, vinculosNovos),
                    camposPerfilAlterados(nomeMudou, emailMudou, cargosMudaram),
                    OrigemAuditoriaEnum.API
            );
        }

        if (senhaAlterada) {
            auditoriaService.registrar(
                    CategoriaAuditoriaEnum.USUARIO_PERMISSAO,
                    AcaoAuditoriaEnum.ATUALIZAR,
                    ENTIDADE_USUARIO,
                    salvo.getId(),
                    "Senha do usuário " + salvo.getNome() + " alterada",
                    null,
                    null,
                    "senha",
                    OrigemAuditoriaEnum.API
            );
        }

        return UsuarioAdminMapper.toResponseDto(salvo, vinculosNovos);
    }

    @Transactional
    public UsuarioAdminResponseDto alterarStatus(Integer id, Boolean ativo, Integer usuarioId) {
        Usuario administrador = autorizacaoService.exigirAdministrador(usuarioId);
        Usuario usuario = buscarUsuario(id);

        if (ativo == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe se o usuário está ativo.");
        }

        if (Objects.equals(usuario.getAtivo(), ativo)) {
            return UsuarioAdminMapper.toResponseDto(
                    usuario,
                    usuarioCargoRepository.findByUsuarioId(id)
            );
        }

        if (Boolean.FALSE.equals(ativo)) {
            if (usuario.getId().equals(administrador.getId())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Não é possível desativar o próprio usuário."
                );
            }

            boolean usuarioEAdministrador = usuarioCargoRepository.findByUsuarioId(id).stream()
                    .map(UsuarioCargo::getCargo)
                    .anyMatch(Cargo::isAdministrador);

            if (usuarioEAdministrador && Boolean.TRUE.equals(usuario.getAtivo())
                    && usuarioRepository.contarUsuariosAtivosPorCargo(Cargo.NOME_ADMINISTRADOR) <= 1) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Não é possível desativar o último Administrador ativo."
                );
            }
        }

        Map<String, Object> dadosAnteriores = montarDadosUsuario(
                usuario,
                usuarioCargoRepository.findByUsuarioId(id)
        );

        usuario.setAtivo(ativo);
        usuario.setUpdatedBy(administrador);
        usuario.setUpdatedAt(LocalDateTime.now());
        Usuario salvo = usuarioRepository.save(usuario);
        List<UsuarioCargo> vinculos = usuarioCargoRepository.findByUsuarioId(id);

        auditoriaService.registrar(
                CategoriaAuditoriaEnum.USUARIO_PERMISSAO,
                Boolean.TRUE.equals(ativo) ? AcaoAuditoriaEnum.REATIVAR : AcaoAuditoriaEnum.DESATIVAR,
                ENTIDADE_USUARIO,
                salvo.getId(),
                "Usuário " + salvo.getNome() + (Boolean.TRUE.equals(ativo) ? " reativado" : " desativado"),
                dadosAnteriores,
                montarDadosUsuario(salvo, vinculos),
                "ativo",
                OrigemAuditoriaEnum.API
        );

        return UsuarioAdminMapper.toResponseDto(salvo, vinculos);
    }

    @Transactional(readOnly = true)
    public List<Permissao> listarPermissoes(Integer id, Integer usuarioId) {
        autorizacaoService.exigirAdministrador(usuarioId);
        Usuario usuario = buscarUsuario(id);

        List<UsuarioCargo> vinculos = usuarioCargoRepository.findByUsuarioId(id);
        boolean administrador = vinculos.stream()
                .map(UsuarioCargo::getCargo)
                .anyMatch(Cargo::isAdministrador);

        if (administrador) {
            return permissaoRepository.findAllByOrderByDescricaoAscIdAsc();
        }

        List<Integer> cargoIds = vinculos.stream()
                .map(vinculo -> vinculo.getCargo().getId())
                .distinct()
                .toList();

        if (cargoIds.isEmpty()) {
            return List.of();
        }

        Map<Integer, Permissao> permissoes = new LinkedHashMap<>();
        for (PermissaoCargo vinculo : permissaoCargoRepository.findByCargoIdIn(cargoIds)) {
            permissoes.putIfAbsent(vinculo.getPermissao().getId(), vinculo.getPermissao());
        }

        return permissoes.values().stream()
                .sorted(Comparator.comparing(Permissao::getDescricao, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private Usuario buscarUsuario(Integer id) {
        return usuarioRepository.findById(id)
                .orElseThrow(UserNotFoundException::new);
    }

    private Map<Integer, List<UsuarioCargo>> carregarVinculosPorUsuario(List<Usuario> usuarios) {
        if (usuarios.isEmpty()) {
            return Map.of();
        }

        List<Integer> ids = usuarios.stream().map(Usuario::getId).toList();
        Map<Integer, List<UsuarioCargo>> resultado = new HashMap<>();

        for (UsuarioCargo vinculo : usuarioCargoRepository.findByUsuarioIdIn(ids)) {
            resultado.computeIfAbsent(vinculo.getUsuario().getId(), chave -> new ArrayList<>())
                    .add(vinculo);
        }

        return resultado;
    }

    private List<Cargo> resolverCargos(List<Integer> cargoIds) {
        if (cargoIds == null || cargoIds.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe pelo menos um cargo.");
        }

        List<Integer> ids = new ArrayList<>(new LinkedHashSet<>(
                cargoIds.stream().filter(Objects::nonNull).toList()
        ));

        if (ids.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe pelo menos um cargo.");
        }

        List<Cargo> cargos = cargoRepository.findAllById(ids);
        if (cargos.size() != ids.size()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Um ou mais cargos informados não existem."
            );
        }

        return cargos;
    }

    private List<UsuarioCargo> salvarVinculos(Usuario usuario, List<Cargo> cargos, Usuario administrador) {
        return usuarioCargoRepository.saveAll(montarVinculos(usuario, cargos, administrador));
    }

    private List<UsuarioCargo> montarVinculos(Usuario usuario, List<Cargo> cargos, Usuario administrador) {
        return cargos.stream()
                .map(cargo -> {
                    UsuarioCargo vinculo = new UsuarioCargo();
                    vinculo.setUsuario(usuario);
                    vinculo.setCargo(cargo);
                    vinculo.setCreatedBy(administrador);
                    return vinculo;
                })
                .toList();
    }

    private boolean perdeAdministrador(Usuario usuario, List<UsuarioCargo> vinculosAtuais,
                                       List<Cargo> cargosNovos) {
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            return false;
        }

        boolean eraAdministrador = vinculosAtuais.stream()
                .map(UsuarioCargo::getCargo)
                .anyMatch(Cargo::isAdministrador);

        boolean seraAdministrador = cargosNovos.stream()
                .anyMatch(Cargo::isAdministrador);

        return eraAdministrador && !seraAdministrador
                && usuarioRepository.contarUsuariosAtivosPorCargo(Cargo.NOME_ADMINISTRADOR) <= 1;
    }

    private Map<String, Object> montarDadosUsuario(Usuario usuario, List<UsuarioCargo> vinculos) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("id", usuario.getId());
        dados.put("nome", usuario.getNome());
        dados.put("email", usuario.getEmail());
        dados.put("ativo", usuario.getAtivo());
        dados.put("cargos", vinculos.stream()
                .map(UsuarioCargo::getCargo)
                .distinct()
                .map(cargo -> Map.of("id", cargo.getId(), "nome", cargo.getNome()))
                .toList());
        return dados;
    }

    private boolean mesmosCargos(List<UsuarioCargo> vinculos, List<Cargo> cargos) {
        Set<Integer> cargosAtuais = vinculos.stream()
                .map(vinculo -> vinculo.getCargo().getId())
                .collect(java.util.stream.Collectors.toSet());
        Set<Integer> cargosInformados = cargos.stream()
                .map(Cargo::getId)
                .collect(java.util.stream.Collectors.toSet());
        return cargosAtuais.equals(cargosInformados);
    }

    private String camposPerfilAlterados(boolean nomeMudou, boolean emailMudou, boolean cargosMudaram) {
        List<String> campos = new ArrayList<>();

        if (nomeMudou) {
            campos.add("nome");
        }
        if (emailMudou) {
            campos.add("email");
        }
        if (cargosMudaram) {
            campos.add("cargos");
        }

        return campos.isEmpty() ? null : String.join(",", campos);
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}

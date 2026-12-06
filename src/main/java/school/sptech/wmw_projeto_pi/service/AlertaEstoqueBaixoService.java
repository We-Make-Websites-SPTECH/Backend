package school.sptech.wmw_projeto_pi.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.wmw_projeto_pi.dto.alerta.AlertaRequestDto;
import school.sptech.wmw_projeto_pi.entity.AlertaEstoqueBaixo;
import school.sptech.wmw_projeto_pi.entity.Cargo;
import school.sptech.wmw_projeto_pi.entity.Insumo;
import school.sptech.wmw_projeto_pi.entity.UsuarioCargo;
import school.sptech.wmw_projeto_pi.enums.AcaoAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;
import school.sptech.wmw_projeto_pi.enums.OrigemAuditoriaEnum;
import school.sptech.wmw_projeto_pi.exception.UsuarioInexistenteOuInativoException;
import school.sptech.wmw_projeto_pi.mapper.AlertaEstoqueBaixoMapper;
import school.sptech.wmw_projeto_pi.repository.AlertaEstoqueBaixoRepository;
import school.sptech.wmw_projeto_pi.repository.InsumoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioCargoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Service
public class AlertaEstoqueBaixoService {

    private static final String ENTIDADE_ALERTA = "alerta_estoque_baixo";

    private final AlertaEstoqueBaixoRepository alertaRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioCargoRepository usuarioCargoRepository;
    private final InsumoRepository insumoRepository;
    private final AuditoriaService auditoriaService;

    public AlertaEstoqueBaixoService(
            AlertaEstoqueBaixoRepository alertaRepository,
            UsuarioRepository usuarioRepository,
            UsuarioCargoRepository usuarioCargoRepository,
            InsumoRepository insumoRepository,
            AuditoriaService auditoriaService) {
        this.alertaRepository = alertaRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioCargoRepository = usuarioCargoRepository;
        this.insumoRepository = insumoRepository;
        this.auditoriaService = auditoriaService;
    }

    public List<AlertaEstoqueBaixo> listarAlertas(Integer usuarioId, Boolean apenasAbaixoDoLimite) {
        validarUsuario(usuarioId);

        List<Integer> cargoIds = buscarCargosDoUsuario(usuarioId).stream()
                .map(Cargo::getId)
                .toList();

        if (cargoIds.isEmpty()) {
            return List.of();
        }

        List<AlertaEstoqueBaixo> alertas = alertaRepository.findByCargoIdIn(cargoIds);

        if (Boolean.TRUE.equals(apenasAbaixoDoLimite)) {
            return alertas.stream()
                    .filter(AlertaEstoqueBaixoMapper::isAbaixoDoLimite)
                    .toList();
        }

        return alertas;
    }

    @Transactional
    public AlertaEstoqueBaixo configurarLimite(Integer usuarioId, Integer insumoId, AlertaRequestDto dto) {
        validarUsuario(usuarioId);

        Insumo insumo = insumoRepository.findById(insumoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Insumo não encontrado."));

        Cargo cargo = resolverCargo(usuarioId, dto.getCargoId());

        Optional<AlertaEstoqueBaixo> existente = alertaRepository
                .findByCargoIdAndInsumoId(cargo.getId(), insumo.getId());

        boolean novo = existente.isEmpty();
        AlertaEstoqueBaixo alerta = existente.orElseGet(() -> {
            AlertaEstoqueBaixo criado = new AlertaEstoqueBaixo();
            criado.setCargo(cargo);
            criado.setInsumo(insumo);
            criado.setAtivo(true);
            return criado;
        });

        Map<String, Object> dadosAnteriores = novo ? null : montarDadosAlerta(alerta);
        BigDecimal limiteAnterior = alerta.getQuantidadeMinima();
        BigDecimal limiteNovo = dto.getQuantidadeMinima();

        alerta.setQuantidadeMinima(limiteNovo);
        AlertaEstoqueBaixo salvo = alertaRepository.save(alerta);

        if (novo) {
            auditoriaService.registrar(
                    CategoriaAuditoriaEnum.ALERTAS,
                    AcaoAuditoriaEnum.CRIAR,
                    ENTIDADE_ALERTA,
                    salvo.getId(),
                    "Limite de estoque baixo do insumo " + insumo.getNome()
                            + " para o cargo " + cargo.getNome() + " definido em " + limiteNovo,
                    null,
                    montarDadosAlerta(salvo),
                    null,
                    OrigemAuditoriaEnum.API
            );
        } else if (limiteAnterior != null && limiteAnterior.compareTo(limiteNovo) != 0) {
            auditoriaService.registrar(
                    CategoriaAuditoriaEnum.ALERTAS,
                    AcaoAuditoriaEnum.ATUALIZAR,
                    ENTIDADE_ALERTA,
                    salvo.getId(),
                    "Limite de estoque baixo do insumo " + insumo.getNome()
                            + " para o cargo " + cargo.getNome() + " alterado de "
                            + limiteAnterior + " para " + limiteNovo,
                    dadosAnteriores,
                    montarDadosAlerta(salvo),
                    "quantidade_minima",
                    OrigemAuditoriaEnum.API
            );
        }

        return salvo;
    }

    @Transactional
    public AlertaEstoqueBaixo alterarStatus(Integer usuarioId, Integer insumoId, Integer cargoId, Boolean ativo) {
        validarUsuario(usuarioId);

        Cargo cargo = resolverCargo(usuarioId, cargoId);

        AlertaEstoqueBaixo alerta = alertaRepository
                .findByCargoIdAndInsumoId(cargo.getId(), insumoId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Alerta não encontrado para este cargo e insumo."
                ));

        if (Objects.equals(alerta.getAtivo(), ativo)) {
            return alerta;
        }

        Map<String, Object> dadosAnteriores = montarDadosAlerta(alerta);
        alerta.setAtivo(ativo);
        AlertaEstoqueBaixo salvo = alertaRepository.save(alerta);

        boolean reativado = Boolean.TRUE.equals(ativo);
        auditoriaService.registrar(
                CategoriaAuditoriaEnum.ALERTAS,
                reativado ? AcaoAuditoriaEnum.REATIVAR : AcaoAuditoriaEnum.DESATIVAR,
                ENTIDADE_ALERTA,
                salvo.getId(),
                "Alerta de estoque baixo do insumo " + salvo.getInsumo().getNome()
                        + " para o cargo " + salvo.getCargo().getNome()
                        + (reativado ? " reativado" : " desativado"),
                dadosAnteriores,
                montarDadosAlerta(salvo),
                "ativo",
                OrigemAuditoriaEnum.API
        );

        return salvo;
    }

    private Map<String, Object> montarDadosAlerta(AlertaEstoqueBaixo alerta) {
        Insumo insumo = alerta.getInsumo();
        Cargo cargo = alerta.getCargo();

        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("insumo_id", insumo.getId());
        dados.put("insumo_nome", insumo.getNome());
        dados.put("unidade_medida", insumo.getUnidadeMedida() == null ? null : insumo.getUnidadeMedida().name());
        dados.put("cargo_id", cargo.getId());
        dados.put("cargo_nome", cargo.getNome());
        dados.put("quantidade_minima", alerta.getQuantidadeMinima());
        dados.put("ativo", alerta.getAtivo());
        return dados;
    }

    private void validarUsuario(Integer usuarioId) {
        if (usuarioId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Header Usuario-Id é obrigatório.");
        }

        usuarioRepository.findById(usuarioId)
                .filter(usuario -> Boolean.TRUE.equals(usuario.getAtivo()))
                .orElseThrow(UsuarioInexistenteOuInativoException::new);
    }

    private List<Cargo> buscarCargosDoUsuario(Integer usuarioId) {
        return usuarioCargoRepository.findByUsuarioId(usuarioId).stream()
                .map(UsuarioCargo::getCargo)
                .toList();
    }

    private Cargo resolverCargo(Integer usuarioId, Integer cargoIdInformado) {
        List<Cargo> cargos = buscarCargosDoUsuario(usuarioId);

        if (cargos.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Usuário não possui cargo vinculado.");
        }

        if (cargoIdInformado != null) {
            return cargos.stream()
                    .filter(cargo -> cargo.getId().equals(cargoIdInformado))
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "Usuário não possui acesso ao cargo informado."
                    ));
        }

        if (cargos.size() > 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Usuário possui mais de um cargo. Informe o cargoId."
            );
        }

        return cargos.get(0);
    }
}
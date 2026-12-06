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
import school.sptech.wmw_projeto_pi.exception.UsuarioInexistenteOuInativoException;
import school.sptech.wmw_projeto_pi.mapper.AlertaEstoqueBaixoMapper;
import school.sptech.wmw_projeto_pi.repository.AlertaEstoqueBaixoRepository;
import school.sptech.wmw_projeto_pi.repository.InsumoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioCargoRepository;
import school.sptech.wmw_projeto_pi.repository.UsuarioRepository;

import java.util.List;

@Service
public class AlertaEstoqueBaixoService {

    private final AlertaEstoqueBaixoRepository alertaRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioCargoRepository usuarioCargoRepository;
    private final InsumoRepository insumoRepository;

    public AlertaEstoqueBaixoService(
            AlertaEstoqueBaixoRepository alertaRepository,
            UsuarioRepository usuarioRepository,
            UsuarioCargoRepository usuarioCargoRepository,
            InsumoRepository insumoRepository) {
        this.alertaRepository = alertaRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioCargoRepository = usuarioCargoRepository;
        this.insumoRepository = insumoRepository;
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

        AlertaEstoqueBaixo alerta = alertaRepository
                .findByCargoIdAndInsumoId(cargo.getId(), insumo.getId())
                .orElseGet(() -> {
                    AlertaEstoqueBaixo novo = new AlertaEstoqueBaixo();
                    novo.setCargo(cargo);
                    novo.setInsumo(insumo);
                    novo.setAtivo(true);
                    return novo;
                });

        alerta.setQuantidadeMinima(dto.getQuantidadeMinima());
        return alertaRepository.save(alerta);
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

        alerta.setAtivo(ativo);
        return alertaRepository.save(alerta);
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
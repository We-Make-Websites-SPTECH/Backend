package school.sptech.wmw_projeto_pi.dto.interno;

import school.sptech.wmw_projeto_pi.entity.Cargo;
import school.sptech.wmw_projeto_pi.entity.Permissao;

import java.util.List;

public record CargoComPermissoesDto(Cargo cargo, List<Permissao> permissoes) {
}

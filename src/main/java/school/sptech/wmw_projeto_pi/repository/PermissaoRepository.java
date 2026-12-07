package school.sptech.wmw_projeto_pi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import school.sptech.wmw_projeto_pi.entity.Permissao;

import java.util.List;

public interface PermissaoRepository extends JpaRepository<Permissao, Integer> {

    List<Permissao> findAllByOrderByDescricaoAscIdAsc();

    List<Permissao> findByIdIn(List<Integer> ids);
}

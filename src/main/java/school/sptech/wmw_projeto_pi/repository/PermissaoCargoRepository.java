package school.sptech.wmw_projeto_pi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import school.sptech.wmw_projeto_pi.entity.PermissaoCargo;

import java.util.Collection;
import java.util.List;

public interface PermissaoCargoRepository extends JpaRepository<PermissaoCargo, Integer> {

    List<PermissaoCargo> findByCargoId(Integer cargoId);

    List<PermissaoCargo> findByCargoIdIn(Collection<Integer> cargoIds);

    void deleteByCargoId(Integer cargoId);
}

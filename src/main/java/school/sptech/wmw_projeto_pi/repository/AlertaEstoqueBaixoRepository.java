package school.sptech.wmw_projeto_pi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import school.sptech.wmw_projeto_pi.entity.AlertaEstoqueBaixo;

import java.util.List;
import java.util.Optional;

public interface AlertaEstoqueBaixoRepository extends JpaRepository<AlertaEstoqueBaixo, Integer> {

    Optional<AlertaEstoqueBaixo> findByCargoIdAndInsumoId(Integer cargoId, Integer insumoId);

    List<AlertaEstoqueBaixo> findByCargoIdIn(List<Integer> cargoIds);
}
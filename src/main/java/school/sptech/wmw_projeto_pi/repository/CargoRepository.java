package school.sptech.wmw_projeto_pi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import school.sptech.wmw_projeto_pi.entity.Cargo;

import java.util.List;
import java.util.Optional;

public interface CargoRepository extends JpaRepository<Cargo, Integer> {

    List<Cargo> findAllByOrderByNomeAscIdAsc();

    Optional<Cargo> findByNomeIgnoreCase(String nome);

    boolean existsByNomeIgnoreCase(String nome);

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, Integer id);
}

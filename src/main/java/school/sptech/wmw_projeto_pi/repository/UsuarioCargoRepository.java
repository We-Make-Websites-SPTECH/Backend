package school.sptech.wmw_projeto_pi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import school.sptech.wmw_projeto_pi.entity.UsuarioCargo;

import java.util.List;

public interface UsuarioCargoRepository extends JpaRepository<UsuarioCargo, Integer> {

    List<UsuarioCargo> findByUsuarioId(Integer usuarioId);
}
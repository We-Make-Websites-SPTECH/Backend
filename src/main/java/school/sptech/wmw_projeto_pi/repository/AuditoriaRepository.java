package school.sptech.wmw_projeto_pi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import school.sptech.wmw_projeto_pi.entity.Auditoria;

public interface AuditoriaRepository extends JpaRepository<Auditoria, Long> {
}

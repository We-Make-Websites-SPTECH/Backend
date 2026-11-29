package school.sptech.wmw_projeto_pi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import school.sptech.wmw_projeto_pi.entity.Auditoria;
import school.sptech.wmw_projeto_pi.enums.CategoriaAuditoriaEnum;

import java.time.LocalDateTime;
import java.util.List;

public interface AuditoriaRepository extends JpaRepository<Auditoria, Long> {
    @Query("""
        SELECT a FROM Auditoria a
        WHERE
            (:dataInicio IS NULL OR a.dataHora >= :dataInicio)
            AND (:dataFim IS NULL OR a.dataHora < :dataFim)
            AND (:usuarioId IS NULL OR a.usuarioId = :usuarioId)
            AND (:categoria IS NULL OR a.categoria = :categoria)
            AND (
                :busca IS NULL
                OR LOWER(a.usuarioNome) LIKE LOWER(CONCAT('%', :busca, '%'))
                OR LOWER(a.descricao) LIKE LOWER(CONCAT('%', :busca, '%'))
                OR LOWER(a.entidade) LIKE LOWER(CONCAT('%', :busca, '%'))
                OR LOWER(CAST(a.acao AS String)) LIKE LOWER(CONCAT('%', :busca, '%'))
            )
        ORDER BY a.dataHora DESC
    """)
    List<Auditoria> buscarComFiltros(
            @Param("dataInicio") LocalDateTime dataInicio,
            @Param("dataFim") LocalDateTime dataFim,
            @Param("usuarioId") Integer usuarioId,
            @Param("categoria") CategoriaAuditoriaEnum categoria,
            @Param("busca") String busca
    );
}

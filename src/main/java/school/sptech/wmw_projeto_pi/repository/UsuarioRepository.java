package school.sptech.wmw_projeto_pi.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import school.sptech.wmw_projeto_pi.entity.Usuario;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {
    Boolean existsByEmail(String email);

    Boolean existsByEmailIgnoreCase(String email);

    Boolean existsByEmailIgnoreCaseAndIdNot(String email, Integer id);

    Optional<Usuario> findByEmail(String email);

    Optional<Usuario> findByEmailIgnoreCase(String email);

    @Query("""
            select u from Usuario u
            where (:busca = '' or lower(u.nome) like lower(concat('%', :busca, '%'))
                or lower(u.email) like lower(concat('%', :busca, '%')))
              and (:ativo is null or u.ativo = :ativo)
            order by u.nome asc, u.id asc
            """)
    List<Usuario> buscar(@Param("busca") String busca, @Param("ativo") Boolean ativo);

    @Query("""
            select count(uc) from UsuarioCargo uc
            where lower(uc.cargo.nome) = lower(:nomeCargo)
              and uc.usuario.ativo = true
            """)
    long contarUsuariosAtivosPorCargo(@Param("nomeCargo") String nomeCargo);
}

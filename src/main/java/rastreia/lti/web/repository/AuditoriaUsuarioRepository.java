package rastreia.lti.web.repository;

import java.time.LocalDateTime;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import rastreia.lti.web.models.AuditoriaUsuario;

public interface AuditoriaUsuarioRepository extends JpaRepository<AuditoriaUsuario, Long> {
    @Query("""
            select a from AuditoriaUsuario a
            where (:usuario is null or a.usuarioId = :usuario)
              and (:acao = '' or a.acao = :acao)
              and a.ocorridoEm >= :inicio and a.ocorridoEm < :fim
            """)
    Page<AuditoriaUsuario> consultar(@Param("usuario") Long usuario, @Param("acao") String acao,
            @Param("inicio") LocalDateTime inicio, @Param("fim") LocalDateTime fim, Pageable pagina);
}

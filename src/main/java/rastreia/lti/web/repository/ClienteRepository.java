package rastreia.lti.web.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import rastreia.lti.web.models.Cliente;
import rastreia.lti.web.models.enums.Status_transporte;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    Optional<Cliente> findByUsuarioId(Long usuarioId);

    long countByUsuarioAtivoTrue();

    @Query("""
            select count(c) from Cliente c
            where exists (select t.id from Carga t where t.cliente = c and t.status = :status)
            """)
    long contarComCargaPorStatus(Status_transporte status);

    @Query("""
            select c from Cliente c
            where (:ativo is null or coalesce(c.usuario.ativo, false) = :ativo)
              and (:busca = '' or locate(lower(:busca), lower(c.razao_social)) > 0
                or locate(lower(:busca), lower(c.nome_fantasia)) > 0
                or locate(:busca, c.cpf) > 0
                or locate(:busca, c.cnpj) > 0)
            """)
    Page<Cliente> buscar(@Param("busca") String busca, @Param("ativo") Boolean ativo, Pageable pageable);
}

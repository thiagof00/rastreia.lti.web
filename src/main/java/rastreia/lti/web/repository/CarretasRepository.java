package rastreia.lti.web.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import rastreia.lti.web.models.Carreta;
import rastreia.lti.web.models.enums.Status_veiculo;

public interface CarretasRepository extends JpaRepository<Carreta, Long> {

    Page<Carreta> findAllByAtivo(boolean ativo, Pageable pageable);

    long countByAtivoTrueAndStatus(Status_veiculo status);

    long countByAtivoTrue();

    @Query("""
            select c from Carreta c
            where c.ativo = true and (:status is null or c.status = :status)
              and (:tipo = '' or c.tipo = :tipo)
              and (:busca = '' or locate(lower(:busca), lower(c.placa)) > 0
                or locate(lower(:busca), lower(c.tipo)) > 0)
            """)
    Page<Carreta> buscarAtivos(String busca, Status_veiculo status, String tipo, Pageable pageable);

    @Query("select distinct c.tipo from Carreta c where c.ativo = true and trim(c.tipo) <> '' order by c.tipo")
    List<String> listarTiposAtivos();

    Iterable<Carreta> findAllByAtivo(boolean ativo);

    Iterable<Carreta> findAllAtivoByStatus(Status_veiculo status);

}

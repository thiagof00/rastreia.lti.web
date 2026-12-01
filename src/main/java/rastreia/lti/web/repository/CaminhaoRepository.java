package rastreia.lti.web.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import rastreia.lti.web.models.Caminhao;
import rastreia.lti.web.models.enums.Status_veiculo;

public interface CaminhaoRepository extends JpaRepository<Caminhao, Long> {

    Page<Caminhao> findAllByAtivo(boolean ativo, Pageable pageable);

    long countByAtivoTrueAndStatus(Status_veiculo status);

    long countByAtivoTrue();

    @Query("""
            select c from Caminhao c
            where c.ativo = true and (:status is null or c.status = :status)
              and (:modelo = '' or c.modelo = :modelo)
              and (:busca = '' or locate(lower(:busca), lower(c.placa)) > 0
                or locate(lower(:busca), lower(c.marca)) > 0
                or locate(lower(:busca), lower(c.modelo)) > 0)
            """)
    Page<Caminhao> buscarAtivos(String busca, Status_veiculo status, String modelo, Pageable pageable);

    @Query("select distinct c.modelo from Caminhao c where c.ativo = true and trim(c.modelo) <> '' order by c.modelo")
    List<String> listarModelosAtivos();

    Iterable<Caminhao> findAllByAtivo(boolean ativo);

    Iterable<Caminhao> findAllAtivoByStatus(Status_veiculo status);

    Long countByAtivo(boolean ativo);
}

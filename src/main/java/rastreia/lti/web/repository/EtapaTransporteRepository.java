package rastreia.lti.web.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import rastreia.lti.web.models.EtapaTransporte;
import rastreia.lti.web.models.enums.Status_transporte;

public interface EtapaTransporteRepository extends JpaRepository<EtapaTransporte, Long> {

    long countByCargaStatus(Status_transporte status);

    Optional<EtapaTransporte> findFirstByCargaIdOrderByIdDesc(Long cargaId);

    @Query("""
            select e from EtapaTransporte e
            where e.carga.id <> :cargaId and e.carga.status = :status
              and (e.caminhao.id = :caminhaoId or e.carreta.id = :carretaId or e.motorista.id = :motoristaId)
              and not exists (
                  select posterior.id from EtapaTransporte posterior
                  where posterior.carga.id = e.carga.id and posterior.id > e.id
              )
            """)
    List<EtapaTransporte> buscarAlocacoesAtivas(Long cargaId, Status_transporte status, Long caminhaoId,
            Long carretaId, Long motoristaId);

    @EntityGraph(attributePaths = { "caminhao", "carreta", "motorista" })
    List<EtapaTransporte> findByCargaIdInOrderByIdAsc(Collection<Long> idsCarga);

    @EntityGraph(attributePaths = { "carga", "caminhao", "carreta", "motorista" })
    List<EtapaTransporte> findTop4ByOrderByIdDesc();
}

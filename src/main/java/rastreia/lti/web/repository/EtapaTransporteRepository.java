package rastreia.lti.web.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import rastreia.lti.web.models.EtapaTransporte;

public interface EtapaTransporteRepository extends JpaRepository<EtapaTransporte, Long> {

    Optional<EtapaTransporte> findFirstByCargaIdOrderByIdDesc(Long cargaId);

    @EntityGraph(attributePaths = { "caminhao", "carreta", "motorista" })
    List<EtapaTransporte> findByCargaIdInOrderByIdAsc(Collection<Long> idsCarga);

    @EntityGraph(attributePaths = { "carga", "caminhao", "carreta", "motorista" })
    List<EtapaTransporte> findTop4ByOrderByIdDesc();
}

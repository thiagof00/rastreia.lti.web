package rastreia.lti.web.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import rastreia.lti.web.models.EtapaTransporte;

public interface EtapaTransporteRepository extends JpaRepository<EtapaTransporte, Long> {

    Optional<EtapaTransporte> findFirstByCargaIdOrderByIdDesc(Long cargaId);
}

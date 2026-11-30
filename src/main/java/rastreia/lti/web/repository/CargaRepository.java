package rastreia.lti.web.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import rastreia.lti.web.models.Carga;
import rastreia.lti.web.models.enums.Status_transporte;

public interface CargaRepository extends JpaRepository<Carga, Long> {

    Page<Carga> findAllCargasByClienteId(Long id, Pageable pageable);

    List<Carga> findByClienteIdAndStatusOrderByCriadoEmDesc(Long idCliente, Status_transporte status);

    @EntityGraph(attributePaths = { "invoices", "notas", "pos", "etapas", "etapas.caminhao", "etapas.carreta",
            "etapas.motorista" })
    Optional<Carga> findByIdAndClienteId(Long id, Long clienteId);

    List<Carga> findByClienteIdOrderByCriadoEmDesc(Long idCliente);

    long countByStatus(Status_transporte status);

}

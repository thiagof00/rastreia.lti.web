package rastreia.lti.web.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

import rastreia.lti.web.models.Carga;
import rastreia.lti.web.models.enums.Status_transporte;

public interface CargaRepository extends JpaRepository<Carga, Long> {

    Page<Carga> findAllCargasByClienteId(Long id, Pageable pageable);

    Page<Carga> findByClienteUsuarioId(Long usuarioId, Pageable pageable);

    long countByClienteIdAndStatus(Long clienteId, Status_transporte status);

    long countByClienteUsuarioIdAndStatus(Long usuarioId, Status_transporte status);

    @EntityGraph(attributePaths = { "invoices", "notas", "pos" })
    List<Carga> findByClienteIdAndStatusOrderByCriadoEmDesc(Long idCliente, Status_transporte status);

    @EntityGraph(attributePaths = { "invoices", "notas", "pos", "etapas", "etapas.caminhao", "etapas.carreta",
            "etapas.motorista" })
    Optional<Carga> findByIdAndClienteId(Long id, Long clienteId);

    @EntityGraph(attributePaths = { "invoices", "notas", "pos" })
    List<Carga> findByClienteIdOrderByCriadoEmDesc(Long idCliente);

    long countByStatus(Status_transporte status);

    @EntityGraph(attributePaths = "cliente")
    Page<Carga> findByStatusOrderByIdDesc(Status_transporte status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Carga c where c.id = :id")
    Optional<Carga> buscarParaFinalizar(Long id);

    @Query("select distinct c.origem from Carga c where trim(c.origem) <> '' order by c.origem")
    List<String> listarOrigens();

    @Query("""
            select c from Carga c
            where (:status is null or c.status = :status)
              and (:origem = '' or c.origem = :origem)
            order by c.id desc
            """)
    List<Carga> buscarRecentes(Status_transporte status, String origem, Pageable pageable);

}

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
    Optional<Carga> buscarParaAlteracao(Long id);

    @Query("""
            select c from Carga c
            where (:status is null or c.status = :status)
              and (:id is null or c.id = :id)
              and (:busca = '' or locate(lower(:busca), lower(c.id_lti)) > 0
                or cast(c.id as String) = :busca
                or locate(lower(:busca), lower(c.origem)) > 0
                or locate(lower(:busca), lower(c.destino_final)) > 0
                or exists (select i.id from Carga transporte join transporte.invoices i
                    where transporte = c and locate(lower(:busca), lower(i.numero)) > 0)
                or exists (select p.id from Carga transporte join transporte.pos p
                    where transporte = c and locate(lower(:busca), lower(p.numero)) > 0)
                or exists (select n.id from Carga transporte join transporte.notas n
                    where transporte = c and locate(lower(:busca), lower(n.numero)) > 0)
                or exists (select e.id from EtapaTransporte e join e.motorista m
                    where e.carga = c and locate(lower(:busca),
                        lower(concat(coalesce(m.nome, ''), ' ', coalesce(m.sobrenome, '')))) > 0))
            """)
    Page<Carga> buscarNaListagem(String busca, Status_transporte status, Long id, Pageable pageable);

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

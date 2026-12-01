package rastreia.lti.web.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import rastreia.lti.web.models.Motorista;
import rastreia.lti.web.models.enums.Status_motorista;

public interface MotoristaRepository extends JpaRepository<Motorista, Long> {

    Page<Motorista> findAllByAtivo(boolean ativo, Pageable pageable);

    long countByAtivoTrueAndStatus(Status_motorista status);

    long countByAtivoTrue();

    @Query("""
            select m from Motorista m
            where m.ativo = true and (:status is null or m.status = :status)
              and (:busca = '' or locate(lower(:busca), lower(concat(coalesce(m.nome, ''), ' ', coalesce(m.sobrenome, '')))) > 0
                or locate(lower(:busca), m.cpf) > 0
                or locate(lower(:busca), lower(m.cnh)) > 0)
            """)
    Page<Motorista> buscarAtivos(String busca, Status_motorista status, Pageable pageable);

    Iterable<Motorista> findAllByAtivo(boolean ativo);

    Iterable<Motorista> findAllAtivoByStatus(Status_motorista status);

}

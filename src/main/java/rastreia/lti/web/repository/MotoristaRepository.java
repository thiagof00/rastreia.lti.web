package rastreia.lti.web.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import rastreia.lti.web.models.Motorista;
import rastreia.lti.web.models.enums.Status_motorista;

public interface MotoristaRepository extends JpaRepository<Motorista, Long> {

    Page<Motorista> findAllByAtivo(boolean ativo, Pageable pageable);

    Iterable<Motorista> findAllByAtivo(boolean ativo);

    Iterable<Motorista> findAllAtivoByStatus(Status_motorista status);

}

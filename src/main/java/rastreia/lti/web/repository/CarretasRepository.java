package rastreia.lti.web.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import rastreia.lti.web.models.Carreta;
import rastreia.lti.web.models.enums.Status_veiculo;

public interface CarretasRepository extends JpaRepository<Carreta, Long> {

    Page<Carreta> findAllByAtivo(boolean ativo, Pageable pageable);

    Iterable<Carreta> findAllByAtivo(boolean ativo);

    Iterable<Carreta> findAllAtivoByStatus(Status_veiculo status);

}

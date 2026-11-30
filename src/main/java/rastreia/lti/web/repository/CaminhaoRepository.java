package rastreia.lti.web.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import rastreia.lti.web.models.Caminhao;
import rastreia.lti.web.models.enums.Status_veiculo;

public interface CaminhaoRepository extends JpaRepository<Caminhao, Long> {

    Page<Caminhao> findAllByAtivo(boolean ativo, Pageable pageable);

    Iterable<Caminhao> findAllByAtivo(boolean ativo);

    Iterable<Caminhao> findAllAtivoByStatus(Status_veiculo status);

    Long countByAtivo(boolean ativo);
}

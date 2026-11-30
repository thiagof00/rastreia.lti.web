package rastreia.lti.web.service;

import jakarta.persistence.EntityExistsException;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rastreia.lti.web.models.records.CargaRequest;
import rastreia.lti.web.models.records.EtapaDTO;
import rastreia.lti.web.models.*;
import rastreia.lti.web.models.enums.Status_motorista;
import rastreia.lti.web.models.enums.Status_transporte;
import rastreia.lti.web.models.enums.Status_veiculo;
import rastreia.lti.web.repository.CaminhaoRepository;
import rastreia.lti.web.repository.CargaRepository;
import rastreia.lti.web.repository.CarretasRepository;
import rastreia.lti.web.repository.ClienteRepository;
import rastreia.lti.web.repository.MotoristaRepository;

import java.util.List;
import java.util.Objects;

@Service
public class CargaService {

    private final CargaRepository cargaRepository;
    private final ClienteRepository clienteRepository;
    private final CaminhaoRepository caminhaoRepository;
    private final CarretasRepository carretaRepository;
    private final MotoristaRepository motoristaRepository;

    public CargaService(CargaRepository cargaRepository, ClienteRepository clienteRepository,
            CaminhaoRepository caminhaoRepository, CarretasRepository carretaRepository,
            MotoristaRepository motoristaRepository) {
        this.cargaRepository = cargaRepository;
        this.clienteRepository = clienteRepository;
        this.caminhaoRepository = caminhaoRepository;
        this.motoristaRepository = motoristaRepository;
        this.carretaRepository = carretaRepository;

    }

    @Transactional
    public Carga cadastrar(CargaRequest req) {
        Carga carga = new Carga();
        carga.setCliente(clienteRepository.findById(req.idCliente())
                .orElseThrow(() -> new EntityNotFoundException("Cliente não encontrado: " + req.idCliente())));
        carga.setId_lti(req.idLti());
        carga.setOrigem(req.origem());
        carga.setDestino_final(req.destinoFinal());
        carga.setPeso_total(req.pesoTotal());
        carga.setLocalidade(req.origem());
        carga.setStatus(Status_transporte.EM_ANDAMENTO);

        limpar(req.numerosInvoice()).forEach(n -> carga.getInvoices().add(new Invoice(n)));
        limpar(req.numerosNfe()).forEach(n -> carga.getNotas().add(new Nfe(n)));
        limpar(req.numerosPo()).forEach(n -> carga.getPos().add(new Po(n)));

        if (req.etapas() != null) {
            req.etapas().forEach(e -> carga.addEtapa(montarEtapa(e, carga.getLocalidade())));
        }

        return cargaRepository.save(carga);
    }

    @Transactional(readOnly = true)
    public Page<Carga> listarPorCliente(Long idCliente, Pageable pageable) {
        return cargaRepository.findAllCargasByClienteId(idCliente, pageable);
    }

    @Transactional(readOnly = true)
    public Carga buscarPorId(Long id) {
        return cargaRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Carga não encontrada: " + id));
    }

    private EtapaTransporte montarEtapa(EtapaDTO e, String localidade) {
        EtapaTransporte etapa = new EtapaTransporte();
        etapa.setCaminhao(caminhaoRepository.findById(e.idCaminhao())
                .orElseThrow(() -> new EntityNotFoundException("Caminhão não encontrado: " + e.idCaminhao())));
        etapa.setMotorista(motoristaRepository.findById(e.idMotorista())
                .orElseThrow(() -> new EntityNotFoundException("Motorista não encontrado: " + e.idMotorista())));
        if (e.idCarreta() != null) {
            etapa.setCarreta(carretaRepository.findById(e.idCarreta())
                    .orElseThrow(() -> new EntityNotFoundException("Carreta não encontrada: " + e.idCarreta())));
        }
        etapa.setObservacoes(e.observacoes());
        etapa.setUltima_localidade(localidade);

        Caminhao caminhaoSetado = caminhaoRepository.findById(e.idCaminhao())
                .orElseThrow(() -> new EntityExistsException("Não foi possivel alterar o status do caminhão"));
        caminhaoSetado.setStatus(Status_veiculo.EM_VIAGEM);

        Carreta carretaSetada = carretaRepository.findById(e.idCarreta())
                .orElseThrow(() -> new EntityExistsException("Não foi possivel alterar o status da carreta"));
        carretaSetada.setStatus(Status_veiculo.EM_VIAGEM);

        Motorista motoristaSetado = motoristaRepository.findById(e.idMotorista())
                .orElseThrow(() -> new EntityExistsException("Não foi possivel alterar o status do motorista"));
        motoristaSetado.setStatus(Status_motorista.EM_VIAGEM);

        return etapa;
    }

    private List<String> limpar(List<String> numeros) {
        if (numeros == null) {
            return List.of();
        }
        return numeros.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(n -> !n.isEmpty())
                .distinct()
                .toList();
    }
}
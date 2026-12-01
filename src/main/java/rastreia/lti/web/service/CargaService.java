package rastreia.lti.web.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rastreia.lti.web.models.records.CargaRequest;
import rastreia.lti.web.models.records.EtapaDTO;
import rastreia.lti.web.models.records.NovaEtapaRequest;
import rastreia.lti.web.models.records.SolicitacaoCargaRequest;
import rastreia.lti.web.models.*;
import rastreia.lti.web.models.enums.Status_motorista;
import rastreia.lti.web.models.enums.Status_transporte;
import rastreia.lti.web.models.enums.Status_veiculo;
import rastreia.lti.web.repository.CaminhaoRepository;
import rastreia.lti.web.repository.CargaRepository;
import rastreia.lti.web.repository.CarretasRepository;
import rastreia.lti.web.repository.ClienteRepository;
import rastreia.lti.web.repository.EtapaTransporteRepository;
import rastreia.lti.web.repository.MotoristaRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class CargaService {

    private final CargaRepository cargaRepository;
    private final ClienteRepository clienteRepository;
    private final CaminhaoRepository caminhaoRepository;
    private final CarretasRepository carretaRepository;
    private final MotoristaRepository motoristaRepository;
    private final EtapaTransporteRepository etapaTransporteRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public CargaService(CargaRepository cargaRepository, ClienteRepository clienteRepository,
            CaminhaoRepository caminhaoRepository, CarretasRepository carretaRepository,
            MotoristaRepository motoristaRepository, EtapaTransporteRepository etapaTransporteRepository) {
        this.cargaRepository = cargaRepository;
        this.clienteRepository = clienteRepository;
        this.caminhaoRepository = caminhaoRepository;
        this.motoristaRepository = motoristaRepository;
        this.carretaRepository = carretaRepository;
        this.etapaTransporteRepository = etapaTransporteRepository;
    }

    @Transactional
    public void adicionarEtapa(Long idCarga, NovaEtapaRequest req) {
        Carga carga = buscarPorId(idCarga);

        if (carga.getStatus() != Status_transporte.EM_ANDAMENTO) {
            throw new IllegalStateException("A carga não está em andamento");
        }
        if (req.idCaminhao() == null || req.idMotorista() == null) {
            throw new IllegalArgumentException("Informe caminhão e motorista");
        }
        if (req.proximaParada() == null || req.proximaParada().isBlank()) {
            throw new IllegalArgumentException("Informe a próxima parada");
        }

        Optional<EtapaTransporte> anterior = etapaTransporteRepository.findFirstByCargaIdOrderByIdDesc(idCarga);

        Caminhao caminhao = caminhaoRepository.findById(req.idCaminhao())
                .orElseThrow(() -> new EntityNotFoundException("Caminhão não encontrado: " + req.idCaminhao()));
        Motorista motorista = motoristaRepository.findById(req.idMotorista())
                .orElseThrow(() -> new EntityNotFoundException("Motorista não encontrado: " + req.idMotorista()));
        Carreta carreta = req.idCarreta() == null ? null
                : carretaRepository.findById(req.idCarreta())
                        .orElseThrow(() -> new EntityNotFoundException("Carreta não encontrada: " + req.idCarreta()));

        Long caminhaoAnterior = anterior.map(EtapaTransporte::getCaminhao).map(Caminhao::getId).orElse(null);
        Long carretaAnterior = anterior.map(EtapaTransporte::getCarreta).map(Carreta::getId).orElse(null);
        Long motoristaAnterior = anterior.map(EtapaTransporte::getMotorista).map(Motorista::getId).orElse(null);

        boolean trocouCaminhao = !Objects.equals(caminhaoAnterior, caminhao.getId());
        boolean trocouCarreta = !Objects.equals(carretaAnterior, carreta != null ? carreta.getId() : null);
        boolean trocouMotorista = !Objects.equals(motoristaAnterior, motorista.getId());

        if (trocouCaminhao && caminhao.getStatus() != Status_veiculo.OCIOSO) {
            throw new IllegalStateException("Caminhão " + caminhao.getPlaca() + " indisponível");
        }
        if (trocouCarreta && carreta != null && carreta.getStatus() != Status_veiculo.OCIOSO) {
            throw new IllegalStateException("Carreta " + carreta.getPlaca() + " indisponível");
        }
        if (trocouMotorista && motorista.getStatus() != Status_motorista.OCIOSO) {
            throw new IllegalStateException("Motorista " + motorista.getNome() + " indisponível");
        }

        List<String> alteracoes = new ArrayList<>();

        if (trocouCaminhao) {
            alteracoes.add(alteracao("Caminhão",
                    anterior.map(EtapaTransporte::getCaminhao).map(Caminhao::getPlaca).orElse(null),
                    caminhao.getPlaca()));
            anterior.map(EtapaTransporte::getCaminhao).ifPresent(c -> c.setStatus(Status_veiculo.OCIOSO));
            caminhao.setStatus(Status_veiculo.EM_VIAGEM);
        }
        if (trocouCarreta) {
            alteracoes.add(alteracao("Carreta",
                    anterior.map(EtapaTransporte::getCarreta).map(Carreta::getPlaca).orElse(null),
                    carreta != null ? carreta.getPlaca() : null));
            anterior.map(EtapaTransporte::getCarreta).ifPresent(c -> c.setStatus(Status_veiculo.OCIOSO));
            if (carreta != null)
                carreta.setStatus(Status_veiculo.EM_VIAGEM);
        }
        if (trocouMotorista) {
            alteracoes.add(alteracao("Motorista",
                    anterior.map(EtapaTransporte::getMotorista).map(this::nomeCompleto).orElse(null),
                    nomeCompleto(motorista)));
            anterior.map(EtapaTransporte::getMotorista).ifPresent(m -> m.setStatus(Status_motorista.OCIOSO));
            motorista.setStatus(Status_motorista.EM_VIAGEM);
        }

        String observacoes = req.observacoes() == null ? "" : req.observacoes().trim();
        if (!alteracoes.isEmpty()) {
            String registro = "Alterações nesta etapa:\n- " + String.join("\n- ", alteracoes);
            observacoes = observacoes.isEmpty() ? registro : observacoes + "\n\n" + registro;
        }

        String localidade = anterior.map(EtapaTransporte::getProx_parada)
                .filter(p -> !p.isBlank())
                .orElse(carga.getLocalidade());

        EtapaTransporte etapa = new EtapaTransporte();
        etapa.setCaminhao(caminhao);
        etapa.setCarreta(carreta);
        etapa.setMotorista(motorista);
        etapa.setUltima_localidade(localidade);
        etapa.setProx_parada(req.proximaParada().trim());
        etapa.setObservacoes(observacoes.isEmpty() ? null : observacoes);

        carga.setLocalidade(etapa.getUltima_localidade());
        carga.addEtapa(etapa);
    }

    private String alteracao(String item, String antes, String depois) {
        return item + ": " + (antes != null ? antes : "nenhum") + " → " + (depois != null ? depois : "nenhum");
    }

    private String nomeCompleto(Motorista m) {
        return (m.getNome() + " " + Objects.toString(m.getSobrenome(), "")).trim();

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

    @Transactional
    public void solicitar(Usuario usuario, SolicitacaoCargaRequest req) {
        String origem = campo(req.origem(), "Origem", 20, true);
        String destino = campo(req.destinoFinal(), "Destino", 20, true);
        List<String> invoices = validarDocumentos(req.numerosInvoice(), "Invoice", true);
        List<String> pedidos = validarDocumentos(req.numerosPo(), "PO", true);
        List<String> notas = validarDocumentos(req.numerosNfe(), "Nota fiscal", false);

        Cliente cliente = usuario.getCliente();
        if (cliente == null) {
            cliente = clienteRepository.findByUsuarioId(usuario.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Seu usuário ainda não está vinculado a um cliente."));
        }

        Carga carga = new Carga();
        carga.setCliente(cliente);
        carga.setOrigem(origem);
        carga.setDestino_final(destino);
        carga.setLocalidade(origem);
        carga.setStatus(Status_transporte.ABERTO);
        invoices.forEach(numero -> carga.getInvoices().add(new Invoice(numero)));
        pedidos.forEach(numero -> carga.getPos().add(new Po(numero)));
        notas.forEach(numero -> carga.getNotas().add(new Nfe(numero)));
        cargaRepository.save(carga);
    }

    @Transactional
    public void finalizarSolicitacao(Long id, EtapaDTO etapa, String idLti, Double pesoTotal,
            List<String> numerosNfe) {
        Carga carga = cargaRepository.buscarParaFinalizar(id)
                .orElseThrow(() -> new EntityNotFoundException("Solicitação não encontrada."));
        if (carga.getStatus() != Status_transporte.ABERTO) {
            throw new IllegalStateException("Esta solicitação já foi processada.");
        }
        if (etapa.idCaminhao() == null || etapa.idMotorista() == null) {
            throw new IllegalArgumentException("Selecione o caminhão e o motorista.");
        }
        if (pesoTotal != null && (!Double.isFinite(pesoTotal) || pesoTotal < 0)) {
            throw new IllegalArgumentException("Informe um peso válido.");
        }
        String identificador = campo(idLti, "ID LTI", 20, false);
        List<String> notasNovas = validarDocumentos(numerosNfe, "Nota fiscal", false);

        Caminhao caminhao = entityManager.find(Caminhao.class, etapa.idCaminhao(), LockModeType.PESSIMISTIC_WRITE);
        Carreta carreta = etapa.idCarreta() == null ? null
                : entityManager.find(Carreta.class, etapa.idCarreta(), LockModeType.PESSIMISTIC_WRITE);
        Motorista motorista = entityManager.find(Motorista.class, etapa.idMotorista(), LockModeType.PESSIMISTIC_WRITE);
        if (caminhao == null || !Boolean.TRUE.equals(caminhao.getAtivo())
                || caminhao.getStatus() != Status_veiculo.OCIOSO) {
            throw new IllegalArgumentException("O caminhão selecionado está indisponível.");
        }
        if (etapa.idCarreta() != null && (carreta == null || !Boolean.TRUE.equals(carreta.getAtivo())
                || carreta.getStatus() != Status_veiculo.OCIOSO)) {
            throw new IllegalArgumentException("A carreta selecionada está indisponível.");
        }
        if (motorista == null || !Boolean.TRUE.equals(motorista.getAtivo())
                || motorista.getStatus() != Status_motorista.OCIOSO) {
            throw new IllegalArgumentException("O motorista selecionado está indisponível.");
        }

        EtapaTransporte inicial = montarEtapa(caminhao, carreta, motorista, etapa.observacoes(), carga.getOrigem());
        inicial.setProx_parada(carga.getDestino_final());
        carga.addEtapa(inicial);
        List<String> notasVinculadas = carga.getNotas().stream().map(Nfe::getNumero).toList();
        notasNovas.stream().filter(numero -> !notasVinculadas.contains(numero))
                .forEach(numero -> carga.getNotas().add(new Nfe(numero)));
        carga.setId_lti(identificador);
        carga.setPeso_total(pesoTotal);
        carga.setStatus(Status_transporte.EM_ANDAMENTO);
    }

    private List<String> validarDocumentos(List<String> valores, String nome, boolean obrigatorio) {
        List<String> numeros = limpar(valores);
        if (obrigatorio && numeros.isEmpty()) {
            throw new IllegalArgumentException("Informe ao menos um número para " + nome + ".");
        }
        numeros.forEach(numero -> campo(numero, nome, 50, true));
        return numeros;
    }

    private String campo(String valor, String nome, int maximo, boolean obrigatorio) {
        String texto = valor == null ? "" : valor.strip();
        if (texto.isEmpty()) {
            if (obrigatorio) {
                throw new IllegalArgumentException("Informe " + nome + ".");
            }
            return null;
        }
        if (texto.length() > maximo) {
            throw new IllegalArgumentException(nome + " deve ter até " + maximo + " caracteres.");
        }
        return texto;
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
        Caminhao caminhao = caminhaoRepository.findById(e.idCaminhao())
                .orElseThrow(() -> new EntityNotFoundException("Caminhão não encontrado: " + e.idCaminhao()));
        Motorista motorista = motoristaRepository.findById(e.idMotorista())
                .orElseThrow(() -> new EntityNotFoundException("Motorista não encontrado: " + e.idMotorista()));
        Carreta carreta = e.idCarreta() == null ? null : carretaRepository.findById(e.idCarreta())
                .orElseThrow(() -> new EntityNotFoundException("Carreta não encontrada: " + e.idCarreta()));
        return montarEtapa(caminhao, carreta, motorista, e.observacoes(), localidade);
    }

    private EtapaTransporte montarEtapa(Caminhao caminhao, Carreta carreta, Motorista motorista,
            String observacoes, String localidade) {
        EtapaTransporte etapa = new EtapaTransporte();
        etapa.setCaminhao(caminhao);
        etapa.setCarreta(carreta);
        etapa.setMotorista(motorista);
        etapa.setObservacoes(observacoes);
        etapa.setUltima_localidade(localidade);
        caminhao.setStatus(Status_veiculo.EM_VIAGEM);
        if (carreta != null) {
            carreta.setStatus(Status_veiculo.EM_VIAGEM);
        }
        motorista.setStatus(Status_motorista.EM_VIAGEM);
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

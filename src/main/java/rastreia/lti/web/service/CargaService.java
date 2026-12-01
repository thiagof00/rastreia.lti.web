package rastreia.lti.web.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import rastreia.lti.web.models.records.CargaRequest;
import rastreia.lti.web.models.records.EtapaDTO;
import rastreia.lti.web.models.records.NovaEtapaRequest;
import rastreia.lti.web.models.records.SolicitacaoCargaRequest;
import rastreia.lti.web.models.*;
import rastreia.lti.web.models.enums.Status_motorista;
import rastreia.lti.web.models.enums.Status_transporte;
import rastreia.lti.web.models.enums.Status_veiculo;
import rastreia.lti.web.repository.CargaRepository;
import rastreia.lti.web.repository.ClienteRepository;
import rastreia.lti.web.repository.EtapaTransporteRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

@Service
public class CargaService {

    private final CargaRepository cargaRepository;
    private final ClienteRepository clienteRepository;
    private final EtapaTransporteRepository etapaTransporteRepository;

    @PersistenceContext
    private EntityManager entityManager;

    public CargaService(CargaRepository cargaRepository, ClienteRepository clienteRepository,
            EtapaTransporteRepository etapaTransporteRepository) {
        this.cargaRepository = cargaRepository;
        this.clienteRepository = clienteRepository;
        this.etapaTransporteRepository = etapaTransporteRepository;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void adicionarEtapa(Long idCarga, NovaEtapaRequest req) {
        Carga carga = buscarParaAlteracao(idCarga);

        if (carga.getStatus() != Status_transporte.EM_ANDAMENTO) {
            throw new IllegalStateException("A carga não está em andamento");
        }
        if (req.idCaminhao() == null || req.idMotorista() == null) {
            throw new IllegalArgumentException("Informe caminhão e motorista");
        }
        String proximaParada = campo(req.proximaParada(), "a próxima parada", 100, true);

        Optional<EtapaTransporte> anterior = etapaTransporteRepository.findFirstByCargaIdOrderByIdDesc(idCarga);

        Caminhao caminhao = bloquear(Caminhao.class, req.idCaminhao());
        Carreta carreta = bloquear(Carreta.class, req.idCarreta());
        Motorista motorista = bloquear(Motorista.class, req.idMotorista());
        if (caminhao == null || motorista == null || (req.idCarreta() != null && carreta == null)) {
            throw new EntityNotFoundException("Caminhão, carreta ou motorista não encontrado.");
        }

        Long caminhaoAnterior = anterior.map(EtapaTransporte::getCaminhao).map(Caminhao::getId).orElse(null);
        Long carretaAnterior = anterior.map(EtapaTransporte::getCarreta).map(Carreta::getId).orElse(null);
        Long motoristaAnterior = anterior.map(EtapaTransporte::getMotorista).map(Motorista::getId).orElse(null);

        boolean trocouCaminhao = !Objects.equals(caminhaoAnterior, caminhao.getId());
        boolean trocouCarreta = !Objects.equals(carretaAnterior, carreta != null ? carreta.getId() : null);
        boolean trocouMotorista = !Objects.equals(motoristaAnterior, motorista.getId());

        if (trocouCaminhao && (!Boolean.TRUE.equals(caminhao.getAtivo()) || caminhao.getStatus() != Status_veiculo.OCIOSO)) {
            throw new IllegalStateException("Caminhão " + caminhao.getPlaca() + " indisponível");
        }
        if (trocouCarreta && carreta != null
                && (!Boolean.TRUE.equals(carreta.getAtivo()) || carreta.getStatus() != Status_veiculo.OCIOSO)) {
            throw new IllegalStateException("Carreta " + carreta.getPlaca() + " indisponível");
        }
        if (trocouMotorista
                && (!Boolean.TRUE.equals(motorista.getAtivo()) || motorista.getStatus() != Status_motorista.OCIOSO)) {
            throw new IllegalStateException("Motorista " + motorista.getNome() + " indisponível");
        }

        liberarRecursos(carga.getId(), trocouCaminhao ? caminhaoAnterior : null,
                trocouCarreta ? carretaAnterior : null, trocouMotorista ? motoristaAnterior : null);
        List<String> alteracoes = new ArrayList<>();

        if (trocouCaminhao) {
            alteracoes.add(alteracao("Caminhão",
                    anterior.map(EtapaTransporte::getCaminhao).map(Caminhao::getPlaca).orElse(null),
                    caminhao.getPlaca()));
            caminhao.setStatus(Status_veiculo.EM_VIAGEM);
        }
        if (trocouCarreta) {
            alteracoes.add(alteracao("Carreta",
                    anterior.map(EtapaTransporte::getCarreta).map(Carreta::getPlaca).orElse(null),
                    carreta != null ? carreta.getPlaca() : null));
            if (carreta != null)
                carreta.setStatus(Status_veiculo.EM_VIAGEM);
        }
        if (trocouMotorista) {
            alteracoes.add(alteracao("Motorista",
                    anterior.map(EtapaTransporte::getMotorista).map(this::nomeCompleto).orElse(null),
                    nomeCompleto(motorista)));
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
        etapa.setProx_parada(proximaParada);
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
        String proximaParada = campo(req.proximaParada(), "a próxima parada", 100, true);
        if (req.etapas() == null || req.etapas().size() != 1 || req.etapas().getFirst() == null) {
            throw new IllegalArgumentException("Informe os dados da etapa inicial.");
        }

        Carga carga = new Carga();
        atualizarDados(carga, req);
        carga.setLocalidade(Optional.ofNullable(campo(req.localidade(), "Localidade atual", 100, false))
                .orElse(carga.getOrigem()));
        carga.setStatus(Status_transporte.EM_ANDAMENTO);
        carga.addEtapa(montarEtapaInicial(req.etapas().getFirst(), carga.getLocalidade(), proximaParada));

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
            List<String> numerosNfe, String proximaParada) {
        Carga carga = buscarParaAlteracao(id);
        if (carga.getStatus() != Status_transporte.ABERTO) {
            throw new IllegalStateException("Esta solicitação já foi processada.");
        }
        validarPeso(pesoTotal);
        String identificador = campo(idLti, "ID LTI", 20, false);
        String parada = campo(proximaParada, "a próxima parada", 100, true);
        List<String> notasNovas = validarDocumentos(numerosNfe, "Nota fiscal", false);

        carga.addEtapa(montarEtapaInicial(etapa, carga.getOrigem(), parada));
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

    @Transactional
    public void editar(Long id, Long etapaId, CargaRequest req) {
        Carga carga = buscarParaAlteracao(id);
        EtapaTransporte atual = etapaTransporteRepository.findFirstByCargaIdOrderByIdDesc(id).orElse(null);
        boolean editarLocalidade = req.localidade() != null || etapaId != null;
        Long etapaAtualId = atual == null ? null : atual.getId();
        if (editarLocalidade && (carga.getStatus() != Status_transporte.EM_ANDAMENTO
                || !Objects.equals(etapaId, etapaAtualId))) {
            throw new IllegalStateException("A etapa da carga mudou. Confira os dados atualizados antes de editar.");
        }
        atualizarDados(carga, req);
        if (editarLocalidade) {
            String localidade = Optional.ofNullable(campo(req.localidade(), "Localidade atual", 100, false))
                    .orElse(carga.getOrigem());
            carga.setLocalidade(localidade);
            if (atual != null) {
                atual.setUltima_localidade(localidade);
                atual.setProx_parada(campo(req.proximaParada(), "Próxima parada", 100, false));
            }
        } else if (carga.getStatus() == Status_transporte.ENTREGUE) {
            carga.setLocalidade(carga.getDestino_final());
            if (atual != null) {
                atual.setUltima_localidade(carga.getDestino_final());
            }
        } else if (carga.getStatus() == Status_transporte.ABERTO) {
            carga.setLocalidade(carga.getOrigem());
        }
    }

    private void atualizarDados(Carga carga, CargaRequest req) {
        if (req.idCliente() == null) {
            throw new IllegalArgumentException("Selecione um cliente.");
        }
        carga.setCliente(clienteRepository.findById(req.idCliente())
                .orElseThrow(() -> new EntityNotFoundException("Cliente não encontrado.")));
        carga.setId_lti(campo(req.idLti(), "ID LTI", 20, false));
        carga.setOrigem(campo(req.origem(), "Origem", 20, true));
        carga.setDestino_final(campo(req.destinoFinal(), "Destino", 20, true));
        validarPeso(req.pesoTotal());
        carga.setPeso_total(req.pesoTotal());
        atualizarDocumentos(carga.getInvoices(), validarDocumentos(req.numerosInvoice(), "Invoice", false),
                Invoice::getNumero, Invoice::new);
        atualizarDocumentos(carga.getNotas(), validarDocumentos(req.numerosNfe(), "Nota fiscal", false),
                Nfe::getNumero, Nfe::new);
        atualizarDocumentos(carga.getPos(), validarDocumentos(req.numerosPo(), "PO", false),
                Po::getNumero, Po::new);
    }

    private <T> void atualizarDocumentos(Set<T> documentos, List<String> numeros,
            Function<T, String> numero, Function<String, T> criar) {
        documentos.removeIf(documento -> !numeros.contains(numero.apply(documento)));
        List<String> existentes = documentos.stream().map(numero).toList();
        numeros.stream().filter(valor -> !existentes.contains(valor))
                .forEach(valor -> documentos.add(criar.apply(valor)));
    }

    private void validarPeso(Double pesoTotal) {
        if (pesoTotal != null && (!Double.isFinite(pesoTotal) || pesoTotal < 0)) {
            throw new IllegalArgumentException("Informe um peso válido.");
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void concluir(Long id) {
        Carga carga = buscarParaAlteracao(id);
        if (carga.getStatus() != Status_transporte.EM_ANDAMENTO) {
            throw new IllegalStateException("Somente cargas em andamento podem ser concluídas.");
        }
        EtapaTransporte etapa = etapaTransporteRepository.findFirstByCargaIdOrderByIdDesc(id)
                .orElseThrow(() -> new IllegalStateException("A carga não tem uma etapa registrada."));
        liberarRecursos(carga, etapa);
        carga.setStatus(Status_transporte.ENTREGUE);
        carga.setLocalidade(carga.getDestino_final());
        etapa.setUltima_localidade(carga.getDestino_final());
        etapa.setProx_parada(null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void excluir(Long id) {
        Carga carga = buscarParaAlteracao(id);
        if (carga.getEtapas().size() != 1) {
            throw new IllegalStateException("Só é possível excluir uma carga com exatamente uma etapa.");
        }
        if (carga.getStatus() == Status_transporte.EM_ANDAMENTO) {
            liberarRecursos(carga, carga.getEtapas().getFirst());
        }
        cargaRepository.delete(carga);
    }

    private Carga buscarParaAlteracao(Long id) {
        return cargaRepository.buscarParaAlteracao(id)
                .orElseThrow(() -> new EntityNotFoundException("Carga não encontrada."));
    }

    private void liberarRecursos(Carga carga, EtapaTransporte etapa) {
        Long caminhaoId = etapa.getCaminhao() == null ? null : etapa.getCaminhao().getId();
        Long carretaId = etapa.getCarreta() == null ? null : etapa.getCarreta().getId();
        Long motoristaId = etapa.getMotorista() == null ? null : etapa.getMotorista().getId();
        liberarRecursos(carga.getId(), caminhaoId, carretaId, motoristaId);
    }

    private void liberarRecursos(Long cargaId, Long caminhaoId, Long carretaId, Long motoristaId) {
        if (caminhaoId == null && carretaId == null && motoristaId == null) {
            return;
        }
        Caminhao caminhao = bloquear(Caminhao.class, caminhaoId);
        Carreta carreta = bloquear(Carreta.class, carretaId);
        Motorista motorista = bloquear(Motorista.class, motoristaId);
        // Leia as alocações depois do bloqueio para considerar conclusões recém-confirmadas.
        List<EtapaTransporte> outras = etapaTransporteRepository.buscarAlocacoesAtivas(
                cargaId, Status_transporte.EM_ANDAMENTO, caminhaoId, carretaId, motoristaId);
        if (caminhao != null && caminhao.getStatus() == Status_veiculo.EM_VIAGEM
                && outras.stream().noneMatch(e -> e.getCaminhao() != null && caminhaoId.equals(e.getCaminhao().getId()))) {
            caminhao.setStatus(Status_veiculo.OCIOSO);
        }
        if (carreta != null && carreta.getStatus() == Status_veiculo.EM_VIAGEM
                && outras.stream().noneMatch(e -> e.getCarreta() != null && carretaId.equals(e.getCarreta().getId()))) {
            carreta.setStatus(Status_veiculo.OCIOSO);
        }
        if (motorista != null && motorista.getStatus() == Status_motorista.EM_VIAGEM
                && outras.stream().noneMatch(e -> e.getMotorista() != null && motoristaId.equals(e.getMotorista().getId()))) {
            motorista.setStatus(Status_motorista.OCIOSO);
        }
    }

    private <T> T bloquear(Class<T> tipo, Long id) {
        return id == null ? null : entityManager.find(tipo, id, LockModeType.PESSIMISTIC_WRITE);
    }

    private EtapaTransporte montarEtapaInicial(EtapaDTO etapa, String localidade, String proximaParada) {
        if (etapa.idCaminhao() == null || etapa.idMotorista() == null) {
            throw new IllegalArgumentException("Selecione o caminhão e o motorista.");
        }

        Caminhao caminhao = bloquear(Caminhao.class, etapa.idCaminhao());
        Carreta carreta = bloquear(Carreta.class, etapa.idCarreta());
        Motorista motorista = bloquear(Motorista.class, etapa.idMotorista());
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

        EtapaTransporte inicial = new EtapaTransporte();
        inicial.setCaminhao(caminhao);
        inicial.setCarreta(carreta);
        inicial.setMotorista(motorista);
        inicial.setObservacoes(etapa.observacoes());
        inicial.setUltima_localidade(localidade);
        inicial.setProx_parada(proximaParada);
        caminhao.setStatus(Status_veiculo.EM_VIAGEM);
        if (carreta != null) {
            carreta.setStatus(Status_veiculo.EM_VIAGEM);
        }
        motorista.setStatus(Status_motorista.EM_VIAGEM);
        return inicial;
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

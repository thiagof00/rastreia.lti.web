package rastreia.lti.web.controllers;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;
import rastreia.lti.web.models.Caminhao;
import rastreia.lti.web.models.Carga;
import rastreia.lti.web.models.Carreta;
import rastreia.lti.web.models.EtapaTransporte;
import rastreia.lti.web.models.Invoice;
import rastreia.lti.web.models.Motorista;
import rastreia.lti.web.models.Nfe;
import rastreia.lti.web.models.Po;
import rastreia.lti.web.models.Usuario;
import rastreia.lti.web.models.enums.Status_transporte;
import rastreia.lti.web.models.records.SolicitacaoCargaRequest;
import rastreia.lti.web.repository.CargaRepository;
import rastreia.lti.web.repository.EtapaTransporteRepository;
import rastreia.lti.web.service.AutenticacaoService;
import rastreia.lti.web.service.CargaService;
import rastreia.lti.web.service.LimitadorDeRequisicoes;

@RestController
@RequestMapping("/api")
public class RestAppController {

    private final AutenticacaoService autenticacaoService;
    private final LimitadorDeRequisicoes limitadorDeRequisicoes;

    @Autowired
    CargaRepository cargaRepository;

    @Autowired
    EtapaTransporteRepository etapaTransporteRepository;

    @Autowired
    CargaService cargaService;

    public record LoginRequest(String usuario, String senha) {

    }

    public record TokenResponse(String token) {

    }

    public record CargaDTO(
            Long id,
            String idLti,
            String origem,
            String destinoFinal,
            Double pesoTotal,
            String localidade,
            Status_transporte status,
            LocalDateTime criadoEm,
            LocalDateTime atualizadoEm,
            List<String> invoices,
            List<NotaDTO> notas,
            List<String> pedidos) {

        public static CargaDTO from(Carga c) {
            return new CargaDTO(
                    c.getId(),
                    c.getId_lti(),
                    c.getOrigem(),
                    c.getDestino_final(),
                    c.getPeso_total(),
                    c.getLocalidade(),
                    c.getStatus(),
                    c.getCriadoEm(),
                    c.getAtualizadoEm(),
                    c.getInvoices().stream().map(Invoice::getNumero).toList(),
                    c.getNotas().stream().map(NotaDTO::from).toList(),
                    c.getPos().stream().map(Po::getNumero).toList());
        }
    }

    public record CaminhaoDTO(String placa, String marca, String modelo) {

        public static CaminhaoDTO from(Caminhao c) {
            return c == null ? null : new CaminhaoDTO(c.getPlaca(), c.getMarca(), c.getModelo());
        }
    }

    public record CarretaDTO(String placa, String tipo, Double pesoMax, Double metragem) {

        public static CarretaDTO from(Carreta c) {
            return c == null ? null : new CarretaDTO(c.getPlaca(), c.getTipo(), c.getPesoMax(), c.getMetragem());
        }
    }

    public record MotoristaDTO(String nome, String sobrenome) {

        public static MotoristaDTO from(Motorista m) {
            return m == null ? null : new MotoristaDTO(m.getNome(), m.getSobrenome());
        }
    }

    public record NotaDTO(String numero, String serie) {

        public static NotaDTO from(Nfe n) {
            return new NotaDTO(n.getNumero(), n.getSerie());
        }
    }

    public record EtapaDTO(
            Long id,
            CaminhaoDTO caminhao,
            CarretaDTO carreta,
            MotoristaDTO motorista,
            String proximaParada,
            String ultimaLocalidade,
            String observacoes,
            LocalDateTime criadoEm,
            LocalDateTime atualizadoEm) {

        public static EtapaDTO from(EtapaTransporte e) {
            return new EtapaDTO(
                    e.getId(),
                    CaminhaoDTO.from(e.getCaminhao()),
                    CarretaDTO.from(e.getCarreta()),
                    MotoristaDTO.from(e.getMotorista()),
                    e.getProx_parada(),
                    e.getUltima_localidade(),
                    e.getObservacoes(),
                    e.getCriadoEm(),
                    e.getAtualizadoEm());
        }
    }

    public record CargaDetalheDTO(
            Long id,
            String idLti,
            String origem,
            String destinoFinal,
            Double pesoTotal,
            String localidade,
            Status_transporte status,
            LocalDateTime criadoEm,
            LocalDateTime atualizadoEm,
            List<String> invoices,
            List<NotaDTO> notas,
            List<String> pedidos,
            List<EtapaDTO> etapas) {

        public static CargaDetalheDTO from(Carga c, List<EtapaTransporte> etapas) {
            return new CargaDetalheDTO(
                    c.getId(),
                    c.getId_lti(),
                    c.getOrigem(),
                    c.getDestino_final(),
                    c.getPeso_total(),
                    c.getLocalidade(),
                    c.getStatus(),
                    c.getCriadoEm(),
                    c.getAtualizadoEm(),
                    c.getInvoices().stream().map(Invoice::getNumero).toList(),
                    c.getNotas().stream().map(NotaDTO::from).toList(),
                    c.getPos().stream().map(Po::getNumero).toList(),
                    etapas.stream().map(EtapaDTO::from).toList());
        }
    }

    public RestAppController(AutenticacaoService autenticacaoService, LimitadorDeRequisicoes limitadorDeRequisicoes) {
        this.autenticacaoService = autenticacaoService;
        this.limitadorDeRequisicoes = limitadorDeRequisicoes;
    }

    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@RequestBody LoginRequest req, HttpServletRequest request) {
        if (limitadorDeRequisicoes.excedeuLimite(GeralController.obterIp(request))) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
        }
        if (req.usuario() == null || req.usuario().isBlank() || req.senha() == null || req.senha().isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        if (autenticacaoService.estaBloqueado(req.usuario())) {
            return ResponseEntity.status(HttpStatus.LOCKED).build();
        }

        String token = autenticacaoService.login(req.usuario(), req.senha());

        if (token == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        return ResponseEntity.ok(new TokenResponse(token));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader("Authorization") String header) {
        autenticacaoService.logout(header.substring(7).trim());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/cargas")
    public List<CargaDTO> minhasCargas(
            @RequestParam(required = false) Status_transporte status,
            HttpServletRequest request) {

        Long idCliente = idClienteLogado(request);

        List<Carga> cargas = status == null
                ? cargaRepository.findByClienteIdOrderByCriadoEmDesc(idCliente)
                : cargaRepository.findByClienteIdAndStatusOrderByCriadoEmDesc(idCliente, status);

        return cargas.stream().map(CargaDTO::from).toList();
    }

    @PostMapping("/cargas/solicitar")
    public ResponseEntity<?> solicitarCarga(
            @RequestBody SolicitacaoCargaRequest req,
            HttpServletRequest request) {
        Usuario usuario = (Usuario) request.getAttribute("usuarioLogado");
        try {
            cargaService.solicitar(usuario, req);
            return ResponseEntity.status(HttpStatus.CREATED).build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @GetMapping("/cargas/{id}")
    public CargaDetalheDTO detalhe(@PathVariable Long id, HttpServletRequest request) {
        Carga carga = cargaRepository.findByIdAndClienteId(id, idClienteLogado(request))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        List<EtapaTransporte> etapas = etapaTransporteRepository.findByCargaIdInOrderByIdAsc(List.of(carga.getId()));
        return CargaDetalheDTO.from(carga, etapas);
    }

    private Long idClienteLogado(HttpServletRequest request) {
        Usuario usuario = (Usuario) request.getAttribute("usuarioLogado");
        return usuario.getCliente().getId();
    }

}

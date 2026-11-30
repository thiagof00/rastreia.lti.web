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
import rastreia.lti.web.models.Carga;
import rastreia.lti.web.models.Usuario;
import rastreia.lti.web.models.enums.Status_transporte;
import rastreia.lti.web.repository.CargaRepository;
import rastreia.lti.web.service.AutenticacaoService;
import rastreia.lti.web.service.LimitadorDeRequisicoes;

@RestController
@RequestMapping("/api")
public class RestAppController {

    private final AutenticacaoService autenticacaoService;
    private final LimitadorDeRequisicoes limitadorDeRequisicoes;

    @Autowired
    CargaRepository cargaRepository;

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
            Status_transporte status,
            LocalDateTime criadoEm,
            LocalDateTime atualizadoEm) {

        public static CargaDTO from(Carga c) {
            return new CargaDTO(
                    c.getId(),
                    c.getId_lti(),
                    c.getOrigem(),
                    c.getDestino_final(),
                    c.getPeso_total(),
                    c.getStatus(),
                    c.getCriadoEm(),
                    c.getAtualizadoEm());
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

    @GetMapping("/{id}")
    public CargaDTO detalhe(@PathVariable Long id, HttpServletRequest request) {
        return cargaRepository.findByIdAndClienteId(id, idClienteLogado(request))
                .map(CargaDTO::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Long idClienteLogado(HttpServletRequest request) {
        Usuario usuario = (Usuario) request.getAttribute("usuarioLogado");
        return usuario.getCliente().getId();
    }

}

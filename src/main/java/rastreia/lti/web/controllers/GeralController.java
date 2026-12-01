package rastreia.lti.web.controllers;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import rastreia.lti.web.interceptor.AutenticacaoInterceptor;
import rastreia.lti.web.models.Carga;
import rastreia.lti.web.models.Cliente;
import rastreia.lti.web.models.EtapaTransporte;
import rastreia.lti.web.models.TipoUsuario;
import rastreia.lti.web.models.Usuario;
import rastreia.lti.web.models.enums.Status_transporte;
import rastreia.lti.web.repository.CargaRepository;
import rastreia.lti.web.repository.EtapaTransporteRepository;
import rastreia.lti.web.repository.MotoristaRepository;
import rastreia.lti.web.service.AutenticacaoService;
import rastreia.lti.web.service.LimitadorDeRequisicoes;

@Controller
public class GeralController {

    private final AutenticacaoService autenticacaoService;
    private final LimitadorDeRequisicoes limitadorDeRequisicoes;
    private final CargaRepository cargaRepository;
    private final EtapaTransporteRepository etapaTransporteRepository;
    private final MotoristaRepository motoristaRepository;

    public GeralController(AutenticacaoService autenticacaoService, LimitadorDeRequisicoes limitadorDeRequisicoes,
            CargaRepository cargaRepository, EtapaTransporteRepository etapaTransporteRepository,
            MotoristaRepository motoristaRepository) {
        this.autenticacaoService = autenticacaoService;
        this.limitadorDeRequisicoes = limitadorDeRequisicoes;
        this.cargaRepository = cargaRepository;
        this.etapaTransporteRepository = etapaTransporteRepository;
        this.motoristaRepository = motoristaRepository;
    }

    @GetMapping("/dashboard")
    public ModelAndView dashboard(@RequestParam(required = false) Status_transporte status,
            @RequestParam(defaultValue = "") String origem) {
        ModelAndView mv = new ModelAndView("dashboard");
        mv.addObject("paginaAtiva", "dashboard");
        mv.addObject("totalCargas", cargaRepository.count());
        mv.addObject("totalEmTransito", cargaRepository.countByStatus(Status_transporte.EM_ANDAMENTO));
        mv.addObject("totalConcluidas", cargaRepository.countByStatus(Status_transporte.ENTREGUE));
        mv.addObject("statusSelecionado", status);
        mv.addObject("origemSelecionada", origem);
        mv.addObject("origens", cargaRepository.listarOrigens());
        mv.addObject("cargas", cargaRepository.buscarRecentes(status, origem, PageRequest.of(0, 5)));
        mv.addObject("etapas", etapaTransporteRepository.findTop4ByOrderByIdDesc());
        mv.addObject("motoristas", motoristaRepository.findAllByAtivo(true,
                PageRequest.of(0, 6, Sort.by(Sort.Direction.DESC, "id"))).getContent());
        return mv;
    }

    @GetMapping("/relatorios")
    public ModelAndView indexRelatorios() {
        ModelAndView mv = new ModelAndView("relatorios");
        mv.addObject("paginaAtiva", "relatorios");

        return mv;
    }

    @GetMapping(AutenticacaoInterceptor.CAMINHO_CLIENTE)
    public ModelAndView minhasCargas(@RequestAttribute Usuario usuarioLogado,
            @RequestParam(defaultValue = "1") int pagina) {
        if (usuarioLogado.getTipo_usuario() != TipoUsuario.CLIENTE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        int numeroPagina = Math.max(1, pagina);
        PageRequest paginacao = PageRequest.of(numeroPagina - 1, 10, Sort.by(Sort.Direction.DESC, "id"));
        Cliente cliente = usuarioLogado.getCliente();
        Page<Carga> cargas = cliente == null
                ? cargaRepository.findByClienteUsuarioId(usuarioLogado.getId(), paginacao)
                : cargaRepository.findAllCargasByClienteId(cliente.getId(), paginacao);
        int ultimaPagina = Math.max(1, cargas.getTotalPages());
        if (numeroPagina > ultimaPagina) {
            return new ModelAndView("redirect:" + AutenticacaoInterceptor.CAMINHO_CLIENTE + "?pagina=" + ultimaPagina);
        }

        List<Long> idsCargas = cargas.stream().map(Carga::getId).toList();
        Map<Long, List<EtapaTransporte>> etapasPorCarga = idsCargas.isEmpty() ? Map.of()
                : etapaTransporteRepository.findByCargaIdInOrderByIdAsc(idsCargas).stream()
                        .collect(Collectors.groupingBy(etapa -> etapa.getCarga().getId()));

        ModelAndView mv = new ModelAndView("minhas-cargas");
        mv.addObject("paginaAtiva", "minhas-cargas");
        mv.addObject("totalCargas", cargas.getTotalElements());
        mv.addObject("totalEmTransito", contarCargasDoCliente(usuarioLogado, cliente, Status_transporte.EM_ANDAMENTO));
        mv.addObject("totalConcluidas", contarCargasDoCliente(usuarioLogado, cliente, Status_transporte.ENTREGUE));
        mv.addObject("etapasPorCarga", etapasPorCarga);
        mv.addObject("paginaCargas", cargas);
        mv.addObject("numeroPagina", numeroPagina);
        return mv;
    }

    private long contarCargasDoCliente(Usuario usuario, Cliente cliente, Status_transporte status) {
        return cliente == null ? cargaRepository.countByClienteUsuarioIdAndStatus(usuario.getId(), status)
                : cargaRepository.countByClienteIdAndStatus(cliente.getId(), status);
    }

    @GetMapping("/")
    public ModelAndView login() {
        return new ModelAndView("login");
    }

    @PostMapping("/login")
    public String autenticar(
            @RequestParam String usuario,
            @RequestParam String password,
            HttpServletRequest request,
            HttpServletResponse response) {

        String ip = obterIp(request);

        if (limitadorDeRequisicoes.excedeuLimite(ip)) {
            return "redirect:/?erro=muitas_tentativas";
        }

        if (usuario.isBlank() || password.isBlank()) {
            return "redirect:/?erro";
        }

        if (autenticacaoService.estaBloqueado(usuario)) {
            return "redirect:/?erro=bloqueado";
        }

        String token = autenticacaoService.login(usuario, password);

        if (token == null) {
            return "redirect:/?erro";
        }

        Cookie cookie = new Cookie(AutenticacaoInterceptor.NOME_COOKIE, token);
        cookie.setHttpOnly(true);
        cookie.setSecure(false);
        cookie.setPath("/");
        cookie.setMaxAge(8 * 60 * 60);
        response.addCookie(cookie);

        return "redirect:/dashboard";
    }

    @GetMapping("/logout")
    public String logout(HttpServletRequest request, HttpServletResponse response) {
        String token = null;

        if (request.getCookies() != null) {
            for (Cookie cookie : request.getCookies()) {
                if (AutenticacaoInterceptor.NOME_COOKIE.equals(cookie.getName())) {
                    token = cookie.getValue();
                }
            }
        }

        autenticacaoService.logout(token);

        Cookie cookie = new Cookie(AutenticacaoInterceptor.NOME_COOKIE, "");
        cookie.setHttpOnly(true);
        cookie.setSecure(false);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);

        return "redirect:/";
    }

    static String obterIp(HttpServletRequest request) {
        String cfIp = request.getHeader("CF-Connecting-IP");
        if (cfIp != null && !cfIp.isBlank()) {
            return cfIp;
        }

        String forwardedFor = request.getHeader("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isBlank()) {
            return forwardedFor.split(",")[0].trim();
        }

        return request.getRemoteAddr();
    }
}

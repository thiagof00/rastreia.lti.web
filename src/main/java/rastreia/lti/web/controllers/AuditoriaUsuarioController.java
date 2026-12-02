package rastreia.lti.web.controllers;

import java.time.LocalDate;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import rastreia.lti.web.models.TipoUsuario;
import rastreia.lti.web.models.Usuario;
import rastreia.lti.web.repository.AuditoriaUsuarioRepository;

@Controller
public class AuditoriaUsuarioController {
    private final AuditoriaUsuarioRepository auditoria;

    public AuditoriaUsuarioController(AuditoriaUsuarioRepository auditoria) {
        this.auditoria = auditoria;
    }

    @GetMapping("/auditoria-usuarios")
    public String consultar(@RequestAttribute(name = "usuarioLogado", required = false) Usuario logado,
            @RequestParam(required = false) Long usuario,
            @RequestParam(defaultValue = "") String acao,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(defaultValue = "0") int pagina, Model model) {
        if (logado == null || !Boolean.TRUE.equals(logado.getAtivo()) || logado.getTipo_usuario() != TipoUsuario.DEV) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        LocalDate primeiroDia = inicio == null ? LocalDate.of(1000, 1, 1) : inicio;
        LocalDate ultimoDia = fim == null ? LocalDate.of(9998, 12, 31) : fim;
        model.addAttribute("paginaAtiva", "auditoria");
        model.addAttribute("usuario", usuario);
        model.addAttribute("acao", acao);
        model.addAttribute("inicio", inicio);
        model.addAttribute("fim", fim);
        if (ultimoDia.isBefore(primeiroDia) || primeiroDia.getYear() < 1000 || ultimoDia.getYear() > 9998) {
            model.addAttribute("erroPeriodo", "Informe um intervalo de datas válido.");
            return "usuarios/auditoria";
        }
        var ordem = Sort.by(Sort.Direction.DESC, "ocorridoEm", "id");
        model.addAttribute("eventos", auditoria.consultar(usuario, acao, primeiroDia.atStartOfDay(),
                ultimoDia.plusDays(1).atStartOfDay(), PageRequest.of(Math.max(0, pagina), 20, ordem)));
        return "usuarios/auditoria";
    }
}

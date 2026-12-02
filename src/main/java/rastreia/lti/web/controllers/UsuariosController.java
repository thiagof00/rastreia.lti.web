package rastreia.lti.web.controllers;

import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpSession;
import rastreia.lti.web.models.TipoUsuario;
import rastreia.lti.web.models.Usuario;
import rastreia.lti.web.repository.UsuarioRepository;
import rastreia.lti.web.service.UsuarioService;

@Controller
public class UsuariosController {

    private static final String TOKEN_CADASTRO = "tokenCadastroUsuario";
    private final UsuarioService usuarioService;
    private final UsuarioRepository usuarioRepository;

    public UsuariosController(UsuarioService usuarioService, UsuarioRepository usuarioRepository) {
        this.usuarioService = usuarioService;
        this.usuarioRepository = usuarioRepository;
    }

    @GetMapping("/usuarios")
    public ModelAndView index(
            @RequestAttribute(name = "usuarioLogado", required = false) Usuario usuarioLogado,
            @RequestParam(name = "pagina", defaultValue = "1") int pagina,
            @RequestParam(name = "busca", defaultValue = "") String busca, @RequestParam(required = false) TipoUsuario tipo) {
        validarAdministrador(usuarioLogado);
        int numeroPagina = Math.max(1, pagina);
        busca = busca.strip();
        PageRequest paginacao = PageRequest.of(numeroPagina - 1, 10, Sort.by("id"));
        boolean filtrado = !busca.isEmpty() || tipo != null;
        Page<Usuario> usuarios = filtrado ? usuarioRepository.buscarAtivos(busca, tipo, paginacao)
                : usuarioRepository.findAllByAtivo(true, paginacao);
        int ultimaPagina = Math.max(1, usuarios.getTotalPages());
        if (numeroPagina > ultimaPagina) {
            return new ModelAndView("redirect:/usuarios?pagina=" + ultimaPagina).addObject("busca", busca).addObject("tipo", tipo);
        }

        ModelAndView mv = new ModelAndView("usuarios/index");
        mv.addObject("paginaAtiva", "usuarios");
        mv.addObject("tiposUsuario", TipoUsuario.values());
        mv.addObject("usuarios", usuarios.getContent());
        mv.addObject("totalUsuarios", filtrado ? usuarioRepository.countByAtivo(true) : usuarios.getTotalElements());
        mv.addObject("totalAdmins", usuarioRepository.contarAtivosPorTipo(TipoUsuario.ADMIN));
        mv.addObject("totalClientes", usuarioRepository.contarAtivosPorTipo(TipoUsuario.CLIENTE));
        mv.addObject("totalDevs", usuarioRepository.contarAtivosPorTipo(TipoUsuario.DEV));
        mv.addObject("busca", busca);
        mv.addObject("tipoSelecionado", tipo);
        mv.addObject("paginaUsuarios", usuarios);
        mv.addObject("numeroPagina", numeroPagina);
        mv.addObject("primeiroRegistro", usuarios.getPageable().getOffset() + 1);
        mv.addObject("ultimoRegistro", usuarios.getPageable().getOffset() + usuarios.getNumberOfElements());
        return mv;
    }

    @GetMapping("/novo-usuario")
    public ModelAndView novoUsuario(
            @RequestAttribute(name = "usuarioLogado", required = false) Usuario usuarioLogado,
            HttpSession sessao) {
        validarAdministrador(usuarioLogado);
        return formulario(new Usuario(), sessao);
    }

    @PostMapping("/novo-usuario")
    public ModelAndView cadastrar(
            @RequestAttribute(name = "usuarioLogado", required = false) Usuario usuarioLogado,
            @ModelAttribute("usuarioForm") Usuario dados, BindingResult erros,
            @RequestParam(name = "tokenCadastro", required = false) String tokenCadastro,
            HttpSession sessao, RedirectAttributes redirect) {
        validarAdministrador(usuarioLogado);

        if (tokenCadastro == null || !tokenCadastro.equals(sessao.getAttribute(TOKEN_CADASTRO))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Abra novamente o formulário de cadastro.");
        }

        String mensagem;
        if (erros.hasErrors()) {
            mensagem = "Confira os dados informados no formulário.";
        } else {
            try {
                usuarioService.cadastrar(dados, usuarioLogado.getId());
                redirect.addFlashAttribute("sucesso", "Usuário cadastrado com sucesso.");
                return new ModelAndView("redirect:/novo-usuario");
            } catch (IllegalArgumentException e) {
                mensagem = e.getMessage();
            } catch (DataIntegrityViolationException e) {
                mensagem = "O banco recusou o cadastro. Confira se o CPF ou e-mail já está em uso.";
            }
        }

        dados.setSenha(null);
        ModelAndView mv = formulario(dados, sessao);
        mv.addObject("erro", mensagem);
        return mv;
    }

    @GetMapping("/editar-usuario/{id}")
    public ModelAndView abrirEdicao(@PathVariable Long id,
            @RequestAttribute(name = "usuarioLogado", required = false) Usuario usuarioLogado, HttpSession sessao) {
        validarAdministrador(usuarioLogado);
        return formulario(usuarioService.buscarParaEdicao(id), sessao).addObject("idEdicao", id);
    }

    @PostMapping("/editar-usuario/{id}")
    public ModelAndView editar(@PathVariable Long id,
            @RequestAttribute(name = "usuarioLogado", required = false) Usuario usuarioLogado,
            @ModelAttribute("usuarioForm") Usuario dados, BindingResult erros,
            @RequestParam(name = "tokenCadastro", required = false) String tokenCadastro,
            HttpSession sessao, RedirectAttributes redirect) {
        validarAdministrador(usuarioLogado);
        if (tokenCadastro == null || !tokenCadastro.equals(sessao.getAttribute(TOKEN_CADASTRO))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Abra novamente o formulário de edição.");
        }

        String mensagem = "Confira os dados informados no formulário.";
        if (!erros.hasErrors()) {
            try {
                usuarioService.editar(id, dados, usuarioLogado.getId());
                redirect.addFlashAttribute("sucesso", "Usuário atualizado com sucesso.");
                return new ModelAndView("redirect:/usuarios");
            } catch (IllegalArgumentException e) {
                mensagem = e.getMessage();
            } catch (DataIntegrityViolationException e) {
                mensagem = "O banco recusou a alteração. Confira se o CPF ou e-mail já está em uso.";
            }
        }
        dados.setSenha(null);
        return formulario(dados, sessao).addObject("idEdicao", id).addObject("erro", mensagem);
    }

    private ModelAndView formulario(Usuario usuario, HttpSession sessao) {
        String token = (String) sessao.getAttribute(TOKEN_CADASTRO);
        if (token == null) {
            token = UUID.randomUUID().toString();
            sessao.setAttribute(TOKEN_CADASTRO, token);
        }

        ModelAndView mv = new ModelAndView("usuarios/formNewUsuario");
        mv.addObject("paginaAtiva", "usuarios");
        mv.addObject("usuarioForm", usuario);
        mv.addObject("tokenCadastro", token);
        mv.addObject("tiposUsuario", TipoUsuario.values());
        return mv;
    }

    private void validarAdministrador(Usuario usuarioLogado) {
        if (usuarioLogado == null || !Boolean.TRUE.equals(usuarioLogado.getAtivo())
                || usuarioLogado.getTipo_usuario() != TipoUsuario.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Somente o administrador pode cadastrar usuários.");
        }
    }
}

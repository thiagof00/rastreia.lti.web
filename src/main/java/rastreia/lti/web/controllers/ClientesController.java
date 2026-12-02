package rastreia.lti.web.controllers;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import rastreia.lti.web.models.Cliente;
import rastreia.lti.web.models.TipoUsuario;
import rastreia.lti.web.models.enums.Status_transporte;
import rastreia.lti.web.repository.ClienteRepository;
import rastreia.lti.web.repository.UsuarioRepository;

@Controller
public class ClientesController {

    ClienteRepository clienteRepository;
    UsuarioRepository usuarioRepository;

    public ClientesController(ClienteRepository clienteRepository, UsuarioRepository usuarioRepository) {
        this.clienteRepository = clienteRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @GetMapping("/clientes")
    public ModelAndView index(
            @RequestParam(name = "pagina", defaultValue = "1") int pagina,
            @RequestParam(name = "busca", defaultValue = "") String busca, @RequestParam(required = false) Boolean ativo) {
        int numeroPagina = Math.max(1, pagina);
        busca = busca.strip();
        PageRequest paginacao = PageRequest.of(numeroPagina - 1, 10, Sort.by("id"));
        boolean filtrado = !busca.isEmpty() || ativo != null;
        Page<Cliente> clientes = filtrado ? clienteRepository.buscar(busca, ativo, paginacao)
                : clienteRepository.findAll(paginacao);
        int ultimaPagina = Math.max(1, clientes.getTotalPages());
        if (numeroPagina > ultimaPagina) {
            return new ModelAndView("redirect:/clientes?pagina=" + ultimaPagina).addObject("busca", busca).addObject("ativo", ativo);
        }

        ModelAndView mv = new ModelAndView("clientes/index");
        long cadastrados = filtrado ? clienteRepository.count() : clientes.getTotalElements();
        long acessoAtivo = clienteRepository.countByUsuarioAtivoTrue();
        mv.addObject("totalClientes", cadastrados);
        mv.addObject("totalAcessoAtivo", acessoAtivo);
        mv.addObject("totalAcessoInativo", cadastrados - acessoAtivo);
        mv.addObject("totalComCargaEmViagem", clienteRepository.contarComCargaPorStatus(Status_transporte.EM_ANDAMENTO));
        mv.addObject("busca", busca);
        mv.addObject("ativoSelecionado", ativo);
        mv.addObject("clientes", clientes.getContent());
        mv.addObject("paginaClientes", clientes);
        mv.addObject("numeroPagina", numeroPagina);
        mv.addObject("primeiroRegistro", clientes.getPageable().getOffset() + 1);
        mv.addObject("ultimoRegistro", clientes.getPageable().getOffset() + clientes.getNumberOfElements());
        mv.addObject("paginaAtiva", "clientes");
        return mv;
    }

    @GetMapping("/novo-cliente")
    public ModelAndView novoCliente() {
        ModelAndView mv = new ModelAndView("clientes/formNewCliente");

        mv.addObject("clienteForm", new Cliente());
        mv.addObject("usuarios", usuarioRepository.findDisponiveisPorTipo(TipoUsuario.CLIENTE));
        return mv;
    }

    @PostMapping("/novo-cliente")
    public Object saveCliente(@ModelAttribute("clienteForm") Cliente cliente, RedirectAttributes redirectAttributes) {
        try {
            clienteRepository.save(cliente);
            redirectAttributes.addFlashAttribute("sucesso", "Cliente cadastrado com sucesso!");
            return "redirect:/clientes";
        } catch (Exception e) {
            ModelAndView mv = new ModelAndView("clientes/formNewCliente");
            mv.addObject("paginaAtiva", "clientes");
            mv.addObject("clienteForm", cliente);
            mv.addObject("usuarios", usuarioRepository.findDisponiveisPorTipo(TipoUsuario.CLIENTE));
            mv.addObject("erro", "Erro ao cadastrar: " + e.getMessage());
            return mv;
        }
    }

}

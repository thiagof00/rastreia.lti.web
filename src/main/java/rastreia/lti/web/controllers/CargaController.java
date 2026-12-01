package rastreia.lti.web.controllers;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpSession;
import rastreia.lti.web.interceptor.AutenticacaoInterceptor;
import rastreia.lti.web.models.Caminhao;
import rastreia.lti.web.models.Carga;
import rastreia.lti.web.models.Carreta;
import rastreia.lti.web.models.EtapaTransporte;
import rastreia.lti.web.models.Motorista;
import rastreia.lti.web.models.TipoUsuario;
import rastreia.lti.web.models.Usuario;
import rastreia.lti.web.models.enums.Status_motorista;
import rastreia.lti.web.models.enums.Status_transporte;
import rastreia.lti.web.models.enums.Status_veiculo;
import rastreia.lti.web.models.records.CargaRequest;
import rastreia.lti.web.models.records.EtapaDTO;
import rastreia.lti.web.models.records.NovaEtapaRequest;
import rastreia.lti.web.models.records.SolicitacaoCargaRequest;
import rastreia.lti.web.repository.CaminhaoRepository;
import rastreia.lti.web.repository.CargaRepository;
import rastreia.lti.web.repository.CarretasRepository;
import rastreia.lti.web.repository.ClienteRepository;
import rastreia.lti.web.repository.EtapaTransporteRepository;
import rastreia.lti.web.repository.MotoristaRepository;
import rastreia.lti.web.service.CargaService;

@Controller
public class CargaController {

    private static final String TOKEN_SOLICITACAO = "tokenSolicitacaoCarga";

    @Autowired
    CarretasRepository carretasRepository;
    @Autowired
    MotoristaRepository motoristaRepository;
    @Autowired
    CaminhaoRepository caminhaoRepository;
    @Autowired
    ClienteRepository clienteRepository;
    @Autowired
    CargaRepository cargaRepository;
    @Autowired
    EtapaTransporteRepository etapaTransporteRepository;

    @Autowired
    CargaService cargaService;

    @GetMapping("/cargas")
    public ModelAndView index(@RequestParam(defaultValue = "1") int pagina) {

        int numeroPagina = Math.max(1, pagina);

        Page<Carga> cargas = cargaRepository.findAll(
                PageRequest.of(numeroPagina - 1, 10, Sort.by("id")));

        int ultimaPagina = Math.max(1, cargas.getTotalPages());

        if (numeroPagina > ultimaPagina) {
            return new ModelAndView("redirect:/cargas?pagina=" + ultimaPagina);

        }
        ModelAndView mv = new ModelAndView("cargas/index");
        mv.addObject("paginaAtiva", "cargas");
        mv.addObject("totalEmTransito", cargaRepository.countByStatus(Status_transporte.EM_ANDAMENTO));
        mv.addObject("totalConcluidas", cargaRepository.countByStatus(Status_transporte.ENTREGUE));
        mv.addObject("cargas", cargas.getContent());
        mv.addObject("totalCargas", cargas.getTotalElements());
        mv.addObject("paginaCargas", cargas);
        mv.addObject("numeroPagina", numeroPagina);
        mv.addObject("primeiroRegistro", cargas.getPageable().getOffset() + 1);
        mv.addObject("ultimoRegistro",
                cargas.getPageable().getOffset() + cargas.getNumberOfElements());

        return mv;

    }

    @GetMapping("/nova-carga")
    public ModelAndView novaCarga() {
        return formularioCarga().addObject("clientes", clienteRepository.findAll());
    }

    private ModelAndView formularioCarga() {
        ModelAndView mv = new ModelAndView("cargas/formNewCarga");
        mv.addObject("caminhoes", caminhaoRepository.findAllAtivoByStatus(Status_veiculo.OCIOSO));
        mv.addObject("carretas", carretasRepository.findAllAtivoByStatus(Status_veiculo.OCIOSO));
        mv.addObject("motoristas", motoristaRepository.findAllAtivoByStatus(Status_motorista.OCIOSO));
        return mv;
    }

    @PostMapping("/nova-carga")
    public String cadastrarCarga(CargaRequest request, RedirectAttributes redirect) {
        cargaService.cadastrar(request);
        redirect.addFlashAttribute("sucesso", "Carga cadastrada com sucesso");
        return "redirect:/cargas";
    }

    @GetMapping(AutenticacaoInterceptor.CAMINHO_SOLICITACAO)
    public ModelAndView formularioSolicitacao(@RequestAttribute Usuario usuarioLogado, HttpSession sessao) {
        exigirPerfil(usuarioLogado, TipoUsuario.CLIENTE);
        return formularioSolicitacao(sessao, new SolicitacaoCargaRequest("", "", List.of(), List.of(), List.of()));
    }

    @PostMapping(AutenticacaoInterceptor.CAMINHO_SOLICITACAO)
    public ModelAndView solicitarCarga(@RequestAttribute Usuario usuarioLogado, HttpSession sessao,
            @RequestParam(required = false) String token, SolicitacaoCargaRequest solicitacao,
            RedirectAttributes redirect) {
        exigirPerfil(usuarioLogado, TipoUsuario.CLIENTE);
        validarToken(sessao, token);
        try {
            cargaService.solicitar(usuarioLogado, solicitacao);
        } catch (IllegalArgumentException e) {
            return formularioSolicitacao(sessao, solicitacao).addObject("erro", e.getMessage());
        }
        redirect.addFlashAttribute("sucesso", "Solicitação de carga enviada.");
        return new ModelAndView("redirect:" + AutenticacaoInterceptor.CAMINHO_CLIENTE);
    }

    @GetMapping("/notificacoes")
    public ModelAndView notificacoes(@RequestAttribute Usuario usuarioLogado,
            @RequestParam(defaultValue = "1") int pagina) {
        exigirPerfil(usuarioLogado, TipoUsuario.ADMIN);
        int numeroPagina = Math.max(1, pagina);
        Page<Carga> pendentes = cargaRepository.findByStatusOrderByIdDesc(Status_transporte.ABERTO,
                PageRequest.of(numeroPagina - 1, 10));
        int ultimaPagina = Math.max(1, pendentes.getTotalPages());
        if (numeroPagina > ultimaPagina) {
            return new ModelAndView("redirect:/notificacoes?pagina=" + ultimaPagina);
        }
        return new ModelAndView("cargas/notificacoes")
                .addObject("paginaAtiva", "notificacoes")
                .addObject("pendentes", pendentes)
                .addObject("numeroPagina", numeroPagina);
    }

    @GetMapping("/notificacoes/contagem")
    @ResponseBody
    public long contarNotificacoes(@RequestAttribute Usuario usuarioLogado) {
        exigirPerfil(usuarioLogado, TipoUsuario.ADMIN);
        return cargaRepository.countByStatus(Status_transporte.ABERTO);
    }

    @GetMapping("/notificacoes/cargas/{id}")
    public ModelAndView abrirSolicitacao(@RequestAttribute Usuario usuarioLogado, @PathVariable Long id,
            HttpSession sessao, RedirectAttributes redirect) {
        exigirPerfil(usuarioLogado, TipoUsuario.ADMIN);
        Carga carga = cargaRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Solicitação não encontrada."));
        if (carga.getStatus() != Status_transporte.ABERTO) {
            redirect.addFlashAttribute("erro", "Esta solicitação já foi processada.");
            return new ModelAndView("redirect:/notificacoes");
        }
        return formularioCarga().addObject("solicitacao", carga)
                .addObject("paginaAtiva", "notificacoes")
                .addObject("token", tokenSolicitacao(sessao));
    }

    @PostMapping("/notificacoes/cargas/{id}")
    public String finalizarSolicitacao(@RequestAttribute Usuario usuarioLogado, @PathVariable Long id,
            HttpSession sessao, @RequestParam(required = false) String token,
            @RequestParam(required = false) String idLti, @RequestParam(required = false) Double pesoTotal,
            @RequestParam(required = false) List<String> numerosNfe, EtapaDTO etapa, RedirectAttributes redirect) {
        exigirPerfil(usuarioLogado, TipoUsuario.ADMIN);
        validarToken(sessao, token);
        try {
            cargaService.finalizarSolicitacao(id, etapa, idLti, pesoTotal, numerosNfe);
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
            redirect.addFlashAttribute("idLtiInformado", idLti);
            redirect.addFlashAttribute("pesoInformado", pesoTotal);
            redirect.addFlashAttribute("etapaInformada", etapa);
            redirect.addFlashAttribute("notasInformadas", numerosNfe);
            return "redirect:/notificacoes/cargas/" + id;
        } catch (IllegalStateException | EntityNotFoundException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
            return "redirect:/notificacoes";
        }
        redirect.addFlashAttribute("sucesso", "Solicitação finalizada. A carga está em andamento.");
        return "redirect:/notificacoes";
    }

    private ModelAndView formularioSolicitacao(HttpSession sessao, SolicitacaoCargaRequest solicitacao) {
        return new ModelAndView("cargas/solicitar")
                .addObject("paginaAtiva", "minhas-cargas")
                .addObject("solicitacao", solicitacao)
                .addObject("token", tokenSolicitacao(sessao));
    }

    private String tokenSolicitacao(HttpSession sessao) {
        String token = (String) sessao.getAttribute(TOKEN_SOLICITACAO);
        if (token == null) {
            token = UUID.randomUUID().toString();
            sessao.setAttribute(TOKEN_SOLICITACAO, token);
        }
        return token;
    }

    private void validarToken(HttpSession sessao, String token) {
        if (token == null || !token.equals(sessao.getAttribute(TOKEN_SOLICITACAO))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }

    private void exigirPerfil(Usuario usuario, TipoUsuario perfil) {
        if (usuario.getTipo_usuario() != perfil) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }

    @GetMapping("/cargas/{id}/nova-etapa")
    public String novaEtapa(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        Carga carga = cargaService.buscarPorId(id);

        if (carga.getStatus() != Status_transporte.EM_ANDAMENTO) {
            redirect.addFlashAttribute("erro", "A carga não está em andamento");
            return "redirect:/cargas";
        }

        EtapaTransporte atual = etapaTransporteRepository.findFirstByCargaIdOrderByIdDesc(id).orElse(null);
        Caminhao caminhaoAtual = atual != null ? atual.getCaminhao() : null;
        Carreta carretaAtual = atual != null ? atual.getCarreta() : null;
        Motorista motoristaAtual = atual != null ? atual.getMotorista() : null;

        model.addAttribute("paginaAtiva", "cargas");
        model.addAttribute("carga", carga);
        model.addAttribute("caminhoes",
                disponiveis(caminhaoRepository.findAllAtivoByStatus(Status_veiculo.OCIOSO), caminhaoAtual));
        model.addAttribute("carretas",
                disponiveis(carretasRepository.findAllAtivoByStatus(Status_veiculo.OCIOSO), carretaAtual));
        model.addAttribute("motoristas",
                disponiveis(motoristaRepository.findAllAtivoByStatus(Status_motorista.OCIOSO), motoristaAtual));
        model.addAttribute("caminhaoAtualId", caminhaoAtual != null ? caminhaoAtual.getId() : null);
        model.addAttribute("carretaAtualId", carretaAtual != null ? carretaAtual.getId() : null);
        model.addAttribute("motoristaAtualId", motoristaAtual != null ? motoristaAtual.getId() : null);

        return "etapas/formNewEtapa";
    }

    @PostMapping("/cargas/{id}/etapas")
    public String salvarEtapa(@PathVariable Long id, NovaEtapaRequest request, RedirectAttributes redirect) {
        try {
            cargaService.adicionarEtapa(id, request);
            redirect.addFlashAttribute("sucesso", "Etapa registrada com sucesso");
            return "redirect:/cargas";
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
            return "redirect:/cargas/" + id + "/nova-etapa";
        }
    }

    @PostMapping("/concluir-carga/:id")
    public Object concluirCarga(@PathVariable Long id, RedirectAttributes redirect) {
        Optional<Carga> cargaSelecionada = cargaRepository.findById(id);

        cargaSelecionada.isPresent();
        cargaSelecionada.orElseThrow(() -> new EntityNotFoundException("Carga nao encontrada"));

        Carga carga = cargaSelecionada.get();

        try {

            carga.setStatus(Status_transporte.ENTREGUE);
            carga.setLocalidade(carga.getDestino_final());
            Optional<EtapaTransporte> ultimaEtapa = etapaTransporteRepository
                    .findFirstByCargaIdOrderByIdDesc(carga.getId());
            ultimaEtapa.isPresent();
            ultimaEtapa.orElseThrow(() -> new EntityNotFoundException("Carga nao encontrada"));
            EtapaTransporte etapa = ultimaEtapa.get();
            EtapaTransporte etapaDeFinalização = etapa;
            etapaDeFinalização.setUltima_localidade(carga.getDestino_final());
            etapaDeFinalização.setProx_parada("-");

            etapaTransporteRepository.save(etapaDeFinalização);

            etapa.getCaminhao().setStatus(Status_veiculo.OCIOSO);
            etapa.getCarreta().setStatus(Status_veiculo.OCIOSO);
            etapa.getMotorista().setStatus(Status_motorista.OCIOSO);

            redirect.addFlashAttribute("sucesso", "Sucesso ao finalizar a carga");

            return "redirect:/cargas";
        } catch (Exception e) {
            System.out.println("Erro ao alterar carga id " + carga.getId() + e.getMessage());
            redirect.addFlashAttribute("erro",
                    "Erro ao efetuar alterações na carga. Por favor, analise os logs" + e.getMessage());
            return "redirect:/cargas";
        }

    }

    private <T> List<T> disponiveis(Iterable<T> ociosos, T atual) {
        List<T> lista = new ArrayList<>();
        if (atual != null)
            lista.add(atual);
        ociosos.forEach(lista::add);
        return lista;
    }

}
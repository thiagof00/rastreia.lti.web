package rastreia.lti.web.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import rastreia.lti.web.models.Caminhao;
import rastreia.lti.web.models.enums.Status_veiculo;
import rastreia.lti.web.repository.CaminhaoRepository;

@Controller
public class CaminhoesController {
    @Autowired
    CaminhaoRepository caminhaoRepository;

    @GetMapping("/caminhoes")
    public ModelAndView index(@RequestParam(defaultValue = "1") int pagina,
            @RequestParam(defaultValue = "") String busca, @RequestParam(required = false) Status_veiculo status,
            @RequestParam(defaultValue = "") String modelo) {
        int numeroPagina = Math.max(1, pagina);

        busca = busca.strip();
        boolean filtrado = !busca.isEmpty() || status != null || !modelo.isBlank();
        PageRequest paginacao = PageRequest.of(numeroPagina - 1, 10, Sort.by("id"));
        Page<Caminhao> caminhoesAtivos = filtrado
                ? caminhaoRepository.buscarAtivos(busca, status, modelo, paginacao)
                : caminhaoRepository.findAllByAtivo(true, paginacao);
        int ultimaPagina = Math.max(1, caminhoesAtivos.getTotalPages());

        if (numeroPagina > ultimaPagina) {
            return new ModelAndView("redirect:/caminhoes?pagina=" + ultimaPagina)
                    .addObject("busca", busca).addObject("status", status).addObject("modelo", modelo);

        }
        ModelAndView mv = new ModelAndView("caminhoes/index");
        mv.addObject("paginaAtiva", "caminhoes");
        mv.addObject("caminhoes", caminhoesAtivos.getContent());
        long cadastrados = caminhaoRepository.count();
        mv.addObject("totalCaminhoes", cadastrados);
        mv.addObject("totalInativos", cadastrados - (filtrado ? caminhaoRepository.countByAtivoTrue() : caminhoesAtivos.getTotalElements()));
        mv.addObject("totalOciosos", caminhaoRepository.countByAtivoTrueAndStatus(Status_veiculo.OCIOSO));
        mv.addObject("totalEmViagem", caminhaoRepository.countByAtivoTrueAndStatus(Status_veiculo.EM_VIAGEM));
        mv.addObject("totalEmManutencao", caminhaoRepository.countByAtivoTrueAndStatus(Status_veiculo.EM_MANUTENCAO));
        mv.addObject("paginaCaminhoes", caminhoesAtivos);
        mv.addObject("numeroPagina", numeroPagina);
        mv.addObject("primeiroRegistro", caminhoesAtivos.getPageable().getOffset() + 1);
        mv.addObject("ultimoRegistro",
                caminhoesAtivos.getPageable().getOffset() + caminhoesAtivos.getNumberOfElements());

        mv.addObject("busca", busca);
        mv.addObject("statusSelecionado", status);
        mv.addObject("modelo", modelo);
        mv.addObject("modelos", caminhaoRepository.listarModelosAtivos());
        return mv;
    }

    @GetMapping("/novo-caminhao")
    public ModelAndView newCaminhao() {
        ModelAndView mv = new ModelAndView("caminhoes/formNewCaminhao");
        mv.addObject("caminhaoForm", new Caminhao());
        return mv;
    }

    @PostMapping("/novo-caminhao")
    public Object saveCaminhao(@ModelAttribute("caminhaoForm") Caminhao caminhao) {

        try {
            caminhaoRepository.save(caminhao);
            return "redirect:/caminhoes";
        } catch (Exception e) {
            ModelAndView mv = new ModelAndView("caminhoes/formNewCaminhao");
            mv.addObject("paginaAtiva", "caminhoes");
            mv.addObject("caminhaoForm", caminhao);
            mv.addObject("erro", "Erro ao cadastrar: " + e.getMessage());
            return mv;

        }

    }

    @GetMapping("/editar-caminhao/{id}")
    public ModelAndView alterarCaminhao(@PathVariable Long id) {
        ModelAndView mv = new ModelAndView("caminhoes/formNewCaminhao");
        Caminhao caminhao = caminhaoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        mv.addObject("caminhaoForm", caminhao);
        return mv;
    }

    @PostMapping("/editar-caminhao/{id}")
    public Object alterarCaminhao(@PathVariable Long id, @ModelAttribute Caminhao dados) {
        Caminhao caminhao = caminhaoRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        caminhao.setPlaca(dados.getPlaca());
        caminhao.setMarca(dados.getMarca());
        caminhao.setModelo(dados.getModelo());
        caminhao.setStatus(dados.getStatus());

        try {
            caminhaoRepository.save(caminhao);
            return "redirect:/caminhoes";
        } catch (Exception e) {
            ModelAndView mv = new ModelAndView("caminhoes/formNewCaminhao");
            mv.addObject("paginaAtiva", "caminhoes");
            mv.addObject("caminhaoForm", caminhao);
            mv.addObject("erro", "Erro ao cadastrar: " + e.getMessage());
            return mv;
        }
    }

    @PostMapping("/excluir-caminhao/{id}")
    public String deleteCaminhao(@PathVariable Long id, RedirectAttributes redirect) {

        try {
            caminhaoRepository.deleteById(id);
            redirect.addFlashAttribute("sucesso", "Caminhão excluído com sucesso.");
        } catch (DataIntegrityViolationException e) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: o caminhão está vinculado a outros registros.");
        } catch (Exception e) {
            redirect.addFlashAttribute("erro", "Erro ao excluir: " + e.getMessage());
        }
        return "redirect:/caminhoes";
    }

}
